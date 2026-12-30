#include <jni.h>
#include <android/log.h>
#include <llama.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <sstream>
#include <string>
#include <vector>

#define LOG_TAG "MinisLlamaJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::once_flag g_backend_once;

struct LlamaHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    const llama_vocab * vocab = nullptr;
    int32_t n_ctx = 4096;
    int32_t n_threads = 4;
    bool embeddings_mode = false;
    std::atomic<bool> abort_flag{false};
    std::mutex mtx;
};

static bool abort_cb(void * user_data) {
    auto * flag = static_cast<std::atomic<bool> *>(user_data);
    return flag != nullptr && flag->load(std::memory_order_relaxed);
}

static size_t valid_utf8_prefix_len(const std::string & s) {
    size_t len = s.size();
    if (len == 0) return 0;
    // Scan at most 3 trailing bytes to check for an incomplete multi-byte UTF-8 sequence.
    size_t check = std::min<size_t>(len, 4);
    for (size_t back = 1; back <= check; ++back) {
        unsigned char c = static_cast<unsigned char>(s[len - back]);
        if ((c & 0x80) == 0) {
            return len; // Last byte checked is ASCII -> complete
        }
        if ((c & 0xC0) == 0xC0) {
            size_t expected_len = 1;
            if ((c & 0xE0) == 0xC0) expected_len = 2;
            else if ((c & 0xF0) == 0xE0) expected_len = 3;
            else if ((c & 0xF8) == 0xF0) expected_len = 4;
            if (back < expected_len) {
                return len - back; // Incomplete sequence at tail
            }
            return len;
        }
    }
    return len;
}

static bool ends_with_stop(const std::string & text, const std::vector<std::string> & stops) {
    for (const auto & st : stops) {
        if (!st.empty() && text.size() >= st.size()) {
            if (text.compare(text.size() - st.size(), st.size(), st) == 0) {
                return true;
            }
        }
    }
    return false;
}

static size_t max_stop_len(const std::vector<std::string> & stops) {
    size_t m = 0;
    for (const auto & s : stops) m = std::max(m, s.size());
    return m;
}

static std::string jstring_to_std(JNIEnv * env, jstring js) {
    if (!js) return "";
    const char * raw = env->GetStringUTFChars(js, nullptr);
    if (!raw) return "";
    std::string out(raw);
    env->ReleaseStringUTFChars(js, raw);
    return out;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_openminis_app_provider_local_LlamaNativeBridge_nativeIsSupported(JNIEnv *, jobject) {
    return JNI_TRUE;
}

JNIEXPORT jlong JNICALL
Java_com_openminis_app_provider_local_LlamaNativeBridge_nativeLoadModel(
    JNIEnv * env,
    jobject,
    jstring jpath,
    jint n_ctx,
    jint n_threads,
    jint n_gpu_layers,
    jboolean embeddings_only
) {
    std::call_once(g_backend_once, []() {
        llama_backend_init();
    });

    std::string model_path = jstring_to_std(env, jpath);
    if (model_path.empty()) {
        LOGE("Model path is empty");
        return 0L;
    }

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = std::max<int32_t>(0, n_gpu_layers);

    llama_model * model = llama_model_load_from_file(model_path.c_str(), mparams);
    if (!model) {
        LOGE("Failed to load GGUF model: %s", model_path.c_str());
        return 0L;
    }

    auto * handle = new LlamaHandle();
    handle->model = model;
    handle->vocab = llama_model_get_vocab(model);
    handle->n_ctx = std::max<int32_t>(512, n_ctx);
    handle->n_threads = std::max<int32_t>(1, n_threads);
    handle->embeddings_mode = (embeddings_only == JNI_TRUE);

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = static_cast<uint32_t>(handle->n_ctx);
    cparams.n_batch = static_cast<uint32_t>(std::min<int32_t>(512, handle->n_ctx));
    cparams.n_ubatch = cparams.n_batch;
    cparams.n_threads = handle->n_threads;
    cparams.n_threads_batch = handle->n_threads;
    cparams.embeddings = handle->embeddings_mode;
    cparams.pooling_type = handle->embeddings_mode ? LLAMA_POOLING_TYPE_MEAN : LLAMA_POOLING_TYPE_NONE;
    cparams.abort_callback = abort_cb;
    cparams.abort_callback_data = &handle->abort_flag;
    cparams.no_perf = true;

    llama_context * ctx = llama_init_from_model(model, cparams);
    if (!ctx) {
        LOGE("Failed to create llama_context for %s", model_path.c_str());
        llama_model_free(model);
        delete handle;
        return 0L;
    }
    handle->ctx = ctx;
    LOGI("Loaded GGUF model (%s), ctx=%d, threads=%d, embd=%d",
         model_path.c_str(), handle->n_ctx, handle->n_threads, handle->embeddings_mode ? 1 : 0);
    return reinterpret_cast<jlong>(handle);
}

JNIEXPORT void JNICALL
Java_com_openminis_app_provider_local_LlamaNativeBridge_nativeUnloadModel(
    JNIEnv *,
    jobject,
    jlong ptr
) {
    if (ptr == 0L) return;
    auto * handle = reinterpret_cast<LlamaHandle *>(ptr);
    handle->abort_flag.store(true, std::memory_order_relaxed);
    std::lock_guard<std::mutex> lock(handle->mtx);
    if (handle->ctx) {
        llama_free(handle->ctx);
        handle->ctx = nullptr;
    }
    if (handle->model) {
        llama_model_free(handle->model);
        handle->model = nullptr;
    }
    delete handle;
    LOGI("Unloaded GGUF model");
}

JNIEXPORT void JNICALL
Java_com_openminis_app_provider_local_LlamaNativeBridge_nativeAbort(
    JNIEnv *,
    jobject,
    jlong ptr
) {
    if (ptr == 0L) return;
    auto * handle = reinterpret_cast<LlamaHandle *>(ptr);
    handle->abort_flag.store(true, std::memory_order_relaxed);
}

JNIEXPORT jint JNICALL
Java_com_openminis_app_provider_local_LlamaNativeBridge_nativeGetEmbeddingDim(
    JNIEnv *,
    jobject,
    jlong ptr
) {
    if (ptr == 0L) return 0;
    auto * handle = reinterpret_cast<LlamaHandle *>(ptr);
    return handle->model ? llama_model_n_embd(handle->model) : 0;
}

JNIEXPORT jstring JNICALL
Java_com_openminis_app_provider_local_LlamaNativeBridge_nativeFormatChat(
    JNIEnv * env,
    jobject,
    jlong ptr,
    jobjectArray jroles,
    jobjectArray jcontents,
    jboolean add_assistant
) {
    if (ptr == 0L || !jroles || !jcontents) return env->NewStringUTF("");
    auto * handle = reinterpret_cast<LlamaHandle *>(ptr);
    std::lock_guard<std::mutex> lock(handle->mtx);
    if (!handle->model) return env->NewStringUTF("");

    jsize n = std::min(env->GetArrayLength(jroles), env->GetArrayLength(jcontents));
    if (n <= 0) return env->NewStringUTF("");

    std::vector<std::string> roles_storage(static_cast<size_t>(n));
    std::vector<std::string> contents_storage(static_cast<size_t>(n));
    std::vector<llama_chat_message> msgs(static_cast<size_t>(n));
    size_t total_chars = 0;

    for (jsize i = 0; i < n; ++i) {
        auto jr = static_cast<jstring>(env->GetObjectArrayElement(jroles, i));
        auto jc = static_cast<jstring>(env->GetObjectArrayElement(jcontents, i));
        roles_storage[i] = jstring_to_std(env, jr);
        contents_storage[i] = jstring_to_std(env, jc);
        if (jr) env->DeleteLocalRef(jr);
        if (jc) env->DeleteLocalRef(jc);
        msgs[i].role = roles_storage[i].c_str();
        msgs[i].content = contents_storage[i].c_str();
        total_chars += contents_storage[i].size() + 32;
    }

    const char * tmpl = llama_model_chat_template(handle->model, nullptr);
    if (tmpl != nullptr && std::strlen(tmpl) > 0) {
        std::vector<char> buf(std::max<size_t>(2048, total_chars * 2 + 512));
        int32_t res = llama_chat_apply_template(
            tmpl,
            msgs.data(),
            msgs.size(),
            add_assistant == JNI_TRUE,
            buf.data(),
            static_cast<int32_t>(buf.size())
        );
        if (res > static_cast<int32_t>(buf.size())) {
            buf.resize(static_cast<size_t>(res) + 64);
            res = llama_chat_apply_template(
                tmpl,
                msgs.data(),
                msgs.size(),
                add_assistant == JNI_TRUE,
                buf.data(),
                static_cast<int32_t>(buf.size())
            );
        }
        if (res > 0 && res <= static_cast<int32_t>(buf.size())) {
            return env->NewStringUTF(std::string(buf.data(), static_cast<size_t>(res)).c_str());
        }
    }

    // Fallback to universal ChatML if GGUF omits or uses unsupported Jinja features
    std::ostringstream oss;
    for (size_t i = 0; i < msgs.size(); ++i) {
        oss << "<|im_start|>" << roles_storage[i] << "\n" << contents_storage[i] << "<|im_end|>\n";
    }
    if (add_assistant == JNI_TRUE) {
        oss << "<|im_start|>assistant\n";
    }
    return env->NewStringUTF(oss.str().c_str());
}

JNIEXPORT jint JNICALL
Java_com_openminis_app_provider_local_LlamaNativeBridge_nativeGenerateStream(
    JNIEnv * env,
    jobject,
    jlong ptr,
    jstring jprompt,
    jint max_tokens,
    jfloat temperature,
    jfloat top_p,
    jfloat repeat_penalty,
    jobjectArray jstops,
    jobject callback
) {
    if (ptr == 0L || !jprompt || !callback) return -1;
    auto * handle = reinterpret_cast<LlamaHandle *>(ptr);
    std::lock_guard<std::mutex> lock(handle->mtx);
    if (!handle->ctx || !handle->model || !handle->vocab) return -1;

    handle->abort_flag.store(false, std::memory_order_relaxed);
    std::string prompt = jstring_to_std(env, jprompt);
    if (prompt.empty()) return 0;

    std::vector<std::string> stops = {"<|im_end|>", "<|eot_id|>", "<|end|>", "</s>"};
    if (jstops) {
        jsize sn = env->GetArrayLength(jstops);
        for (jsize i = 0; i < sn; ++i) {
            auto js = static_cast<jstring>(env->GetObjectArrayElement(jstops, i));
            std::string s = jstring_to_std(env, js);
            if (js) env->DeleteLocalRef(js);
            if (!s.empty()) stops.push_back(std::move(s));
        }
    }

    jclass cb_cls = env->GetObjectClass(callback);
    jmethodID on_token_mid = env->GetMethodID(cb_cls, "onTokenBytes", "([B)V");
    env->DeleteLocalRef(cb_cls);
    if (!on_token_mid) return -2;

    llama_memory_clear(llama_get_memory(handle->ctx), true);

    std::vector<llama_token> tokens(prompt.size() + 16);
    int32_t n_prompt = llama_tokenize(
        handle->vocab,
        prompt.c_str(),
        static_cast<int32_t>(prompt.size()),
        tokens.data(),
        static_cast<int32_t>(tokens.size()),
        true,
        true
    );
    if (n_prompt < 0) {
        tokens.resize(static_cast<size_t>(-n_prompt) + 8);
        n_prompt = llama_tokenize(
            handle->vocab,
            prompt.c_str(),
            static_cast<int32_t>(prompt.size()),
            tokens.data(),
            static_cast<int32_t>(tokens.size()),
            true,
            true
        );
    }
    if (n_prompt <= 0) {
        LOGE("Tokenization failed (%d)", n_prompt);
        return -3;
    }
    tokens.resize(static_cast<size_t>(n_prompt));

    int32_t max_input = std::max<int32_t>(128, handle->n_ctx - 64);
    if (static_cast<int32_t>(tokens.size()) > max_input) {
        // Keep newest context window tokens from tail to avoid overflowing n_ctx
        size_t drop = tokens.size() - static_cast<size_t>(max_input);
        tokens.erase(tokens.begin(), tokens.begin() + static_cast<std::ptrdiff_t>(drop));
    }

    const int32_t n_batch = static_cast<int32_t>(std::min<uint32_t>(512, llama_n_batch(handle->ctx)));
    for (int32_t off = 0; off < static_cast<int32_t>(tokens.size()); off += n_batch) {
        if (handle->abort_flag.load(std::memory_order_relaxed)) return 0;
        int32_t chunk = std::min<int32_t>(n_batch, static_cast<int32_t>(tokens.size()) - off);
        llama_batch batch = llama_batch_get_one(tokens.data() + off, chunk);
        if (llama_decode(handle->ctx, batch) != 0) {
            LOGE("Prompt llama_decode failed at offset %d", off);
            return -4;
        }
    }

    auto sparams = llama_sampler_chain_default_params();
    sparams.no_perf = true;
    llama_sampler * smpl = llama_sampler_chain_init(sparams);
    const int32_t n_vocab = llama_vocab_n_tokens(handle->vocab);

    if (repeat_penalty > 1.001f) {
        llama_sampler_chain_add(
            smpl,
            llama_sampler_init_penalties(n_vocab, 64, repeat_penalty, 0.0f, 0.0f)
        );
    }
    if (temperature <= 0.01f) {
        llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(smpl, llama_sampler_init_top_k(40));
        llama_sampler_chain_add(smpl, llama_sampler_init_top_p(std::clamp<float>(top_p, 0.05f, 1.0f), 1));
        llama_sampler_chain_add(smpl, llama_sampler_init_temp(temperature));
        llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    }

    const size_t stop_window = max_stop_len(stops);
    std::string utf8_pending;
    std::string hold_back;
    int32_t generated_count = 0;
    const int32_t gen_limit = std::clamp<int32_t>(max_tokens, 16, std::max<int32_t>(64, handle->n_ctx - static_cast<int32_t>(tokens.size())));

    auto emit_text = [&](const std::string & chunk) {
        if (chunk.empty()) return;
        jbyteArray jbytes = env->NewByteArray(static_cast<jsize>(chunk.size()));
        if (jbytes) {
            env->SetByteArrayRegion(
                jbytes,
                0,
                static_cast<jsize>(chunk.size()),
                reinterpret_cast<const jbyte *>(chunk.data())
            );
            env->CallVoidMethod(callback, on_token_mid, jbytes);
            env->DeleteLocalRef(jbytes);
            if (env->ExceptionCheck()) {
                env->ExceptionClear();
                handle->abort_flag.store(true, std::memory_order_relaxed);
            }
        }
    };

    for (int32_t step = 0; step < gen_limit; ++step) {
        if (handle->abort_flag.load(std::memory_order_relaxed)) break;

        llama_token next_id = llama_sampler_sample(smpl, handle->ctx, -1);
        if (llama_vocab_is_eog(handle->vocab, next_id)) {
            break;
        }

        char piece[256];
        int32_t plen = llama_token_to_piece(handle->vocab, next_id, piece, sizeof(piece), 0, false);
        if (plen < 0) {
            std::vector<char> large_piece(static_cast<size_t>(-plen) + 4);
            plen = llama_token_to_piece(handle->vocab, next_id, large_piece.data(), static_cast<int32_t>(large_piece.size()), 0, false);
            if (plen > 0) {
                utf8_pending.append(large_piece.data(), static_cast<size_t>(plen));
            }
        } else if (plen > 0) {
            utf8_pending.append(piece, static_cast<size_t>(plen));
        }

        size_t safe_len = valid_utf8_prefix_len(utf8_pending);
        if (safe_len > 0) {
            hold_back.append(utf8_pending.data(), safe_len);
            utf8_pending.erase(0, safe_len);

            if (ends_with_stop(hold_back, stops)) {
                // Trim stop suffix before stopping
                for (const auto & st : stops) {
                    if (!st.empty() && hold_back.size() >= st.size() &&
                        hold_back.compare(hold_back.size() - st.size(), st.size(), st) == 0) {
                        hold_back.erase(hold_back.size() - st.size());
                        break;
                    }
                }
                emit_text(hold_back);
                hold_back.clear();
                break;
            }

            if (hold_back.size() > stop_window) {
                size_t flush_len = hold_back.size() - stop_window;
                // Keep flush boundary on valid UTF-8 boundary
                std::string candidate = hold_back.substr(0, flush_len);
                size_t ulen = valid_utf8_prefix_len(candidate);
                if (ulen > 0) {
                    emit_text(hold_back.substr(0, ulen));
                    hold_back.erase(0, ulen);
                }
            }
        }

        generated_count++;
        llama_sampler_accept(smpl, next_id);

        llama_batch next_batch = llama_batch_get_one(&next_id, 1);
        if (llama_decode(handle->ctx, next_batch) != 0) {
            LOGE("Generation llama_decode failed at step %d", step);
            break;
        }
    }

    if (!hold_back.empty() && !handle->abort_flag.load(std::memory_order_relaxed)) {
        emit_text(hold_back);
    }

    llama_sampler_free(smpl);
    return generated_count;
}

JNIEXPORT jfloatArray JNICALL
Java_com_openminis_app_provider_local_LlamaNativeBridge_nativeEmbed(
    JNIEnv * env,
    jobject,
    jlong ptr,
    jstring jtext
) {
    if (ptr == 0L || !jtext) return nullptr;
    auto * handle = reinterpret_cast<LlamaHandle *>(ptr);
    std::lock_guard<std::mutex> lock(handle->mtx);
    if (!handle->ctx || !handle->model || !handle->vocab) return nullptr;

    std::string text = jstring_to_std(env, jtext);
    if (text.empty()) return nullptr;

    llama_memory_clear(llama_get_memory(handle->ctx), true);

    std::vector<llama_token> tokens(text.size() + 8);
    int32_t n_tok = llama_tokenize(
        handle->vocab,
        text.c_str(),
        static_cast<int32_t>(text.size()),
        tokens.data(),
        static_cast<int32_t>(tokens.size()),
        true,
        true
    );
    if (n_tok < 0) {
        tokens.resize(static_cast<size_t>(-n_tok) + 4);
        n_tok = llama_tokenize(
            handle->vocab,
            text.c_str(),
            static_cast<int32_t>(text.size()),
            tokens.data(),
            static_cast<int32_t>(tokens.size()),
            true,
            true
        );
    }
    if (n_tok <= 0) return nullptr;
    tokens.resize(static_cast<size_t>(std::min<int32_t>(n_tok, handle->n_ctx)));

    llama_batch batch = llama_batch_get_one(tokens.data(), static_cast<int32_t>(tokens.size()));
    if (llama_decode(handle->ctx, batch) != 0) {
        return nullptr;
    }

    const int32_t n_embd = llama_model_n_embd(handle->model);
    if (n_embd <= 0) return nullptr;

    const float * vec = llama_get_embeddings_seq(handle->ctx, 0);
    if (!vec) vec = llama_get_embeddings_ith(handle->ctx, -1);
    if (!vec) vec = llama_get_embeddings(handle->ctx);
    if (!vec) return nullptr;

    std::vector<float> normalized(static_cast<size_t>(n_embd));
    double norm_sq = 0.0;
    for (int32_t i = 0; i < n_embd; ++i) {
        float v = vec[i];
        normalized[i] = v;
        norm_sq += static_cast<double>(v) * static_cast<double>(v);
    }
    double denom = std::sqrt(norm_sq);
    if (denom > 1e-9) {
        float inv = static_cast<float>(1.0 / denom);
        for (int32_t i = 0; i < n_embd; ++i) normalized[i] *= inv;
    }

    jfloatArray jout = env->NewFloatArray(n_embd);
    if (!jout) return nullptr;
    env->SetFloatArrayRegion(jout, 0, n_embd, normalized.data());
    return jout;
}

} // extern "C"

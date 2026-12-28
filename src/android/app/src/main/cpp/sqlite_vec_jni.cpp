#include <jni.h>
#include <android/log.h>
#include <algorithm>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <sstream>
#include <string>
#include <vector>

#include "sqlite_vec/sqlite3.h"
#include "sqlite_vec/sqlite-vec.h"

#define LOG_TAG "MinisSqliteVec"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::once_flag g_init_once;
std::mutex g_db_mutex;

void ensureVecAutoExtension() {
    std::call_once(g_init_once, []() {
        sqlite3_auto_extension(reinterpret_cast<void (*)()>(sqlite3_vec_init));
    });
}

std::string jstringToStd(JNIEnv* env, jstring s) {
    if (!s) return "";
    const char* chars = env->GetStringUTFChars(s, nullptr);
    if (!chars) return "";
    std::string out(chars);
    env->ReleaseStringUTFChars(s, chars);
    return out;
}

bool execSql(sqlite3* db, const char* sql) {
    char* errMsg = nullptr;
    int rc = sqlite3_exec(db, sql, nullptr, nullptr, &errMsg);
    if (rc != SQLITE_OK) {
        LOGE("SQL error (%d): %s | SQL: %s", rc, errMsg ? errMsg : "unknown", sql);
        if (errMsg) sqlite3_free(errMsg);
        return false;
    }
    return true;
}

bool tableExists(sqlite3* db, const std::string& tableName) {
    const char* sql = "SELECT 1 FROM sqlite_master WHERE type='table' AND name=? LIMIT 1;";
    sqlite3_stmt* stmt = nullptr;
    if (sqlite3_prepare_v2(db, sql, -1, &stmt, nullptr) != SQLITE_OK) {
        return false;
    }
    sqlite3_bind_text(stmt, 1, tableName.c_str(), -1, SQLITE_TRANSIENT);
    bool exists = (sqlite3_step(stmt) == SQLITE_ROW);
    sqlite3_finalize(stmt);
    return exists;
}

bool ensureVecTable(sqlite3* db, int dim) {
    if (dim <= 0 || dim > 16384) return false;
    std::ostringstream oss;
    oss << "CREATE VIRTUAL TABLE IF NOT EXISTS kb_vec_" << dim
        << " USING vec0(embedding float[" << dim << "] distance_metric=cosine);";
    return execSql(db, oss.str().c_str());
}

void deleteVecRow(sqlite3* db, sqlite3_int64 rowid, int dim) {
    if (dim <= 0) return;
    std::string tbl = "kb_vec_" + std::to_string(dim);
    if (!tableExists(db, tbl)) return;
    std::string sql = "DELETE FROM " + tbl + " WHERE rowid = ?;";
    sqlite3_stmt* stmt = nullptr;
    if (sqlite3_prepare_v2(db, sql.c_str(), -1, &stmt, nullptr) == SQLITE_OK) {
        sqlite3_bind_int64(stmt, 1, rowid);
        sqlite3_step(stmt);
        sqlite3_finalize(stmt);
    }
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_openminis_app_data_kb_SqliteVecBridge_nativeOpen(
    JNIEnv* env,
    jobject /* thiz */,
    jstring dbPath) {
    ensureVecAutoExtension();
    std::string path = jstringToStd(env, dbPath);
    if (path.empty()) return 0L;

    std::lock_guard<std::mutex> lock(g_db_mutex);
    sqlite3* db = nullptr;
    int rc = sqlite3_open_v2(
        path.c_str(),
        &db,
        SQLITE_OPEN_READWRITE | SQLITE_OPEN_CREATE | SQLITE_OPEN_FULLMUTEX,
        nullptr);
    if (rc != SQLITE_OK || !db) {
        LOGE("sqlite3_open_v2 failed (%d): %s", rc, db ? sqlite3_errmsg(db) : "null");
        if (db) sqlite3_close(db);
        return 0L;
    }

    sqlite3_busy_timeout(db, 3000);
    execSql(db, "PRAGMA journal_mode=WAL;");
    execSql(db, "PRAGMA synchronous=NORMAL;");

    const char* createMetaSql =
        "CREATE TABLE IF NOT EXISTS kb_vec_meta ("
        "  vec_rowid INTEGER PRIMARY KEY AUTOINCREMENT,"
        "  chunk_id TEXT UNIQUE NOT NULL,"
        "  kb_id TEXT NOT NULL,"
        "  doc_id TEXT NOT NULL,"
        "  dim INTEGER NOT NULL"
        ");"
        "CREATE INDEX IF NOT EXISTS idx_kb_vec_meta_kb ON kb_vec_meta(kb_id);"
        "CREATE INDEX IF NOT EXISTS idx_kb_vec_meta_doc ON kb_vec_meta(doc_id);";
    if (!execSql(db, createMetaSql)) {
        sqlite3_close(db);
        return 0L;
    }
    return reinterpret_cast<jlong>(db);
}

JNIEXPORT void JNICALL
Java_com_openminis_app_data_kb_SqliteVecBridge_nativeClose(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jlong handle) {
    if (handle == 0L) return;
    std::lock_guard<std::mutex> lock(g_db_mutex);
    auto* db = reinterpret_cast<sqlite3*>(handle);
    sqlite3_close(db);
}

JNIEXPORT jint JNICALL
Java_com_openminis_app_data_kb_SqliteVecBridge_nativeUpsertBatch(
    JNIEnv* env,
    jobject /* thiz */,
    jlong handle,
    jobjectArray chunkIds,
    jobjectArray kbIds,
    jobjectArray docIds,
    jobjectArray vectors) {
    if (handle == 0L || !chunkIds || !kbIds || !docIds || !vectors) return 0;
    jsize count = env->GetArrayLength(chunkIds);
    if (count <= 0) return 0;

    std::lock_guard<std::mutex> lock(g_db_mutex);
    auto* db = reinterpret_cast<sqlite3*>(handle);
    if (!execSql(db, "BEGIN IMMEDIATE;")) return -1;

    sqlite3_stmt* findStmt = nullptr;
    sqlite3_stmt* insertMetaStmt = nullptr;
    sqlite3_stmt* updateMetaStmt = nullptr;
    sqlite3_prepare_v2(db, "SELECT vec_rowid, dim FROM kb_vec_meta WHERE chunk_id = ? LIMIT 1;", -1, &findStmt, nullptr);
    sqlite3_prepare_v2(db, "INSERT INTO kb_vec_meta(chunk_id, kb_id, doc_id, dim) VALUES(?, ?, ?, ?);", -1, &insertMetaStmt, nullptr);
    sqlite3_prepare_v2(db, "UPDATE kb_vec_meta SET kb_id = ?, doc_id = ?, dim = ? WHERE vec_rowid = ?;", -1, &updateMetaStmt, nullptr);

    int upserted = 0;
    for (jsize i = 0; i < count; ++i) {
        auto jChunkId = reinterpret_cast<jstring>(env->GetObjectArrayElement(chunkIds, i));
        auto jKbId = reinterpret_cast<jstring>(env->GetObjectArrayElement(kbIds, i));
        auto jDocId = reinterpret_cast<jstring>(env->GetObjectArrayElement(docIds, i));
        auto jVec = reinterpret_cast<jfloatArray>(env->GetObjectArrayElement(vectors, i));

        std::string chunkId = jstringToStd(env, jChunkId);
        std::string kbId = jstringToStd(env, jKbId);
        std::string docId = jstringToStd(env, jDocId);
        jsize dim = jVec ? env->GetArrayLength(jVec) : 0;

        if (!chunkId.empty() && dim > 0 && ensureVecTable(db, dim)) {
            sqlite3_int64 rowid = 0;
            int oldDim = 0;
            bool exists = false;

            if (findStmt) {
                sqlite3_reset(findStmt);
                sqlite3_clear_bindings(findStmt);
                sqlite3_bind_text(findStmt, 1, chunkId.c_str(), -1, SQLITE_TRANSIENT);
                if (sqlite3_step(findStmt) == SQLITE_ROW) {
                    exists = true;
                    rowid = sqlite3_column_int64(findStmt, 0);
                    oldDim = sqlite3_column_int(findStmt, 1);
                }
            }

            if (exists) {
                if (oldDim != dim) {
                    deleteVecRow(db, rowid, oldDim);
                } else {
                    deleteVecRow(db, rowid, dim);
                }
                if (updateMetaStmt) {
                    sqlite3_reset(updateMetaStmt);
                    sqlite3_clear_bindings(updateMetaStmt);
                    sqlite3_bind_text(updateMetaStmt, 1, kbId.c_str(), -1, SQLITE_TRANSIENT);
                    sqlite3_bind_text(updateMetaStmt, 2, docId.c_str(), -1, SQLITE_TRANSIENT);
                    sqlite3_bind_int(updateMetaStmt, 3, dim);
                    sqlite3_bind_int64(updateMetaStmt, 4, rowid);
                    sqlite3_step(updateMetaStmt);
                }
            } else if (insertMetaStmt) {
                sqlite3_reset(insertMetaStmt);
                sqlite3_clear_bindings(insertMetaStmt);
                sqlite3_bind_text(insertMetaStmt, 1, chunkId.c_str(), -1, SQLITE_TRANSIENT);
                sqlite3_bind_text(insertMetaStmt, 2, kbId.c_str(), -1, SQLITE_TRANSIENT);
                sqlite3_bind_text(insertMetaStmt, 3, docId.c_str(), -1, SQLITE_TRANSIENT);
                sqlite3_bind_int(insertMetaStmt, 4, dim);
                if (sqlite3_step(insertMetaStmt) == SQLITE_DONE) {
                    rowid = sqlite3_last_insert_rowid(db);
                }
            }

            if (rowid > 0) {
                jfloat* vecPtr = env->GetFloatArrayElements(jVec, nullptr);
                if (vecPtr) {
                    std::string insertVecSql =
                        "INSERT INTO kb_vec_" + std::to_string(dim) + "(rowid, embedding) VALUES(?, ?);";
                    sqlite3_stmt* vecStmt = nullptr;
                    if (sqlite3_prepare_v2(db, insertVecSql.c_str(), -1, &vecStmt, nullptr) == SQLITE_OK) {
                        sqlite3_bind_int64(vecStmt, 1, rowid);
                        sqlite3_bind_blob(
                            vecStmt,
                            2,
                            vecPtr,
                            static_cast<int>(dim * sizeof(float)),
                            SQLITE_TRANSIENT);
                        if (sqlite3_step(vecStmt) == SQLITE_DONE) {
                            ++upserted;
                        }
                        sqlite3_finalize(vecStmt);
                    }
                    env->ReleaseFloatArrayElements(jVec, vecPtr, JNI_ABORT);
                }
            }
        }

        if (jChunkId) env->DeleteLocalRef(jChunkId);
        if (jKbId) env->DeleteLocalRef(jKbId);
        if (jDocId) env->DeleteLocalRef(jDocId);
        if (jVec) env->DeleteLocalRef(jVec);
    }

    if (findStmt) sqlite3_finalize(findStmt);
    if (insertMetaStmt) sqlite3_finalize(insertMetaStmt);
    if (updateMetaStmt) sqlite3_finalize(updateMetaStmt);

    execSql(db, "COMMIT;");
    return upserted;
}

JNIEXPORT jint JNICALL
Java_com_openminis_app_data_kb_SqliteVecBridge_nativeDeleteByDocId(
    JNIEnv* env,
    jobject /* thiz */,
    jlong handle,
    jstring docId) {
    if (handle == 0L || !docId) return 0;
    std::string target = jstringToStd(env, docId);
    if (target.empty()) return 0;

    std::lock_guard<std::mutex> lock(g_db_mutex);
    auto* db = reinterpret_cast<sqlite3*>(handle);
    if (!execSql(db, "BEGIN IMMEDIATE;")) return -1;

    std::vector<std::pair<sqlite3_int64, int>> rows;
    sqlite3_stmt* qStmt = nullptr;
    if (sqlite3_prepare_v2(db, "SELECT vec_rowid, dim FROM kb_vec_meta WHERE doc_id = ?;", -1, &qStmt, nullptr) == SQLITE_OK) {
        sqlite3_bind_text(qStmt, 1, target.c_str(), -1, SQLITE_TRANSIENT);
        while (sqlite3_step(qStmt) == SQLITE_ROW) {
            rows.emplace_back(sqlite3_column_int64(qStmt, 0), sqlite3_column_int(qStmt, 1));
        }
        sqlite3_finalize(qStmt);
    }

    for (const auto& item : rows) {
        deleteVecRow(db, item.first, item.second);
    }

    sqlite3_stmt* delMeta = nullptr;
    if (sqlite3_prepare_v2(db, "DELETE FROM kb_vec_meta WHERE doc_id = ?;", -1, &delMeta, nullptr) == SQLITE_OK) {
        sqlite3_bind_text(delMeta, 1, target.c_str(), -1, SQLITE_TRANSIENT);
        sqlite3_step(delMeta);
        sqlite3_finalize(delMeta);
    }

    execSql(db, "COMMIT;");
    return static_cast<jint>(rows.size());
}

JNIEXPORT jint JNICALL
Java_com_openminis_app_data_kb_SqliteVecBridge_nativeDeleteByKbId(
    JNIEnv* env,
    jobject /* thiz */,
    jlong handle,
    jstring kbId) {
    if (handle == 0L || !kbId) return 0;
    std::string target = jstringToStd(env, kbId);
    if (target.empty()) return 0;

    std::lock_guard<std::mutex> lock(g_db_mutex);
    auto* db = reinterpret_cast<sqlite3*>(handle);
    if (!execSql(db, "BEGIN IMMEDIATE;")) return -1;

    std::vector<std::pair<sqlite3_int64, int>> rows;
    sqlite3_stmt* qStmt = nullptr;
    if (sqlite3_prepare_v2(db, "SELECT vec_rowid, dim FROM kb_vec_meta WHERE kb_id = ?;", -1, &qStmt, nullptr) == SQLITE_OK) {
        sqlite3_bind_text(qStmt, 1, target.c_str(), -1, SQLITE_TRANSIENT);
        while (sqlite3_step(qStmt) == SQLITE_ROW) {
            rows.emplace_back(sqlite3_column_int64(qStmt, 0), sqlite3_column_int(qStmt, 1));
        }
        sqlite3_finalize(qStmt);
    }

    for (const auto& item : rows) {
        deleteVecRow(db, item.first, item.second);
    }

    sqlite3_stmt* delMeta = nullptr;
    if (sqlite3_prepare_v2(db, "DELETE FROM kb_vec_meta WHERE kb_id = ?;", -1, &delMeta, nullptr) == SQLITE_OK) {
        sqlite3_bind_text(delMeta, 1, target.c_str(), -1, SQLITE_TRANSIENT);
        sqlite3_step(delMeta);
        sqlite3_finalize(delMeta);
    }

    execSql(db, "COMMIT;");
    return static_cast<jint>(rows.size());
}

JNIEXPORT jint JNICALL
Java_com_openminis_app_data_kb_SqliteVecBridge_nativeCount(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jlong handle) {
    if (handle == 0L) return 0;
    std::lock_guard<std::mutex> lock(g_db_mutex);
    auto* db = reinterpret_cast<sqlite3*>(handle);
    sqlite3_stmt* stmt = nullptr;
    int total = 0;
    if (sqlite3_prepare_v2(db, "SELECT COUNT(*) FROM kb_vec_meta;", -1, &stmt, nullptr) == SQLITE_OK) {
        if (sqlite3_step(stmt) == SQLITE_ROW) {
            total = sqlite3_column_int(stmt, 0);
        }
        sqlite3_finalize(stmt);
    }
    return total;
}

JNIEXPORT jobjectArray JNICALL
Java_com_openminis_app_data_kb_SqliteVecBridge_nativeSearch(
    JNIEnv* env,
    jobject /* thiz */,
    jlong handle,
    jfloatArray queryVector,
    jobjectArray kbIds,
    jint topK) {
    jclass strClass = env->FindClass("java/lang/String");
    if (handle == 0L || !queryVector || topK <= 0) {
        return env->NewObjectArray(0, strClass, nullptr);
    }
    jsize dim = env->GetArrayLength(queryVector);
    if (dim <= 0) {
        return env->NewObjectArray(0, strClass, nullptr);
    }

    std::vector<std::string> filterKbIds;
    if (kbIds) {
        jsize kbLen = env->GetArrayLength(kbIds);
        for (jsize i = 0; i < kbLen; ++i) {
            auto jKb = reinterpret_cast<jstring>(env->GetObjectArrayElement(kbIds, i));
            std::string s = jstringToStd(env, jKb);
            if (!s.empty()) filterKbIds.push_back(std::move(s));
            if (jKb) env->DeleteLocalRef(jKb);
        }
    }

    std::lock_guard<std::mutex> lock(g_db_mutex);
    auto* db = reinterpret_cast<sqlite3*>(handle);
    std::string vecTable = "kb_vec_" + std::to_string(dim);
    if (!tableExists(db, vecTable)) {
        return env->NewObjectArray(0, strClass, nullptr);
    }

    jfloat* vecPtr = env->GetFloatArrayElements(queryVector, nullptr);
    if (!vecPtr) {
        return env->NewObjectArray(0, strClass, nullptr);
    }

    int probeK = filterKbIds.empty()
        ? static_cast<int>(topK)
        : std::min(std::max(static_cast<int>(topK) * 8, 64), 512);

    std::ostringstream sql;
    sql << "SELECT m.chunk_id, v.distance "
        << "FROM " << vecTable << " v "
        << "JOIN kb_vec_meta m ON m.vec_rowid = v.rowid "
        << "WHERE v.embedding MATCH ? AND k = ? ";
    if (!filterKbIds.empty()) {
        sql << "AND m.kb_id IN (";
        for (size_t i = 0; i < filterKbIds.size(); ++i) {
            if (i > 0) sql << ",";
            sql << "?";
        }
        sql << ") ";
    }
    sql << "ORDER BY v.distance ASC LIMIT ?;";

    std::vector<std::string> results;
    sqlite3_stmt* stmt = nullptr;
    if (sqlite3_prepare_v2(db, sql.str().c_str(), -1, &stmt, nullptr) == SQLITE_OK) {
        int bindIdx = 1;
        sqlite3_bind_blob(stmt, bindIdx++, vecPtr, static_cast<int>(dim * sizeof(float)), SQLITE_TRANSIENT);
        sqlite3_bind_int(stmt, bindIdx++, probeK);
        for (const auto& kb : filterKbIds) {
            sqlite3_bind_text(stmt, bindIdx++, kb.c_str(), -1, SQLITE_TRANSIENT);
        }
        sqlite3_bind_int(stmt, bindIdx++, static_cast<int>(topK));

        while (sqlite3_step(stmt) == SQLITE_ROW) {
            const unsigned char* cid = sqlite3_column_text(stmt, 0);
            double dist = sqlite3_column_double(stmt, 1);
            if (cid) {
                std::ostringstream item;
                item << reinterpret_cast<const char*>(cid) << "\t" << dist;
                results.push_back(item.str());
            }
        }
        sqlite3_finalize(stmt);
    } else {
        LOGE("nativeSearch prepare failed: %s", sqlite3_errmsg(db));
    }

    env->ReleaseFloatArrayElements(queryVector, vecPtr, JNI_ABORT);

    jobjectArray out = env->NewObjectArray(static_cast<jsize>(results.size()), strClass, nullptr);
    for (size_t i = 0; i < results.size(); ++i) {
        jstring s = env->NewStringUTF(results[i].c_str());
        env->SetObjectArrayElement(out, static_cast<jsize>(i), s);
        env->DeleteLocalRef(s);
    }
    return out;
}

}  // extern "C"

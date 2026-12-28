cmake_minimum_required(VERSION 3.22.1)
project(minis_native CXX C)

add_library(pty_bridge SHARED pty_bridge.c)

# T283: NDK signal handler for native crashes (SIGSEGV/SIGABRT/...).
# Separate library so loadLibrary() can pull it in independently of
# pty_bridge — the crash handler must be installed before any other
# native lib has a chance to fault.
add_library(minis_crash_handler SHARED crash_handler.cpp)

# [T-android-text-segmenter] CppJieba JNI bridge for TextSegmenter's Chinese
# path. cppjieba is header-only (no static lib to build); this version vendors
# limonp inline, so a single include root (cppjieba/include) is all it needs.
# Headers are included as "cppjieba/<Name>.hpp", so we add the parent dir.
add_library(jieba_jni SHARED jieba_jni.cpp)
target_include_directories(jieba_jni PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/cppjieba/include
)

# Embedded SQLite 3.47 + sqlite-vec v0.1.6 vector engine for on-device RAG
add_library(minis_vec SHARED
    sqlite_vec/sqlite3.c
    sqlite_vec/sqlite-vec.c
    sqlite_vec_jni.cpp
)
target_include_directories(minis_vec PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/sqlite_vec
)
target_compile_definitions(minis_vec PRIVATE
    SQLITE_CORE=1
    SQLITE_VEC_STATIC=1
    SQLITE_THREADSAFE=1
    SQLITE_OMIT_LOAD_EXTENSION=1
)
target_compile_options(minis_vec PRIVATE
    -O2
    -fvisibility=hidden
)

find_library(log-lib log)
target_link_libraries(pty_bridge ${log-lib})
target_link_libraries(minis_crash_handler ${log-lib})
target_link_libraries(jieba_jni ${log-lib})
target_link_libraries(minis_vec ${log-lib})

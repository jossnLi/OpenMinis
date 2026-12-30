#!/usr/bin/env bash
set -euo pipefail

# Clone pinned llama.cpp release tag for native Android (arm64-v8a) JNI build.
LLAMA_TAG="${LLAMA_CPP_TAG:-v1.2.0}"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TARGET_DIR="$ROOT_DIR/src/android/app/src/main/cpp/llama.cpp"

if [ -f "$TARGET_DIR/CMakeLists.txt" ] && [ -f "$TARGET_DIR/include/llama.h" ]; then
  echo "[prepare_llama_cpp] Existing llama.cpp checkout found at $TARGET_DIR"
  exit 0
fi

rm -rf "$TARGET_DIR"
mkdir -p "$(dirname "$TARGET_DIR")"

echo "[prepare_llama_cpp] Cloning ggml-org/llama.cpp @ $LLAMA_TAG ..."
git clone --depth 1 --branch "$LLAMA_TAG" https://github.com/ggml-org/llama.cpp.git "$TARGET_DIR"
echo "[prepare_llama_cpp] Ready at $TARGET_DIR"

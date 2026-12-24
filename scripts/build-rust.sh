#!/usr/bin/env bash
set -euo pipefail
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
cd "$(dirname "$0")/../rust/void_core"
cargo build --release
cargo run --release --bin uniffi-bindgen -- generate \
  --library target/release/libvoid_core.so \
  --language kotlin \
  --out-dir ../../app/src/main/java
cargo ndk -t arm64-v8a -t armeabi-v7a \
  -o ../../app/src/main/jniLibs build --release

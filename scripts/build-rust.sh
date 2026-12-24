#!/usr/bin/env bash
set -euo pipefail
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
cd "$(dirname "$0")/../rust/void_core"
PROFILE="${VOID_RUST_PROFILE:-release}"
if [ "$PROFILE" = "release" ]; then
  CARGO_PROFILE="--release"
else
  CARGO_PROFILE=""
fi
cargo build $CARGO_PROFILE --locked
cargo run $CARGO_PROFILE --locked --features cli --bin uniffi-bindgen -- generate \
  --library "target/$PROFILE/libvoid_core.so" \
  --language kotlin \
  --out-dir ../../app/src/main/java
cargo ndk -t arm64-v8a -t armeabi-v7a \
  -o ../../app/src/main/jniLibs build $CARGO_PROFILE --locked

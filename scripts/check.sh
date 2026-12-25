#!/usr/bin/env bash
set -e
export ANDROID_HOME="$HOME/Android/Sdk"
unset ANDROID_SDK_ROOT
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/28.2.13676358"
VOID_RUST_PROFILE=debug bash scripts/build-rust.sh
bash gradlew assembleDebug

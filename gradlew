#!/usr/bin/env bash
# Bootstrap wrapper: gradle-wrapper.jar is binary and cannot be pushed through
# the GitHub connector, so download the pinned Gradle distribution once and
# run it. If a real wrapper jar appears, prefer it.
set -e
cd "$(dirname "$0")"
if [ -f gradle/wrapper/gradle-wrapper.jar ]; then
  exec java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain "$@"
fi
GRADLE_VERSION="9.5.0"
CACHE_DIR="${GRADLE_USER_HOME:-$HOME/.gradle}/void-wrapper"
GRADLE_BIN="$CACHE_DIR/gradle-$GRADLE_VERSION/bin/gradle"
if [ ! -x "$GRADLE_BIN" ]; then
  mkdir -p "$CACHE_DIR"
  ZIP="$CACHE_DIR/gradle-$GRADLE_VERSION-bin.zip"
  curl -fL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP"
  unzip -q -o "$ZIP" -d "$CACHE_DIR"
fi
exec "$GRADLE_BIN" "$@"

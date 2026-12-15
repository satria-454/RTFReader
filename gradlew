#!/usr/bin/env sh
set -eu

DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
APP_BASE_NAME=${0##*/}

GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
WRAPPER_JAR="$DIR/gradle/wrapper/gradle-wrapper.jar"

if [ ! -f "$WRAPPER_JAR" ]; then
  if command -v gradle >/dev/null 2>&1; then
    (cd "$DIR" && gradle wrapper --gradle-version 8.9 --no-daemon)
  else
    echo "ERROR: gradle-wrapper.jar tidak ditemukan dan gradle CLI tidak tersedia." >&2
    exit 1
  fi
fi

exec java \
  -Xmx2048m \
  -Dfile.encoding=UTF-8 \
  -classpath "$WRAPPER_JAR" \
  org.gradle.wrapper.GradleWrapperMain "$@"

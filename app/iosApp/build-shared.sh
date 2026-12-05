#!/bin/sh
set -e

# Gradle 8.14 runs on JDK 17 to 24.
if [ -z "$JAVA_HOME" ]; then
  for candidate in \
    "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
    "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" \
    "/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
    "/usr/local/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"; do
    if [ -d "$candidate" ]; then
      JAVA_HOME="$candidate"
      break
    fi
  done
fi
if [ -z "$JAVA_HOME" ]; then
  echo "error: no JDK found. Set JAVA_HOME to a JDK between 17 and 24."
  exit 1
fi
export JAVA_HOME

cd "$SRCROOT/.."
./gradlew :features:embedAndSignAppleFrameworkForXcode

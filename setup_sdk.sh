#!/bin/bash
# Android SDK + Gradle setup for HrOscBridge build
set -e
TOOLS_DIR="/c/Users/kulim/hr-osc-bridge/tools"
SDK_DIR="/c/Users/kulim/hr-osc-bridge/android-sdk"
mkdir -p "$TOOLS_DIR" "$SDK_DIR"
cd "$TOOLS_DIR"

# 1. Android command-line tools
if [ ! -d "$SDK_DIR/cmdline-tools/latest" ]; then
  echo "== downloading cmdline-tools =="
  for v in 13114758 11076708; do
    URL="https://dl.google.com/android/repository/commandlinetools-win-${v}_latest.zip"
    if curl -sfL -o cmdline-tools.zip "$URL"; then echo "got $URL"; break; fi
  done
  unzip -q -o cmdline-tools.zip -d cmdline-tools-tmp
  mkdir -p "$SDK_DIR/cmdline-tools"
  rm -rf "$SDK_DIR/cmdline-tools/latest"
  mv cmdline-tools-tmp/cmdline-tools "$SDK_DIR/cmdline-tools/latest"
  rm -rf cmdline-tools-tmp cmdline-tools.zip
fi

export JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(which java)")")")"
SDKMGR="$SDK_DIR/cmdline-tools/latest/bin/sdkmanager.bat"

# 2. Platforms + build tools
echo "== installing platform + build-tools =="
yes | "$SDKMGR" --sdk_root="$SDK_DIR" "platforms;android-34" "build-tools;34.0.0" "platform-tools" > sdk_install.log 2>&1
echo "sdk install done"

# 3. Gradle
if [ ! -d "$TOOLS_DIR/gradle-8.7" ]; then
  echo "== downloading gradle 8.7 =="
  curl -sfL -o gradle.zip "https://services.gradle.org/distributions/gradle-8.7-bin.zip"
  unzip -q -o gradle.zip -d "$TOOLS_DIR"
  rm gradle.zip
fi
echo "== setup complete =="
ls "$TOOLS_DIR"
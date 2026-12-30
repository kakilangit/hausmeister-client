#!/bin/sh
# Installs the Android platform the app compiles against, where a CI image may lack it.
set -eu

"${ANDROID_HOME:?is not set}/cmdline-tools/latest/bin/sdkmanager" "platforms;android-37.2"

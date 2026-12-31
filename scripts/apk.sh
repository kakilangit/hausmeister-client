#!/bin/sh
# Builds the minified release APK. With the four variables set it is signed and verified; with none it is
# unsigned; with some it is refused. No password is printed.
set -eu

cd "$(dirname "$0")/.."

set_names=''
missing=''
for name in HAUSMEISTER_ANDROID_KEYSTORE HAUSMEISTER_ANDROID_KEY_ALIAS \
    HAUSMEISTER_ANDROID_STORE_PASSWORD HAUSMEISTER_ANDROID_KEY_PASSWORD; do
    eval "value=\${$name:-}"
    if [ -n "$value" ]; then
        set_names="$set_names $name"
    else
        missing="$missing $name"
    fi
done
if [ -n "$set_names" ] && [ -n "$missing" ]; then
    echo "apk: the signing key is named in part; missing:$missing" >&2
    exit 1
fi

out=android/build/outputs/apk/release
# An APK of an earlier run must not pass for this one.
rm -rf "$out"
./gradlew --console=plain :android:assembleRelease

if [ -z "$set_names" ]; then
    echo "apk: UNSIGNED, no signing key is named: $out/android-release-unsigned.apk"
    exit 0
fi

apk=$out/android-release.apk
tools=$(find "${ANDROID_HOME:?is not set}/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -n 1)
certs=$("$tools/apksigner" verify --print-certs "$apk")
digest=$(printf '%s\n' "$certs" | sed -n 's/.*certificate SHA-256 digest: *//p' | sort -u)
if [ -z "$digest" ]; then
    echo "apk: apksigner gave no certificate digest for $apk" >&2
    exit 1
fi
echo "apk: signed and verified: $apk"
echo "apk: certificate SHA-256: $digest"

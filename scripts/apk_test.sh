#!/bin/sh
# The guarantee: `make apk` signs with the key named in the environment or with none, refuses a key
# named in part, and shows no password. The key made here is thrown away.
set -eu

cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work" android/build/outputs/apk/release' EXIT

names='HAUSMEISTER_ANDROID_KEYSTORE HAUSMEISTER_ANDROID_KEY_ALIAS HAUSMEISTER_ANDROID_STORE_PASSWORD HAUSMEISTER_ANDROID_KEY_PASSWORD'
# shellcheck disable=SC2086 # one word for each name; a real key in the environment must not be used here
unset $names

fail() {
    echo "apk_test: $1" >&2
    exit 1
}

password="throwaway-$$-$(date +%s)"
THROWAWAY=$password keytool -genkeypair -keystore "$work/key" -alias throwaway -keyalg RSA -keysize 2048 \
    -validity 1 -dname CN=throwaway -storepass:env THROWAWAY -keypass:env THROWAWAY >/dev/null 2>&1
digest=$(THROWAWAY=$password keytool -list -v -keystore "$work/key" -storepass:env THROWAWAY |
    sed -n 's/.*SHA256: *//p' | tr -d ':' | tr 'A-F' 'a-f')
[ -n "$digest" ] || fail "no digest for the throwaway key"

# Each name left out in turn.
for missing in $names; do
    (
        export HAUSMEISTER_ANDROID_KEYSTORE="$work/key" HAUSMEISTER_ANDROID_KEY_ALIAS=throwaway
        export HAUSMEISTER_ANDROID_STORE_PASSWORD="$password" HAUSMEISTER_ANDROID_KEY_PASSWORD="$password"
        unset "$missing"
        ! make apk >"$work/partial" 2>&1
    ) || fail "a build without $missing passed"
    grep -q "missing: $missing\$" "$work/partial" || fail "the refusal did not name $missing"
    ! grep -q "$password" "$work/partial" || fail "the refusal printed a password"
done

make apk >"$work/none" 2>&1 || {
    cat "$work/none" >&2
    fail "the unsigned build failed"
}
grep -q 'UNSIGNED' "$work/none" || fail "the unsigned APK was not said to be unsigned"
apk=android/build/outputs/apk/release/android-release-unsigned.apk
[ -f "$apk" ] || fail "no unsigned APK"
[ ! -f android/build/outputs/apk/release/android-release.apk ] || fail "a signed APK was built without a key"

HAUSMEISTER_ANDROID_KEYSTORE="$work/key" HAUSMEISTER_ANDROID_KEY_ALIAS=throwaway \
    HAUSMEISTER_ANDROID_STORE_PASSWORD="$password" HAUSMEISTER_ANDROID_KEY_PASSWORD="$password" \
    make apk >"$work/all" 2>&1 || {
    sed "s/$password/***/g" "$work/all" >&2
    fail "the signed build failed"
}
grep -q 'android/build/outputs/apk/release/android-release.apk' "$work/all" || fail "the APK's path was not printed"
grep -q "$digest" "$work/all" || fail "the certificate digest of the throwaway key was not printed"
[ -s android/build/outputs/mapping/release/mapping.txt ] || fail "the release was not minified"
! grep -q "$password" "$work/all" || fail "a password was printed"
! grep -rqa "$password" android/build build .gradle || fail "a password was written"

echo "apk_test: ok"

#!/bin/sh
# The guarantee: `stamp.sh --check` refuses a stamp that no longer matches the shared files.
set -eu

scripts=$(cd "$(dirname "$0")" && pwd)
repo=$(mktemp -d)
trap 'rm -rf "$repo"' EXIT

mkdir -p "$repo/scripts" "$repo/core" "$repo/contract" "$repo/gradle" "$repo/android"
cp "$scripts/stamp.sh" "$repo/scripts/"
git -C "$repo" init -q
echo 'one' >"$repo/core/a.kt"
echo '{}' >"$repo/contract/v1.schema.json"
echo '[versions]' >"$repo/gradle/libs.versions.toml"
echo '0.0.0' >"$repo/android/version.txt"

fail() {
    echo "stamp_test: $1" >&2
    exit 1
}

check() {
    sh "$repo/scripts/stamp.sh" --check 2>/dev/null
}

stamp() {
    sh "$repo/scripts/stamp.sh"
}

check && fail "a missing stamp passed"
stamp
check || fail "a fresh stamp was refused"

for file in core/a.kt contract/v1.schema.json gradle/libs.versions.toml; do
    echo 'changed' >>"$repo/$file"
    check && fail "a change to $file passed"
    stamp
done

echo 'new' >"$repo/core/b.kt"
check && fail "a new core file passed"
stamp

rm "$repo/core/b.kt"
check && fail "a removed core file passed"
stamp

echo 'app' >"$repo/android/app.kt"
check || fail "a change under android/ alone made the stamp stale"

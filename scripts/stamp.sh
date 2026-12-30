#!/bin/sh
# Writes <client>/core.stamp for every client folder (one that has a version.txt): one sha256 over
# what every client is built from. A change to shared code then changes a file in each client's
# folder, so release-please counts it for each of them. With --check it only compares.
set -eu

cd "$(dirname "$0")/.."

mode=write
case "${1-}" in
    "") ;;
    --check) mode=check ;;
    *)
        echo "usage: $0 [--check]" >&2
        exit 2
        ;;
esac

# The files git knows or would add, so build output never counts. A deleted file is left out.
files=$(git ls-files --cached --others --exclude-standard -- core contract gradle/libs.versions.toml | LC_ALL=C sort -u)
if [ -z "$files" ]; then
    echo "stamp: no shared files found" >&2
    exit 1
fi

sums=$(printf '%s\n' "$files" | while IFS= read -r file; do
    if [ -f "$file" ]; then
        shasum -a 256 "$file" || exit 1
    fi
done)
stamp=$(printf '%s\n' "$sums" | shasum -a 256 | cut -d ' ' -f 1)

clients=0
stale=0
for version in */version.txt; do
    [ -f "$version" ] || continue
    clients=$((clients + 1))
    target="${version%/version.txt}/core.stamp"
    if [ "$mode" = write ]; then
        printf '%s\n' "$stamp" >"$target"
    elif [ ! -f "$target" ] || [ "$(cat "$target")" != "$stamp" ]; then
        echo "stamp: $target is stale; run 'make stamp' and commit it" >&2
        stale=1
    fi
done

if [ "$clients" -eq 0 ]; then
    echo "stamp: no client folder with a version.txt" >&2
    exit 1
fi
exit "$stale"

#!/usr/bin/env bash
# Run by release.yml before building. Checks that the tag matches the version in
# app/build.gradle, that the tagged commit is on main, that versionCode has
# increased since the previous release and that the changelog has been written.
#
# Usage: ./scripts/check-release-version.sh <tag>   (e.g. v2.3.0)
# Needs the whole history including tags (actions/checkout with fetch-depth: 0).
set -euo pipefail

cd "$(dirname "$0")/.."

gradle_file=app/build.gradle
changelog_dir=fastlane/metadata/android/en-US/changelogs

[[ $# -eq 1 ]] || {
    echo "usage: $0 <tag>" >&2
    exit 1
}
tag=$1
failed=0

fail() {
    echo "::error::$*"
    failed=1
}

read_code() {
    sed -n 's/^ *versionCode \([0-9]*\)$/\1/p'
}

version_name=$(sed -n 's/^ *versionName "\(.*\)"$/\1/p' "$gradle_file")
version_code=$(read_code <"$gradle_file")

[[ $tag == "v$version_name" ]] ||
    fail "tag $tag does not match versionName \"$version_name\" in $gradle_file (expected v$version_name)"

IFS=. read -r major minor patch <<<"$version_name"
[[ $version_code == $((major * 1000000 + minor * 1000 + patch)) ]] ||
    fail "versionCode $version_code does not belong to versionName $version_name"

# The tag of a feature branch would release code which never reaches main.
if git rev-parse -q --verify refs/remotes/origin/main >/dev/null; then
    git merge-base --is-ancestor "$tag" origin/main ||
        fail "tag $tag points to a commit which is not on main"
else
    echo "origin/main is not available, skipping the check of the branch."
fi

if previous_tag=$(git describe --tags --abbrev=0 --match 'v*' "$tag^" 2>/dev/null); then
    previous_code=$(git show "$previous_tag:$gradle_file" | read_code)
    ((version_code > previous_code)) ||
        fail "versionCode $version_code is not higher than $previous_code of the previous release $previous_tag"
else
    echo "No previous release found, skipping the comparison of versionCode."
fi

changelog=$changelog_dir/$version_code.txt
if [[ ! -s $changelog ]]; then
    fail "changelog $changelog is missing"
elif grep -q '^TODO' "$changelog"; then
    fail "changelog $changelog still contains the placeholder"
fi

((failed == 0)) || exit 1
echo "Release $tag: versionName $version_name, versionCode $version_code"

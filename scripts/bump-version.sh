#!/usr/bin/env bash
# Sets versionName and versionCode in app/build.gradle, creates the changelog
# file, then commits and tags the release locally. Nothing is pushed, see
# "Releasing" in the README.
#
# Usage: ./scripts/bump-version.sh MAJOR.MINOR.PATCH
#
# versionCode = MAJOR * 1000000 + MINOR * 1000 + PATCH (2.2.6 -> 2002006), so it
# always increases with the version. Both values stay literals in build.gradle,
# because the update checker of F-Droid reads them from there.
set -euo pipefail

cd "$(dirname "$0")/.."

gradle_file=app/build.gradle
changelog_dir=fastlane/metadata/android/en-US/changelogs

die() {
    echo "error: $*" >&2
    exit 1
}

[[ $# -eq 1 ]] || die "usage: $0 MAJOR.MINOR.PATCH (e.g. 2.3.0)"
version=$1

# Minor and patch must stay below 1000, otherwise they would overflow into the
# next component of versionCode.
[[ $version =~ ^(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})$ ]] ||
    die "'$version' is not MAJOR.MINOR.PATCH with all parts below 1000"
version_code=$((BASH_REMATCH[1] * 1000000 + BASH_REMATCH[2] * 1000 + BASH_REMATCH[3]))
tag="v$version"

current_name=$(sed -n 's/^ *versionName "\(.*\)"$/\1/p' "$gradle_file")
current_code=$(sed -n 's/^ *versionCode \([0-9]*\)$/\1/p' "$gradle_file")
[[ -n $current_name && -n $current_code ]] || die "could not read versionName and versionCode from $gradle_file"

# Validate everything before changing anything, so a refused run leaves the
# working tree untouched.
((version_code > current_code)) ||
    die "$version (versionCode $version_code) is not higher than the current version $current_name ($current_code)"
[[ -z $(git status --porcelain) ]] || die "working tree is not clean, commit your changes first"
! git rev-parse -q --verify "refs/tags/$tag" >/dev/null || die "tag $tag already exists"
changelog=$changelog_dir/$version_code.txt
[[ ! -e $changelog ]] || die "$changelog already exists"

sed -i \
    -e "s/^\( *versionCode \)[0-9]*$/\1$version_code/" \
    -e "s/^\( *versionName \)\".*\"$/\1\"$version\"/" \
    "$gradle_file"
echo "TODO: describe the changes in $version" >"$changelog"

git add "$gradle_file" "$changelog"
git commit -q -m "chore: Release $version"
git tag -a "$tag" -m "Release $version"

cat <<MESSAGE
Version set to $version (versionCode $version_code), committed and tagged as $tag.
Next:
  1. Describe the changes in $changelog
  2. git commit -a --amend --no-edit && git tag -f -a $tag -m "Release $version"
  3. git push && git push origin $tag
MESSAGE

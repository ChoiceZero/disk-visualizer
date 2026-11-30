#!/usr/bin/env bash
# Works out the next version for a release channel from the repo's git tags.
#
#   next-version.sh release      -> stable version  x.x.y    (tag vX.Y.Z)
#   next-version.sh prerelease   -> pre-release     x.x.x.y  (tag vX.Y.Z.N)
#
# Stable releases bump the last number of the latest stable tag, starting at 0.0.1.
# Pre-releases are numbered builds of the *next* stable version: after v0.0.1 they are
# 0.0.2.1, 0.0.2.2, ... and the count starts again once 0.0.2 is released.
#
# Prints key=value lines (for $GITHUB_OUTPUT):
#   version        the new version
#   tag            its tag (v + version)
#   version_code   Android versionCode; grows with every release and pre-release
#   previous_tag   the tag the release notes start from (last stable tag for a release,
#                  last pre-release tag for a pre-release); empty if there is none
set -euo pipefail

channel="${1:?usage: next-version.sh release|prerelease}"

stable_tags() { git tag --list 'v*' | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | sort -V || true; }
pre_tags()    { git tag --list 'v*' | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$' | sort -V || true; }

last_stable="$(stable_tags | tail -n 1)"
if [[ -n "$last_stable" ]]; then
  IFS=. read -r major minor patch <<<"${last_stable#v}"
  next_stable="$major.$minor.$((patch + 1))"
else
  next_stable="0.0.1"
fi

# versionCode = major * 10^7 + minor * 10^5 + patch * 100 + build. A stable release uses build
# 99, so it sorts after its own pre-releases and before the pre-releases of the next version.
version_code() {
  local major minor patch build
  IFS=. read -r major minor patch build <<<"$1"
  build="${build:-99}"
  if ((major > 200 || minor > 99 || patch > 999 || build > 99)); then
    echo "version $1 does not fit the versionCode scheme" >&2
    exit 1
  fi
  if [[ "$1" == *.*.*.* ]] && ((build > 98)); then
    echo "version $1: too many pre-releases of $major.$minor.$patch" >&2
    exit 1
  fi
  echo $((major * 10000000 + minor * 100000 + patch * 100 + build))
}

case "$channel" in
  release)
    version="$next_stable"
    previous_tag="$last_stable"
    ;;
  prerelease)
    last_build="$(pre_tags | grep -F "v$next_stable." | tail -n 1 || true)"
    build=0
    [[ -n "$last_build" ]] && build="${last_build##*.}"
    version="$next_stable.$((build + 1))"
    previous_tag="$(pre_tags | tail -n 1)"
    ;;
  *)
    echo "unknown channel: $channel" >&2
    exit 1
    ;;
esac

code="$(version_code "$version")"
echo "version=$version"
echo "tag=v$version"
echo "version_code=$code"
echo "previous_tag=$previous_tag"

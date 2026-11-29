#!/usr/bin/env bash
# Checks next-version.sh against a throwaway repo. Run: .github/scripts/test-next-version.sh
set -euo pipefail

script="$(cd "$(dirname "$0")" && pwd)/next-version.sh"
repo="$(mktemp -d)"
trap 'rm -rf "$repo"' EXIT
cd "$repo"
git init -q
git -c user.name=t -c user.email=t@t commit -q --allow-empty -m init

fail=0
expect() { # channel expected-version expected-previous-tag expected-code
  local out
  out="$("$script" "$1")"
  local got_v got_p got_c
  got_v="$(sed -n 's/^version=//p' <<<"$out")"
  got_p="$(sed -n 's/^previous_tag=//p' <<<"$out")"
  got_c="$(sed -n 's/^version_code=//p' <<<"$out")"
  if [[ "$got_v|$got_p|$got_c" != "$2|$3|$4" ]]; then
    echo "FAIL $1: got $got_v|$got_p|$got_c, want $2|$3|$4"
    fail=1
  else
    echo "ok   $1 -> $got_v (notes since '${got_p}', code $got_c)"
  fi
}

expect release 0.0.1 "" 199
expect prerelease 0.0.1.1 "" 101
git tag v0.0.1.1
expect prerelease 0.0.1.2 v0.0.1.1 102
git tag v0.0.1.2
expect release 0.0.1 "" 199
git tag v0.0.1
expect release 0.0.2 v0.0.1 299
expect prerelease 0.0.2.1 v0.0.1.2 201
git tag v0.0.2.1
expect prerelease 0.0.2.2 v0.0.2.1 202
git tag v0.0.2
git tag v0.0.10
expect release 0.0.11 v0.0.10 1199
exit "$fail"

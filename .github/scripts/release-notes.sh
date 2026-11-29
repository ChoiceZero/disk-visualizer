#!/usr/bin/env bash
# Prints Markdown release notes listing the PRs merged between two points in history.
#
#   release-notes.sh <previous_tag> <target>
#
# previous_tag may be empty, in which case every PR up to target is listed.
# Needs the gh CLI with GH_TOKEN and GH_REPO (owner/name) set, and full git history.
set -euo pipefail

previous_tag="${1-}"
target="${2:?usage: release-notes.sh <previous_tag> <target>}"

range="$target"
[[ -n "$previous_tag" ]] && range="$previous_tag..$target"

# Ask GitHub which merged PR each commit came from, so every merge method (squash, rebase,
# merge commit) is covered.
prs="$(
  git rev-list "$range" | while read -r sha; do
    gh api "repos/$GH_REPO/commits/$sha/pulls" \
      --jq '.[] | select(.merged_at != null) | [.number, .title, .user.login, .html_url] | @tsv'
  done | sort -t $'\t' -k1,1n -u
)"

echo "## What's changed"
echo
if [[ -n "$prs" ]]; then
  while IFS=$'\t' read -r _ title author url; do
    echo "- $title by @$author in $url"
  done <<<"$prs"
else
  echo "No pull requests were merged${previous_tag:+ since $previous_tag}."
fi

if [[ -n "$previous_tag" ]]; then
  echo
  echo "**Full changelog**: https://github.com/$GH_REPO/compare/$previous_tag...$target"
fi

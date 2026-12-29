#!/usr/bin/env bash
# Fails when a pull request takes a mod_version that is already taken: by a release, by main or by another open pull request.
# Needs the full history, `gh`, and PR, the number of the pull request.
set -euo pipefail

version_at() {
  git show "$1:gradle.properties" | tr -d '\r' | sed -n 's/^mod_version=//p'
}

# The version a pull request takes, or nothing if it leaves mod_version alone. It is compared with what the branch started from, not with
# main: once another pull request has brought the same number to main, the two look the same, and this one would never be released.
version_taken_by() {
  local number=$1 base=$2 head="refs/checks/$1" first start version
  git fetch --quiet --no-tags origin "+refs/pull/$number/head:$head"
  # --full-history: after a merge of main with the same number, git would leave out the branch's own commit.
  first=$(git log --full-history --topo-order --no-merges --format=%H -G'^mod_version=' "origin/$base..$head" -- gradle.properties | tail -n 1)
  if [ -n "$first" ]; then
    start=$(version_at "$first^")
  else
    start=$(version_at "$(git merge-base "origin/$base" "$head")")
  fi
  version=$(version_at "$head")
  if [ "$version" != "$start" ]; then echo "$version"; fi
}

git fetch --quiet --tags origin '+refs/heads/*:refs/remotes/origin/*'
open=$(gh pr list --state open --limit 200 --json number,baseRefName --jq '.[] | "\(.number) \(.baseRefName)"')
base=$(gh pr view "$PR" --json baseRefName --jq .baseRefName)

mine=$(version_taken_by "$PR" "$base")
if [ -z "$mine" ]; then
  echo "::notice::mod_version does not change: merging this pull request publishes nothing."
  exit 0
fi

main=$(version_at origin/main)
known=$(git tag --list 'v[0-9]*' | sed 's/^v//'; echo "$main")
by=""
if [ -n "$(git tag --list "v$mine")" ]; then
  by="the release v$mine"
elif [ "$mine" = "$main" ]; then
  by="main"
fi

while read -r number its_base; do
  if [ -z "$number" ] || [ "$number" = "$PR" ]; then continue; fi
  its=$(version_taken_by "$number" "$its_base")
  if [ -z "$its" ]; then continue; fi
  known+=$'\n'$its
  if [ "$its" = "$mine" ]; then by="${by:+$by and }pull request #$number"; fi
done <<< "$open"

if [ -n "$by" ]; then
  free=$(sort -V <<< "$known" | tail -n 1 | awk -F. '{ print $1 "." $2 + 1 ".0" }')
  echo "::error file=gradle.properties,title=Version already taken::mod_version $mine is already taken by $by. Take $free."
  exit 1
fi
echo "::notice::mod_version $mine is free: merging this pull request publishes it."

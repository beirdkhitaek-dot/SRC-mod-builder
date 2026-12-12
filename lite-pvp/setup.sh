#!/usr/bin/env bash
# Creates the packwiz project: every mod, URL and hash comes from Modrinth.
# The workflow runs this only when lite-pvp/pack.toml does not exist yet.
set -euo pipefail
cd "$(dirname "$0")"

MC=1.21.11
API=https://api.modrinth.com/v2
UA="beirdkhitaek-dot/SRC-mod-builder (Lite PvP modpack build)"
api() { curl -fsSL --retry 4 --retry-delay 3 -A "$UA" "$@"; }
versions() {
  api -G "$API/project/$1/version" \
    --data-urlencode 'loaders=["fabric"]' \
    --data-urlencode "game_versions=[\"$MC\"]"
}

rm -rf mods pack.toml index.toml skipped.txt
packwiz init -y --name "Lite PvP" --author beirdkhitaek-dot --version 2.0.0 \
  --mc-version "$MC" --modloader fabric --fabric-latest
: > skipped.txt

while read -r slug; do
  [ -n "$slug" ] || continue
  if ! list=$(versions "$slug"); then
    code=$(curl -s -o /dev/null -w '%{http_code}' -A "$UA" "$API/project/$slug")
    [ "$code" = 404 ] || { echo "::error::Modrinth lookup failed for '$slug'"; exit 1; }
    list='[]'
  fi
  if [ "$(jq length <<<"$list")" -eq 0 ]; then
    echo "$slug" >> skipped.txt
    echo "::warning::Skipped $slug: no Fabric version for $MC on Modrinth"
    continue
  fi
  # --project-id never falls back to a search, so a wrong mod cannot slip in
  packwiz modrinth add --project-id "$slug" -y
done < mods.txt

# packwiz can miss dependencies of dependencies, so check every required one
for pass in 1 2 3 4 5; do
  have=$(sed -n 's/^mod-id = "\(.*\)"/\1/p' mods/*.pw.toml)
  missing=""
  for vid in $(sed -n 's/^version = "\(.*\)"/\1/p' mods/*.pw.toml); do
    for dep in $(api "$API/version/$vid" | jq -r '.dependencies[] | select(.dependency_type=="required") | .project_id // empty'); do
      grep -qx "$dep" <<<"$have" || missing="$missing $dep"
    done
  done
  missing=$(tr ' ' '\n' <<<"$missing" | sed '/^$/d' | sort -u)
  [ -z "$missing" ] && break
  [ "$pass" -eq 5 ] && { echo "::error::Unresolved dependencies: $missing"; exit 1; }
  for dep in $missing; do
    packwiz modrinth add --project-id "$dep" -y
  done
done
packwiz refresh

#!/usr/bin/env bash
# The plugins of the collection: every <category>/<plugin>/ with a build.gradle, without common/.
#
#   plugins.sh list                     all plugins, one path per line
#   plugins.sh changed <from> <to>      plugins to release: own files changed, or common/ that they contain
#   plugins.sh affected <from> <to>     plugins to build: the same, or all when the shared build changed
set -euo pipefail

list() {
  git ls-files '*/*/build.gradle' | grep -E '^[^/]+/[^/]+/build\.gradle$' | grep -v '^common/' | sed 's|/build\.gradle$||'
}

changed() {
  local files plugin module modules
  files=$(git diff --name-only "$1" "$2" --)
  modules=$(grep -oE '^common/[^/]+/' <<< "$files" | cut -d/ -f2 | sort -u || true)
  # nb-common-ui contains nb-common-utils: a change of the utils also reaches the users of the UI module
  if grep -qx nb-common-utils <<< "$modules"; then modules+=$'\nnb-common-ui'; fi
  while read -r plugin; do
    if grep -q "^$plugin/" <<< "$files"; then
      echo "$plugin"
      continue
    fi
    for module in $modules; do
      if grep -q "project(':$module')" "$plugin/build.gradle"; then echo "$plugin"; break; fi
    done
  done < <(list)
}

affected() {
  if git diff --name-only "$1" "$2" -- | grep -qE '^(gradle/|gradlew$|gradle\.properties$|(build|settings)\.gradle$|\.github/(workflows/plugins\.yml|scripts/plugins\.sh)$)'; then
    list
  else
    changed "$1" "$2"
  fi
}

"$@"

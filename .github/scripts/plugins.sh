#!/usr/bin/env bash
# The plugins of the collection: every <category>/<plugin>/ with a build.gradle, without common/.
#
#   plugins.sh list                     all plugins, one path per line
#   plugins.sh changed <from> <to>      plugins with changes of their own or in common/ that they contain
#   plugins.sh releases <from> <to>     plugins to release: the same, without those that are new;
#                                       none when the message of <to> contains [skip release]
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

# a push that adds a plugin does not release it: its first release is started by hand or comes with its next change
releases() {
  local plugin
  if [[ "$(git log -1 --format=%B "$2")" == *'[skip release]'* ]]; then return; fi
  while read -r plugin; do
    if git cat-file -e "$1:$plugin/build.gradle" 2>/dev/null; then echo "$plugin"; fi
  done < <(changed "$1" "$2")
}

affected() {
  local files
  files=$(git diff --name-only "$1" "$2" --) # no pipe: grep -q would stop git in a long list, which pipefail counts as "no match"
  if grep -qE '^(gradle/|gradlew$|gradle\.properties$|(build|settings)\.gradle$|\.github/(workflows/plugins\.yml|scripts/plugins\.sh)$)' <<< "$files"; then
    list
  else
    changed "$1" "$2"
  fi
}

"$@"

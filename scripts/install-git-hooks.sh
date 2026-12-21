#!/bin/sh
set -eu

repo_root=$(git rev-parse --show-toplevel)
cd "$repo_root"

git config core.hooksPath .githooks
chmod +x .githooks/pre-commit .githooks/commit-msg scripts/install-git-hooks.sh

printf 'Installed ModVoxel git hooks via core.hooksPath=.githooks\n'
printf 'Verify with: git config --get core.hooksPath\n'

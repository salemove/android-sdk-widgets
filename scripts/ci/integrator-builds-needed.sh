#!/usr/bin/env bash
# Prints "true" when a pull request changes something that can affect an
# integrator's build, so ci.yml must run integrator-compat/run.sh, else "false".
# Compares HEAD, the PR merge commit, with its first parent, the base branch,
# so the checkout needs fetch-depth 2.
set -euo pipefail

cd "$(dirname "$0")/../.."

paths=(
  version.properties
  gradle/
  gradle.properties
  build.gradle
  settings.gradle
  widgetssdk/build.gradle
  integrator-compat/
  scripts/ci/integrator-builds-needed.sh
  .github/workflows/ci.yml
  .github/actions/setup-android-build/
)

git diff --quiet HEAD^1 HEAD -- "${paths[@]}" && status=0 || status=$?

case "$status" in
  0) echo false ;;
  1) echo true ;;
  *) echo "::error::could not compare the pull request with its base" >&2; exit 1 ;;
esac

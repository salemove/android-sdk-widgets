#!/usr/bin/env bash
# Fails when version.properties pins any -SNAPSHOT version. Release branches
# and master must only depend on published Core SDK / Telemetry releases.
set -euo pipefail

cd "$(dirname "$0")/../.."

snapshots="$(grep -- '-SNAPSHOT' version.properties)" && status=0 || status=$?

if [[ "$status" -ge 2 ]]; then
  echo "::error::could not read version.properties"
  exit 1
fi

if [[ "$status" -eq 0 ]]; then
  # %0A renders as a line break in GitHub annotations.
  echo "::error file=version.properties::-SNAPSHOT versions are not allowed on this branch:%0A${snapshots//$'\n'/%0A}"
  exit 1
fi

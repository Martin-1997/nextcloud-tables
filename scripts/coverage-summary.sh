#!/usr/bin/env bash
# Prints the line coverage of each module as a Markdown table.
# Run `./gradlew createDebugUnitTestCoverageReport createDevDebugUnitTestCoverageReport` first.
set -euo pipefail
cd "$(dirname "$0")/.."

echo "| Module | Covered lines | Lines | Coverage |"
echo "|---|---:|---:|---:|"
find . -path '*/build/reports/coverage/test/*' -name 'report.xml' | sort | while read -r report; do
  module="$(cut -d/ -f2 <<<"$report")"
  # The last counter contains the sum of the whole report
  counter="$(grep -o '<counter type="LINE"[^>]*>' "$report" | tail -n 1)"
  missed="$(sed -E 's/.*missed="([0-9]+)".*/\1/' <<<"$counter")"
  covered="$(sed -E 's/.*covered="([0-9]+)".*/\1/' <<<"$counter")"
  lines=$((missed + covered))
  echo "| \`$module\` | $covered | $lines | $((lines == 0 ? 0 : 100 * covered / lines)) % |"
done

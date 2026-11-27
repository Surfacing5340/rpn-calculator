#!/usr/bin/env bash
# Retries the fdroiddata merge request until GitLab's new-account gate lifts.
# Safe to run repeatedly: once the MR exists it does nothing.
set -uo pipefail

PROJ=/opt/data/work/rpn-calculator
YML="$PROJ/fdroiddata/io.github.rpncalc.yml"
PAYLOAD="$PROJ/fdroiddata/mr-payload.json"
LOG="$PROJ/mr-retry.log"
DONE="$PROJ/.mr-created"
GLAB=/opt/data/toolchain/bin/glab
PY=/opt/hermes/.venv/bin/python3
export HOME=/opt/data
export PATH=/opt/data/toolchain/bin:/usr/local/bin:/usr/bin:/bin

stamp() { date -u +"%Y-%m-%dT%H:%M:%SZ"; }

if [ -f "$DONE" ]; then
  exit 0   # already submitted; stay silent
fi

# Rebuild the request body from the metadata file so it can never drift.
"$PY" - "$YML" "$PAYLOAD" <<'EOF'
import json, sys
yml = open(sys.argv[1]).read()
desc = """New app: RPN Calculator

- **applicationId**: `io.github.rpncalc`
- **License**: GPL-3.0-or-later
- **Source**: https://github.com/Surfacing5340/rpn-calculator (tag `v1.0.0`)
- **Description**: an offline RPN calculator in the style of the HP-12C: four-level stack, ten memory registers, `sqrt`, `1/x`, `y^x`, percent functions and the five time-value-of-money keys (`n`, `i`, `PV`, `PMT`, `FV`). One screen, no permissions, no network code, no analytics, no proprietary dependencies.

Build notes:

- `./gradlew assembleRelease`, `subdir: app`, `gradle: - yes`
- compileSdk/targetSdk 35, minSdk 21, Kotlin 2.0.21, AGP 8.6.1, Gradle 8.9 (all pinned)
- no prebuilt binaries, no signing config in the repo
- verified a fresh `git clone --depth 1 --branch v1.0.0` builds with only `ANDROID_HOME` set

I am the author of the app and confirm it contains no proprietary code, no tracking and no anti-features.
"""
json.dump({"source_branch": "add-rpn-calculator", "target_branch": "master",
           "source_project_id": 89453686, "title": "New app: RPN Calculator",
           "description": desc, "remove_source_branch": True},
          open(sys.argv[2], "w"))
EOF

out=$("$GLAB" api --method POST "projects/36528/merge_requests" --input "$PAYLOAD" 2>&1)

if printf '%s' "$out" | grep -q '"iid"'; then
  iid=$(printf '%s' "$out" | "$PY" -c 'import json,sys; d=json.load(sys.stdin); print(d["iid"], d["web_url"])' 2>/dev/null)
  echo "$(stamp) CREATED $iid" >> "$LOG"
  echo "$(stamp) CREATED $iid" > "$DONE"
  echo "MR created: $iid"
elif printf '%s' "$out" | grep -q '403'; then
  echo "$(stamp) still blocked (403, new-account gate)" >> "$LOG"
elif printf '%s' "$out" | grep -qE '401|unauthorized|token'; then
  echo "$(stamp) AUTH PROBLEM: $(printf '%s' "$out" | head -c 200)" >> "$LOG"
  echo "AUTH PROBLEM: re-run glab auth login" >&2
else
  echo "$(stamp) unexpected: $(printf '%s' "$out" | head -c 300)" >> "$LOG"
fi

# keep the log short
tail -n 50 "$LOG" > "$LOG.tmp" 2>/dev/null && mv "$LOG.tmp" "$LOG"
exit 0

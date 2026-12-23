#!/usr/bin/env bash
set -euo pipefail
base64 --decode .smk37-update-v56/part-01.py.gz.b64 > "$RUNNER_TEMP/smk37-v56.py.gz"
gzip --test "$RUNNER_TEMP/smk37-v56.py.gz"
gzip --decompress --stdout "$RUNNER_TEMP/smk37-v56.py.gz" > "$RUNNER_TEMP/smk37-v56.py"
python3 "$RUNNER_TEMP/smk37-v56.py" "$PROJECT_DIR"
sed -i -e 's/versionCode = 36/versionCode = 37/' -e 's/versionName = "4.0.0"/versionName = "4.0.1"/' "$PROJECT_DIR/app/build.gradle.kts"

#!/usr/bin/env bash
set -euo pipefail
base64 --decode .smk37-update-v56/part-01.py.gz.b64 > "$RUNNER_TEMP/smk37-v56.py.gz"
gzip --test "$RUNNER_TEMP/smk37-v56.py.gz"
gzip --decompress --stdout "$RUNNER_TEMP/smk37-v56.py.gz" > "$RUNNER_TEMP/smk37-v56.py"
python3 "$RUNNER_TEMP/smk37-v56.py" "$PROJECT_DIR"

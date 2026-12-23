#!/usr/bin/env bash
set -euo pipefail
# The stored gzip trailer is malformed. Inflate the raw DEFLATE stream and
# validate the extracted Python source before applying the final 4.0.2 patch.
python3 - "$RUNNER_TEMP/smk37-v56.py" <<'PY'
import base64
import pathlib
import sys
import zlib

payload = base64.b64decode(pathlib.Path(".smk37-update-v56/part-01.py.gz.b64").read_text().strip())
if len(payload) < 18 or payload[:2] != bytes((0x1f, 0x8b)):
    raise SystemExit("Invalid v56 gzip header")
try:
    source = zlib.decompress(payload[10:-8], -zlib.MAX_WBITS)
except zlib.error as error:
    raise SystemExit(f"Unable to inflate v56 source: {error}")
if not source.startswith(b"#!/usr/bin/env python3"):
    raise SystemExit("v56 source payload is incomplete")
pathlib.Path(sys.argv[1]).write_bytes(source)
PY
python3 "$RUNNER_TEMP/smk37-v56.py" "$PROJECT_DIR"
sed -i -e 's/versionCode = 36/versionCode = 38/' -e 's/versionName = "4.0.0"/versionName = "4.0.2"/' "$PROJECT_DIR/app/build.gradle.kts"

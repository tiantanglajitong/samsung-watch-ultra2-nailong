#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mode=${1:-animated}
src=app/src/main/res/raw/watchface.xml
apk=app/build/outputs/apk/debug/app-debug.apk
results="validation/$mode"
mkdir -p "$results"
java -jar tools/official/wff-validator.jar 2 "$src" 2>&1 | tee "$results/wff.txt"
grep -q 'PASSED' "$results/wff.txt"
if grep -q 'FAILED' "$results/wff.txt"; then exit 1; fi
java -jar tools/official/memory-footprint.jar --watch-face "$apk" --schema-version 2 \
  --ambient-limit-mb 10 --active-limit-mb 100 --apply-v1-offload-limitations \
  --estimate-optimization 2>&1 | tee "$results/memory.txt"
grep -q 'PASS' "$results/memory.txt"
if grep -q 'FAIL' "$results/memory.txt"; then exit 1; fi
"${ANDROID_HOME:?Set ANDROID_HOME}/build-tools/35.0.0/apksigner" verify --verbose --print-certs "$apk" | tee "$results/signature.txt"
python3 - "$apk" "$src" "$results" "$mode" <<'PY'
import hashlib, json, sys, zipfile
from pathlib import Path
import xml.etree.ElementTree as ET
apk, src, out = map(Path, sys.argv[1:4])
with zipfile.ZipFile(apk) as z:
    xml = z.read('res/raw/watchface.xml')
    if xml != src.read_bytes() or any(s.endswith('.dex') for s in z.namelist()):
        raise SystemExit('Packaged WFF source mismatch or executable code found')
    root = ET.fromstring(xml)
    panes = json.loads(Path('artwork/panes.json').read_text())
    transforms = root.findall(".//Group[@name='stained_glass']/PartImage/Transform/Animation")
    if len(transforms) != (0 if sys.argv[4]=='static' else len(panes)):
        raise SystemExit('Unexpected number of animated panes')
    assets = {Path(n).stem for n in z.namelist() if n.startswith('res/')}
    required = {p.attrib['resource'] for p in root.iter('Image')} | {p.attrib['family'] for p in root.iter('Font') if p.attrib['family'].startswith(('pirata_', 'barlow_'))}
    if required-assets:
        raise SystemExit('Missing resources: '+str(required-assets))
    info = dict(sha256=hashlib.sha256(apk.read_bytes()).hexdigest(),bytes=apk.stat().st_size,
                packaged_xml_matches=True, dex_files=0, panes=len(panes), animations=len(transforms),
                checked_resources=len(required), clocks=[v.attrib for v in root.iter('TimeText')])
    (out/'apk.json').write_text(json.dumps(info,indent=2)+'\n')
    print(info)
PY

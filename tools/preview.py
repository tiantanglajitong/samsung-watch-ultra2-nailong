#!/usr/bin/env python3
"""Feed actual project geometry to the Java2D design renderer. Never queries health data."""
from pathlib import Path
import json, subprocess, sys
ROOT = Path(__file__).resolve().parents[1]
layout = json.loads((ROOT/'artwork/layout.json').read_text())
panes = json.loads((ROOT/'artwork/panes.json').read_text())
rows = []
for key, item in layout.items():
    attrs = ['x','y','w','h','asset','font','size','color','text']
    rows.append(['item', key, *(item.get(k,'') for k in attrs)])
for item in panes:
    rows.append(['pane', *(item[k] for k in ['asset','x','y','width','height','alpha_min','alpha_max','period_seconds','phase_seconds','blackout'])])
payload=''.join('\t'.join(map(str,r))+'\n' for r in rows)
subprocess.run(['java','-Djava.awt.headless=true','-Xmx1g','tools/Preview.java',*sys.argv[1:]],
               input=payload,text=True,cwd=ROOT,check=True)

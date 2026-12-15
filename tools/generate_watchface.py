#!/usr/bin/env python3
"""Generate the resource-only WFF 2 scene from editable pane geometry and data definitions."""
import argparse
import json
import math
import shutil
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT/'app/src/main/res'
ART = ROOT/'artwork'
RAW = RES/'raw/watchface.xml'


def pane_expression(p):
    # Integer arithmetic before reduction avoids float precision loss with epoch timestamps.
    # Integer cycles/day make the day boundary identical to any ordinary second.
    cycles = round(86400 / p['period_seconds'])
    if abs(86400 / cycles - p['period_seconds']) > 1e-6:
        raise ValueError(f"{p['id']}: period must divide one day")
    phase = 2 * math.pi * p['phase_seconds'] / p['period_seconds']
    angle = f"(([SECONDS_IN_DAY] * {cycles}) % 86400) * 0.00007272205216643 + {phase:.9f}"
    if p['blackout']:
        if p['color'] != '#000000' or p['alpha_max'] != 255:
            raise ValueError(f"{p['id']}: full fade needs an opaque black mask")
        return f"255.0 * clamp(0.5 - 0.72 * cos({angle}), 0.0, 1.0)"
    span = (p['alpha_max'] - p['alpha_min']) * .5
    return f"{p['alpha_min']} + {span:.1f} * (1.0 - cos({angle}))"


def generate(panes, data, static=False):
    wf = ET.Element('WatchFace', width='480', height='480', clipShape='CIRCLE')
    ET.SubElement(wf, 'Metadata', key='CLOCK_TYPE', value='DIGITAL')
    ET.SubElement(wf, 'Metadata', key='PREVIEW_TIME', value='09:44:00')
    scene = ET.SubElement(wf, 'Scene', backgroundColor='#000000')
    glass = ET.SubElement(scene, 'Group', name='stained_glass', x='0', y='0', width='480', height='480')
    ET.SubElement(glass, 'Variant', mode='AMBIENT', target='alpha', value='0')
    bg = ET.SubElement(glass, 'PartImage', x='0', y='0', width='480', height='480')
    ET.SubElement(bg,'Image', resource='background_clean')
    for p in panes:
        attrs = {k:str(p[k]) for k in ('x','y','width','height')}
        # Freeze the comparison build at the mean light level of each pane.
        start = str(round((p['alpha_min'] + p['alpha_max']) / 2))
        part = ET.SubElement(glass, 'PartImage', name=p['id'], alpha=start, **attrs)
        if not static:
            tr = ET.SubElement(part,'Transform',target='alpha',value=pane_expression(p))
            ET.SubElement(tr,'Animation',duration='1',interpolation='LINEAR',fps='10')
        ET.SubElement(part, 'Image', resource=p['asset'])
    scene.extend(ET.fromstring('<layers>'+data+'</layers>'))
    ET.indent(wf, space='  ')
    for param in wf.iter('Parameter'):
        param.tail = None
    return ET.tostring(wf, encoding='utf-8',xml_declaration=True) + b'\n'


if __name__=='__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--static', action='store_true', help='Disable pane animations for device power comparison.')
    args = parser.parse_args()
    import data_layer
    panes = json.loads((ART/'panes.json').read_text())
    if not panes or len({p['id'] for p in panes}) != len(panes):
        raise ValueError('Missing or duplicate pane id')
    for p in panes:
        if not (RES/'drawable-nodpi'/(p['asset']+'.png')).is_file():
            raise FileNotFoundError(p['asset'])
    shutil.copyfile(ART/'background_clean.png', RES/'drawable-nodpi/background_clean.png')
    RAW.write_bytes(generate(panes, data_layer.render(), args.static))
    print(f"WFF 2 · {len(panes)} panes · {'static' if args.static else 'interactive'}")

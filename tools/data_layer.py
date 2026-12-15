"""Data, labels and clocks for the 480-unit WFF 2 dial.

Coordinates are shared with the preview renderer. Sample values in layout.json
are only used by that renderer. WFF gets data directly from Wear OS.
"""
from pathlib import Path
from xml.etree import ElementTree as ET
import json

ROOT = Path(__file__).resolve().parents[1]
LAYOUT = json.loads((ROOT / "artwork/layout.json").read_text(encoding="utf-8"))

# Numeric codes from WFF SourceType / WEATHER.CONDITION (WFF 2). A missing
# observation, code 0 or a future unrecognised code takes the neutral branch.
WEATHER = {
    1: ("Clear", "sunny", "clear_night"),
    2: ("Cloudy", "cloudy", None),
    3: ("Fog", "fog", None),
    4: ("Heavy rain", "heavy_rain", None),
    5: ("Heavy snow", "heavy_snow", None),
    6: ("Rain", "rain", None),
    7: ("Snow", "snow", None),
    8: ("Sunny", "sunny", None),
    9: ("T-storm", "storm", None),
    10: ("Sleet", "sleet", None),
    11: ("Light snow", "light_snow", None),
    12: ("Light rain", "light_rain", None),
    13: ("Mist", "mist", None),
    14: ("Partly cloudy", "partly", "partly_night"),
    15: ("Windy", "windy", None),
}


def add(parent, tag, **attrs):
    return ET.SubElement(parent, tag, {k: str(v) for k, v in attrs.items()})


def bounds(box, local=False):
    return dict(x=0 if local else box["x"], y=0 if local else box["y"],
                width=box["w"], height=box["h"])


def font(element, box, size=None):
    return add(element, "Font", family=box["font"], size=size or box["size"], color=box["color"])


def label(parent, key, literal=None, *, expression=None, size=None, local=False):
    box = LAYOUT[key]
    part = add(parent, "PartText", **bounds(box, local))
    text = add(part, "Text", align="CENTER", maxLines=1, ellipsis="TRUE")
    face = font(text, box, size)
    if expression is None:
        if literal is None:
            raise ValueError("A printed label or a live data expression is required")
        face.text = literal
    else:
        template = add(face, "Template")
        template.text = "%s"
        add(template, "Parameter", expression=expression)


def icon(parent, key, resource=None):
    box = LAYOUT[key]
    part = add(parent, "PartImage", **bounds(box))
    add(part, "Image", resource=resource or box["asset"])


def group(scene, name, ambient=False):
    group = add(scene, "Group", name=name, x=0, y=0, width=480, height=480,
                alpha=0 if ambient else 255)
    add(group, "Variant", mode="AMBIENT", target="alpha", value=255 if ambient else 0)
    return group


def clock(parent, key):
    # WFF TimeText uses lowercase hh for both clocks. hourFormat=24 overrides
    # the user's 12-hour setting. The full time is centered as one text run.
    box = LAYOUT[key]
    digital = add(parent, "DigitalClock", **bounds(box))
    time = add(digital, "TimeText", **bounds(box, True), format="hh:mm",
               hourFormat="24", align="CENTER")
    font(time, box)


def condition(parent, expressions):
    node = add(parent, "Condition")
    source = add(node, "Expressions")
    for key, value in expressions.items():
        add(source, "Expression", name=key).text = value
    return node


def compare(node, key):
    return add(node, "Compare", expression=key)


def unknown_weather(parent):
    icon(parent, "weather_icon", "icon_unknown")
    label(parent, "weather", "--")


def weather(parent):
    available = condition(parent, {"available": "[WEATHER.IS_AVAILABLE] == 1"})
    yes = compare(available, "available")
    types = condition(yes, {f"code_{n}": f"[WEATHER.CONDITION] == {n}" for n in WEATHER})
    for number, (description, daylight, night) in WEATHER.items():
        branch = compare(types, f"code_{number}")
        if night:
            light = condition(branch, {"day": "[WEATHER.IS_DAY] == 1"})
            icon(compare(light, "day"), "weather_icon", "icon_" + daylight)
            icon(add(light, "Default"), "weather_icon", "icon_" + night)
        else:
            icon(branch, "weather_icon", "icon_" + daylight)
        size = 14 if len(description) > 10 else 16 if len(description) > 8 else None
        label(branch, "weather", description, size=size)
    unknown_weather(add(types, "Default"))
    # IS_AVAILABLE and IS_ERROR can coincide when only a cached reading exists.
    error = condition(yes, {"stale": "[WEATHER.IS_ERROR] == 1"})
    mark = add(compare(error, "stale"), "PartText", x=433, y=131, width=10, height=22)
    font(add(mark, "Text", align="CENTER"), LAYOUT["weather"], 16).text = "!"
    unknown_weather(add(available, "Default"))


def data_slot(scene, key, slot_id, provider=None):
    """Only the feels-like source is editable. No title or unit is appended."""
    box = LAYOUT[key]
    slot = add(scene, "ComplicationSlot", **bounds(box), slotId=slot_id,
               name=key, displayName=f"@string/{key}_source",
               isCustomizable="FALSE" if provider else "TRUE", supportedTypes="SHORT_TEXT EMPTY")
    add(slot, "BoundingBox", **bounds(box, True))
    add(slot, "Variant", mode="AMBIENT", target="alpha", value=0)
    if provider:
        add(slot, "DefaultProviderPolicy", defaultSystemProvider=provider,
            defaultSystemProviderType="SHORT_TEXT")
    # The system step-count provider's text "0" is a valid reading. EMPTY and
    # a missing text payload are unknown, not zero. Exclude the provider TITLE.
    value = add(slot, "Complication", type="SHORT_TEXT")
    present = condition(value, {"has_text": "textLength([COMPLICATION.TEXT]) > 0"})
    yes = compare(present, "has_text")
    # WFF 2 doesn't have Text.isAutoSize. These size bands keep temperature
    # strings including the provider's own degree sign and unit on one line.
    limits = [(6, 20), (5, 24), (4, 30)] if key == "feels" else [(6, 24)]
    length = condition(yes, {f"over_{n}": f"textLength([COMPLICATION.TEXT]) > {n}"
                             for n, _ in limits})
    for n, size in limits:
        label(compare(length, f"over_{n}"), key, expression="[COMPLICATION.TEXT]",
              size=size, local=True)
    label(add(length, "Default"), key, expression="[COMPLICATION.TEXT]", local=True)
    label(add(present, "Default"), key, "--", local=True)
    label(add(slot, "Complication", type="EMPTY"), key, "--", local=True)


def render():
    """Return sibling elements to append after the active stained-glass art."""
    container = ET.Element("Scene")
    active = group(container, "illuminated_data")
    clock(active, "time")
    weather(active)
    for key in ("feels_label", "steps_label", "bpm"):
        label(active, key, LAYOUT[key]["text"])
    for key in ("heart_icon", "steps_icon"):
        icon(active, key)
    hr = condition(active, {"measured": "round([HEART_RATE]) > 0"})
    label(compare(hr, "measured"), "heart", expression="round([HEART_RATE])")
    label(add(hr, "Default"), "heart", "--")
    # ComplicationSlot belongs directly to Scene and needs its own AOD variant.
    data_slot(container, "feels", 1)
    data_slot(container, "steps", 2, "STEP_COUNT")
    clock(group(container, "ambient_time", ambient=True), "aod")
    return "\n".join(ET.tostring(e, encoding="unicode") for e in container)

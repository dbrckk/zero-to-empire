#!/usr/bin/env python3
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

_BOUNDS_RE = re.compile(r"^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$")


def _bounds(node):
    match = _BOUNDS_RE.match(node.attrib.get("bounds", ""))
    if not match:
        return None
    x1, y1, x2, y2 = map(int, match.groups())
    if x2 <= x1 or y2 <= y1:
        return None
    return x1, y1, x2, y2


def _text(node) -> str:
    return (node.attrib.get("text", "") + " " + node.attrib.get("content-desc", "")).strip()


def _center(rect):
    x1, y1, x2, y2 = rect
    return (x1 + x2) // 2, (y1 + y2) // 2


def _area(rect) -> int:
    x1, y1, x2, y2 = rect
    return (x2 - x1) * (y2 - y1)


def _overlaps(a, b) -> bool:
    return min(a[2], b[2]) > max(a[0], b[0]) and min(a[3], b[3]) > max(a[1], b[1])


def _contains(rect, point) -> bool:
    x1, y1, x2, y2 = rect
    x, y = point
    return x1 <= x <= x2 and y1 <= y <= y2


def _safe_point(clickable, overlays):
    x1, y1, x2, y2 = clickable
    width, height = x2 - x1, y2 - y1
    fractions = (0.5, 0.05, 0.95, 0.15, 0.85)
    points = [
        (int(x1 + width * fx), int(y1 + height * fy))
        for fy in fractions
        for fx in fractions
    ]
    cx, cy = _center(clickable)
    points.sort(key=lambda point: (point[0] - cx) ** 2 + (point[1] - cy) ** 2)
    for point in points:
        if not any(_contains(overlay, point) for overlay in overlays):
            return point
    raise ValueError("matching clickable is fully covered by the label")


def find_click_target(path: pathlib.Path | str, needle: str) -> tuple[int, int]:
    root = ET.parse(path).getroot()
    needle_l = needle.lower()
    nodes = list(root.iter("node"))
    matches = [
        (node, _bounds(node))
        for node in nodes
        if needle_l in _text(node).lower() and _bounds(node)
    ]
    if not matches:
        raise ValueError(f"node not found: {needle}")

    direct = [(node, rect) for node, rect in matches if node.attrib.get("clickable") == "true"]
    if direct:
        _, rect = min(direct, key=lambda item: _area(item[1]))
        return _center(rect)

    overlays = [rect for _, rect in matches]
    nearby = []
    for node in nodes:
        rect = _bounds(node)
        if node.attrib.get("clickable") != "true" or rect is None:
            continue
        if any(_overlaps(rect, overlay) for overlay in overlays):
            nearby.append((node, rect))
    if not nearby:
        raise ValueError(f"no clickable target overlaps: {needle}")

    _, clickable = min(nearby, key=lambda item: _area(item[1]))
    return _safe_point(clickable, overlays)


def find_owned_label_target(
    path: pathlib.Path | str, label: str, *, fully_visible_prefix: bool = False
) -> tuple[int, int]:
    # Compose emits text and content-description nodes as children of the
    # actual button. They describe its surface; they do not occlude it.
    root = ET.parse(path).getroot()
    parents = {child: parent for parent in root.iter() for child in parent}
    wanted = label.strip().casefold()
    owners = set()
    for node in root.iter("node"):
        names = {node.get(key, "").strip().casefold() for key in ("text", "content-desc")}
        bounds = _bounds(node)
        name_matches = (
            any(name.startswith(wanted) for name in names) if fully_visible_prefix else wanted in names
        )
        if not name_matches or not bounds or node.get("enabled") != "true":
            continue
        owner = node
        while owner is not None and owner.tag == "node":
            if owner.get("package") != node.get("package") or owner.get("enabled") != "true":
                break
            if owner.get("clickable") == "true":
                area = _bounds(owner)
                if area and _contains(area, (bounds[0], bounds[1])) and _contains(area, (bounds[2], bounds[3])):
                    ancestor = parents.get(owner)
                    visible = True
                    while fully_visible_prefix and ancestor is not None and ancestor.tag == "node":
                        clip = _bounds(ancestor)
                        if clip and not (_contains(clip, area[:2]) and _contains(clip, area[2:])):
                            visible = False
                            break
                        ancestor = parents.get(ancestor)
                    if visible:
                        owners.add(owner)
                break
            owner = parents.get(owner)
    if len(owners) != 1:
        raise ValueError(f"expected one enabled button owning {label!r}, found {len(owners)}")
    return _center(_bounds(owners.pop()))


def find_scroll_start(path: pathlib.Path | str, start_y: int, end_y: int) -> int:
    """Choose a lane whose initial down event is clear of clickable controls."""
    nodes = list(ET.parse(path).getroot().iter("node"))
    scroll = [
        rect for node in nodes
        if node.get("scrollable") == "true" and (rect := _bounds(node))
        and rect[1] < min(start_y, end_y) < max(start_y, end_y) < rect[3]
    ]
    clickables = [
        rect for node in nodes
        if node.get("clickable") == "true" and node.get("enabled") == "true"
        and (rect := _bounds(node))
    ]
    for left, _, right, _ in sorted(scroll, key=_area, reverse=True):
        for x in (left + 24, right - 24, (left + right) // 2, left + 12, right - 12):
            if not left < x < right:
                continue
            if all(not _contains((a - 8, b - 8, c + 8, d + 8), (x, start_y))
                   for a, b, c, d in clickables):
                return x
    raise ValueError(f"no non-clickable scroll start at y={start_y}")


def main(argv: list[str]) -> int:
    if len(argv) == 5 and argv[2] == "--scroll-lane":
        try:
            print(find_scroll_start(argv[1], int(argv[3]), int(argv[4])))
        except (OSError, ET.ParseError, ValueError) as exc:
            print(f"SCROLL_TARGET_ERROR={exc}", file=sys.stderr)
            return 2
        return 0

    mode = argv[3] if len(argv) == 4 else ""
    if len(argv) not in (3, 4) or (len(argv) == 4 and mode not in ("--owned-label", "--visible-button-prefix")):
        print(f"usage: {argv[0]} <ui.xml> <label> [--owned-label|--visible-button-prefix]", file=sys.stderr)
        return 2
    try:
        if mode:
            x, y = find_owned_label_target(argv[1], argv[2], fully_visible_prefix=mode == "--visible-button-prefix")
        else:
            x, y = find_click_target(argv[1], argv[2])
    except (OSError, ET.ParseError, ValueError) as exc:
        print(f"CLICK_TARGET_ERROR={exc}", file=sys.stderr)
        return 1
    print(x, y)
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))

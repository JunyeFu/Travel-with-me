"""Inspect or tap the current emulator UI by an exact accessible label."""
import argparse
import subprocess
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser()
parser.add_argument("serial")
parser.add_argument("action", choices=["dump", "tap"])
parser.add_argument("label", nargs="?")
parser.add_argument("--max-text-chars", type=int)
args = parser.parse_args()

def adb(*command):
    return subprocess.check_output(["adb", "-s", args.serial, *command])

def settle():
    dump = adb("shell", "uiautomator", "dump", "/sdcard/Download/travel-warm-current-ui.xml")
    if b"dumped to:" not in dump:
        raise RuntimeError(f"No fresh UI tree: {dump.decode(errors='replace')}")

settle()
tree = ET.fromstring(adb("exec-out", "cat", "/sdcard/Download/travel-warm-current-ui.xml"))
parents = {child: parent for parent in tree.iter() for child in parent}
if args.action == "dump":
    for node in tree.iter("node"):
        a = node.attrib
        if a.get("text") or a.get("content-desc"):
            value = a.get("text")
            if value and args.max_text_chars is not None and len(value) > args.max_text_chars:
                value = value[:args.max_text_chars] + "…"
            print(value, a.get("content-desc"), a.get("bounds"))
else:
    candidates = {}
    for node in tree.iter("node"):
        if args.label not in (node.get("text"), node.get("content-desc")):
            continue
        target = node
        while target is not None and target.get("clickable") != "true":
            target = parents.get(target)
        if target is not None and target.get("enabled") == "true":
            candidates[target] = node
    if len(candidates) != 1:
        raise RuntimeError(f"Expected one enabled control for {args.label!r}, found {len(candidates)}")
    # A scrolling parent's unclipped centre can fall outside its viewport; tap its visible label.
    label = next(iter(candidates.values()))
    box = label.get("bounds").replace("][", ",").strip("[]")
    left, top, right, bottom = map(int, box.split(","))
    if right <= left or bottom <= top:
        raise RuntimeError("The matching control has no visible label bounds")
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
    settle()
    print("Tapped", args.label)

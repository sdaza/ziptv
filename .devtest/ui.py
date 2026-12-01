"""Tiny adb/uiautomator driver: ui.py wait|tap|longpress|shot|type|key|dump|swipe ..."""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ADB = os.path.expanduser("~/Library/Android/sdk/platform-tools/adb")


def adb(*args, binary=False):
    out = subprocess.run([ADB, *args], capture_output=True, check=False)
    return out.stdout if binary else out.stdout.decode(errors="replace")


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    raw = adb("exec-out", "cat", "/sdcard/ui.xml")
    try:
        root = ET.fromstring(raw[raw.index("<"):])
    except (ValueError, ET.ParseError):
        return []
    found = []
    for n in root.iter("node"):
        label = (n.get("text") or "") + " | " + (n.get("content-desc") or "")
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds", "[0,0][0,0]")))
        found.append((label, (x1 + x2) // 2, (y1 + y2) // 2, n.get("clickable") == "true"))
    return found


def find(text, timeout=15.0):
    deadline = time.time() + timeout
    while time.time() < deadline:
        matches = [n for n in nodes() if text.lower() in n[0].lower()]
        if matches:
            clickable = [m for m in matches if m[3]]
            return (clickable or matches)[0]
        time.sleep(0.7)
    sys.exit(f"not found: {text!r}")


cmd, *rest = sys.argv[1:]
if cmd == "wait":
    print(find(rest[0], float(rest[1]) if len(rest) > 1 else 15.0)[0])
elif cmd == "tap":
    _, x, y, _ = find(rest[0])
    adb("shell", "input", "tap", str(x), str(y))
elif cmd == "longpress":
    _, x, y, _ = find(rest[0])
    adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), "900")
elif cmd in ("dragby", "dragxy"):
    # dragby <text> <dx> <dy> [shot.png] / dragxy <x> <y> <dx> <dy> [shot.png]: hold, drag by (dx, dy), optionally
    # screenshot before letting go
    if cmd == "dragxy":
        x1, y1, *rest = int(rest[0]), int(rest[1]), *rest[2:]
        rest = [None, *rest]
    else:
        _, x1, y1, _ = find(rest[0])
    x2, y2 = x1 + int(rest[1]), y1 + int(rest[2])
    steps = 8
    script = [f"input motionevent DOWN {x1} {y1}", "sleep 0.9"]
    script += [f"input motionevent MOVE {x1 + (x2 - x1) * i // steps} {y1 + (y2 - y1) * i // steps}" for i in range(1, steps + 1)]
    adb("shell", "; ".join(script))
    if len(rest) > 3:
        time.sleep(0.5)
        open(rest[3], "wb").write(adb("exec-out", "screencap", "-p", binary=True))
    adb("shell", "input", "motionevent", "UP", str(x2), str(y2))
elif cmd == "tapxy":
    adb("shell", "input", "tap", rest[0], rest[1])
elif cmd == "swipe":
    adb("shell", "input", "swipe", *rest)
elif cmd == "type":
    adb("shell", "input", "text", rest[0].replace(" ", "%s").replace("&", "\\&"))
elif cmd == "key":
    adb("shell", "input", "keyevent", rest[0])
elif cmd == "shot":
    open(rest[0], "wb").write(adb("exec-out", "screencap", "-p", binary=True))
elif cmd == "dump":
    for label, x, y, clickable in nodes():
        if label.strip(" |"):
            print(f"{'*' if clickable else ' '} ({x},{y}) {label}")
elif cmd == "focused":
    # keys...: sends each key (keycode), then prints what has the focus, with the text inside it
    for code in rest:
        adb("shell", "input", "keyevent", code)
        time.sleep(0.4)
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    raw = adb("exec-out", "cat", "/sdcard/ui.xml")
    root = ET.fromstring(raw[raw.index("<"):])
    for n in root.iter("node"):
        if n.get("focused") == "true":
            texts = [t for c in n.iter("node") for t in (c.get("text"), c.get("content-desc")) if t]
            print("focus:", " / ".join(texts) or "(no text)", n.get("bounds"))

"""Read-only check that the app is making sound: its AudioTracks in audio_flinger and the frames each played in a second."""
import os
import re
import subprocess
import time

ADB = [os.path.expanduser("~/Library/Android/sdk/platform-tools/adb"), "-s", os.environ.get("ANDROID_SERIAL", "emulator-5554")]
TRACK = re.compile(
    r"^\s+(\d+)\s+(yes|no)\s+(\d+)\s+\d+\s+\d+\s+(\w)\s+0x[0-9a-f]+\s+([0-9A-F]{8})\s+([0-9A-F]{8})\s+(\d+)\s+.*?\s([0-9A-F]{8})\s+\d+\s+\d+\s+\w\s+(\d+)"
)


def sh(*args):
    return subprocess.run(ADB + ["shell", *args], capture_output=True, text=True).stdout


def tracks(pid):
    out = {}
    for line in sh("dumpsys", "media.audio_flinger").splitlines():
        if "AT::" in line:
            continue
        m = TRACK.match(line)
        if m and m.group(3) == pid:
            tid, active, _, state, fmt, mask, rate, server, underruns = m.groups()
            out[tid] = dict(active=active, state=state, format=fmt, mask=mask, rate=int(rate), server=int(server, 16),
                            underruns=int(underruns))
    return out


pid = sh("pidof", "com.sdaza.iptv").strip()
first = tracks(pid)
time.sleep(1.0)
second = tracks(pid)
if not second:
    print("audio: no AudioTrack for the app")
for tid, t in second.items():
    played = t["server"] - first.get(tid, t)["server"]
    channels = bin(int(t["mask"], 16)).count("1")
    print(f"audio: track {tid} active={t['active']} state={t['state']} format=0x{t['format']} channels={channels} "
          f"rate={t['rate']} frames/s={played} underruns={t['underruns']}")

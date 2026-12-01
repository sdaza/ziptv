"""Builds the media the mock Xtream panel serves: live TS loops, a seekable MP4 and poster/logo PNGs."""
import colorsys
import struct
import subprocess
import zlib
from pathlib import Path

OUT = Path(__file__).parent / "xtream"
OUT.mkdir(exist_ok=True)
FFMPEG = "/opt/homebrew/bin/ffmpeg"


def cues(text: str, seconds: int) -> str:
    out = []
    for n, start in enumerate(range(0, seconds, 5), 1):
        out.append(f"{n}\n00:{start // 60:02d}:{start % 60:02d},500 --> 00:{start // 60:02d}:{start % 60 + 4:02d},000\n"
                   f"{text} {n}\n")
    return "\n".join(out)


def encode(source: str, seconds: int, target: Path, container: list[str],
           languages: tuple = (), subtitles: tuple = ()) -> None:
    """One audio track per language (a different tone each), or one untagged; subtitles are (language, text) pairs."""
    if target.exists():
        return
    inputs = ["-f", "lavfi", "-i", f"{source}=size=640x360:rate=25"]
    maps = ["-map", "0:v"]
    meta = []
    for n, lang in enumerate(languages or (None,)):
        inputs += ["-f", "lavfi", "-i", f"sine=frequency={330 + 220 * n}:sample_rate=48000"]
        maps += ["-map", f"{n + 1}:a"]
        if lang:
            meta += [f"-metadata:s:a:{n}", f"language={lang}"]
    for n, (lang, text) in enumerate(subtitles):
        srt = OUT / f"{target.stem}.{lang}.srt"
        srt.write_text(cues(text, seconds))
        inputs += ["-i", str(srt)]
        maps += ["-map", f"{len(languages or (None,)) + 1 + n}:s"]
        meta += [f"-metadata:s:s:{n}", f"language={lang}", f"-disposition:s:{n}", "0"]
    subprocess.run(
        [FFMPEG, "-hide_banner", "-loglevel", "error", "-y", *inputs, *maps,
         "-t", str(seconds), "-c:v", "libx264", "-preset", "veryfast", "-b:v", "600k", "-g", "50",
         "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "64k", *(["-c:s", "mov_text"] if subtitles else []),
         *meta, *container, str(target)],
        check=True,
    )


for i, source in enumerate(["testsrc2", "smptehdbars", "mandelbrot", "testsrc"]):
    encode(source, 90, OUT / f"live{i}.ts", ["-f", "mpegts"], languages=("eng", "spa") if i == 1 else ())
encode("testsrc", 360, OUT / "movie.mp4", ["-movflags", "+faststart"], languages=("eng", "spa"),
       subtitles=(("eng", "English subtitle"), ("spa", "Subtítulo en español")))


def png(path: Path, width: int, height: int, top: tuple, bottom: tuple) -> None:
    rows = bytearray()
    for y in range(height):
        t = y / (height - 1)
        pixel = bytes(int(a + (b - a) * t) for a, b in zip(top, bottom))
        rows += b"\x00" + pixel * width

    def chunk(kind: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(rows), 9))
                     + chunk(b"IEND", b""))


def rgb(h: float, s: float, v: float) -> tuple:
    return tuple(int(c * 255) for c in colorsys.hsv_to_rgb(h % 1.0, s, v))


for i in range(16):
    hue = i / 16
    png(OUT / f"poster{i}.png", 200, 300, rgb(hue, 0.55, 0.85), rgb(hue + 0.08, 0.8, 0.25))
for i in range(12):
    hue = i / 12
    png(OUT / f"logo{i}.png", 160, 100, rgb(hue, 0.7, 0.95), rgb(hue, 0.7, 0.6))
print("media ready:", sorted(p.name for p in OUT.iterdir()))

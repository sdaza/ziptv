"""Mock Xtream Codes panel for the emulator at http://10.0.2.2:8799 (username demo, password demo).

Serves ~15,500 live channels in 62 categories, movies and shows with details, an XMLTV guide, endless-ish
live MPEG-TS streams (the connection closes after each 90 s loop, like flaky real servers) and a seekable MP4.
`XTREAM_PORT=8800 python3 xtream_server.py` serves it on another port.
"""
import json
import os
import random
import re
import socket
import struct
import sys
import time
import zlib
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse
from zoneinfo import ZoneInfo

HERE = Path(__file__).parent
MEDIA = HERE / "xtream"
PORT = int(os.environ.get("XTREAM_PORT", "8799"))
HOST = f"http://10.0.2.2:{PORT}"
USER, PASS = "demo", "demo"
LOG = open(HERE / "xtream_requests.log", "a", buffering=1)
random.seed(11)

# ---- live -------------------------------------------------------------------------------------------------
regions = ["UK", "US", "ES", "FR", "DE", "IT", "PT", "NL"]
kinds = ["News", "Sports", "Movies", "Kids", "Documentary", "Music", "Entertainment"]
live_categories = [(f"{r} | {k}", r, k) for r in regions for k in kinds] + [
    ("PPV Events", "PPV", "Event"), ("24/7 Channels", "24/7", "Loop"), ("Radio", "Radio", "FM"), ("Adult", "XXX", "Night"),
    ("18+ Nutflix", "NF", "Late"), ("Adult Swim", "AS", "Cartoon"),
]
live_cat_json, live_streams = [], []
stream_id, num = 1000, 1
for c, (cat_name, region, kind) in enumerate(live_categories, start=1):
    live_cat_json.append({"category_id": str(c), "category_name": cat_name, "parent_id": 0})
    for n in range(250):
        suffix = random.choice(["HD", "FHD", "4K", "SD", ""])
        name = f"{region}: {kind} {n + 1} {suffix}".strip()
        if c == 1 and n == 4:
            # One name too long for the channel list, to test that it scrolls while focused.
            name = f"{region}: {kind} 5 Live Coverage and Extended Regional Programming HD"
        if stream_id % 3 == 0:
            logo = ""
        elif stream_id % 10 == 6:
            logo = f"{HOST}/logo/gone/{stream_id}.png"
        else:
            logo = f"{HOST}/logo/{stream_id % 12}.png"
        live_streams.append({
            "num": num if num % 7 else str(num),
            "name": name,
            "stream_type": "live",
            "stream_id": stream_id,
            "stream_icon": logo,
            "epg_channel_id": f"ch{stream_id}.demo" if num <= 300 else None,
            "added": "1700000000",
            "category_id": str(c) if c % 5 else c,
            "custom_sid": "",
            "tv_archive": 1 if num <= 300 and stream_id % 2 == 0 else 0,
            "tv_archive_duration": "3" if num <= 300 and stream_id % 2 == 0 else 0,
            "direct_source": "",
        })
        stream_id += 1
        num += 1
# A last category of channels that differ only in their sound, from make_audio_streams.sh (xtream/audio/).
AUDIO_TEST = [("AAC stereo", "aac.ts"), ("MP2 stereo", "mp2.ts"), ("AC-3 5.1 ATSC", "ac3_51.ts"),
              ("AC-3 5.1 DVB", "ac3_51_dvb.ts"), ("AC-3 stereo", "ac3_20.ts"), ("E-AC-3 5.1", "eac3_51.ts"),
              ("DTS 5.1 HDMV", "dts_51.ts"), ("DTS 5.1 MKV", "dts_51.mkv"), ("MP2 + AC-3", "mp2_plus_ac3.ts"),
              ("unsupported", "unsupported.mkv")]
AUDIO_ID = 95001
audio_cat = str(len(live_categories) + 1)
live_cat_json.append({"category_id": audio_cat, "category_name": "ZZ Audio test", "parent_id": 0})
for i, (label, _) in enumerate(AUDIO_TEST):
    live_streams.append({"num": AUDIO_ID + i, "name": f"Audio {label}", "stream_type": "live", "stream_id": AUDIO_ID + i,
                         "stream_icon": "", "epg_channel_id": None, "added": "1700000000", "category_id": audio_cat,
                         "custom_sid": "", "tv_archive": 0, "direct_source": ""})
# Channels that fail, to see how the app copes: an HTTP error, a server that takes the connection but never answers,
# and streams that play for FAIL_AFTER_S and then close, reset the connection, or go silent leaving it open.
FAILURE_TEST = [("HTTP 404", "404"), ("no answer", "hang"), ("closes after 6 s", "drop"),
                ("resets after 6 s", "reset"), ("goes silent after 6 s", "stall")]
FAIL_ID = 96001
FAIL_AFTER_S = 6
HANG_S = 120
fail_cat = str(len(live_categories) + 2)
live_cat_json.append({"category_id": fail_cat, "category_name": "ZZ Failure test", "parent_id": 0})
for i, (label, _) in enumerate(FAILURE_TEST):
    live_streams.append({"num": FAIL_ID + i, "name": f"Fail: {label}", "stream_type": "live", "stream_id": FAIL_ID + i,
                         "stream_icon": "", "epg_channel_id": None, "added": "1700000000", "category_id": fail_cat,
                         "custom_sid": "", "tv_archive": 0, "direct_source": ""})

# ---- movies -----------------------------------------------------------------------------------------------
adjectives = ["Silent", "Last", "Hidden", "Broken", "Golden", "Midnight", "Lost", "Crimson", "Frozen", "Wild", "Distant",
              "Electric", "Secret", "Burning", "Hollow", "Endless"]
nouns = ["Harbor", "Empire", "Signal", "Garden", "Frontier", "River", "Kingdom", "Code", "Horizon", "Echo", "Machine",
         "Island", "Promise", "Shadow", "Voyage", "Letter"]
movie_genres = ["Action", "Comedy", "Drama", "Kids", "Documentary", "Horror", "Sci-Fi", "Romance", "Thriller",
                "Animation", "Family", "Adult"]
vod_cat_json, movies = [], []
movie_id = 50000
for c, genre in enumerate(movie_genres, start=101):
    vod_cat_json.append({"category_id": str(c), "category_name": genre, "parent_id": 0})
    for n in range(60):
        title = f"The {random.choice(adjectives)} {random.choice(nouns)}"
        if n % 4 == 0:
            title += f" {random.randint(2, 4)}"
        rating = round(random.uniform(4.8, 8.9), 1)
        movies.append({
            "num": len(movies) + 1, "name": f"{title} ({random.randint(1985, 2025)})", "stream_type": "movie",
            "stream_id": movie_id, "stream_icon": f"{HOST}/poster/{movie_id % 16}.png",
            "rating": str(rating), "rating_5based": rating / 2, "added": "1700000000",
            "category_id": str(c), "container_extension": "mp4", "custom_sid": None, "direct_source": "",
        })
        movie_id += 1
movie_by_id = {m["stream_id"]: m for m in movies}

# ---- shows ------------------------------------------------------------------------------------------------
show_genres = ["Drama Series", "Comedy Series", "Crime", "Kids Shows", "Docuseries", "Sci-Fi Series", "Reality", "Anime",
               "XXX | Series"]
series_cat_json, series_list, series_info = [], [], {}
series_id, episode_id = 7000, 900000
for c, genre in enumerate(show_genres, start=201):
    series_cat_json.append({"category_id": str(c), "category_name": genre, "parent_id": 0})
    for n in range(20):
        name = f"{random.choice(adjectives)} {random.choice(nouns)}"
        year = random.randint(2008, 2025)
        series_list.append({
            "num": len(series_list) + 1, "name": name, "series_id": series_id,
            "cover": f"{HOST}/poster/{series_id % 16}.png",
            "plot": f"{name} follows a group of strangers whose lives collide in unexpected ways.",
            "cast": "Alex Doe, Sam Roe", "director": "J. Smith", "genre": genre.replace(" Series", ""),
            "releaseDate": f"{year}-03-01", "last_modified": "1700000000", "rating": str(round(random.uniform(6, 9), 1)),
            "rating_5based": 4, "backdrop_path": [], "category_id": str(c),
        })
        seasons = {}
        for s in range(1, random.randint(1, 3) + 1):
            eps = []
            for e in range(1, random.randint(6, 10) + 1):
                eps.append({
                    "id": str(episode_id), "episode_num": e, "title": f"{name} - S{s:02d}E{e:02d} - Chapter {e}",
                    "container_extension": "mp4", "season": s, "custom_sid": "", "added": "1700000000",
                    "direct_source": "",
                    "info": {"duration_secs": 360, "duration": "00:06:00", "plot": f"Episode {e} of season {s}.",
                             "movie_image": f"{HOST}/poster/{episode_id % 16}.png" if e % 2 else ""},
                })
                episode_id += 1
            seasons[str(s)] = eps
        series_info[series_id] = {
            "seasons": [], "info": {"name": name, "plot": series_list[-1]["plot"], "genre": series_list[-1]["genre"],
                                     "releaseDate": series_list[-1]["releaseDate"], "cast": "Alex Doe, Sam Roe"},
            "episodes": seasons,
        }
        series_id += 1

print(f"{len(live_streams)} live, {len(movies)} movies, {len(series_list)} shows", file=sys.stderr)

CACHE = {
    "get_live_categories": json.dumps(live_cat_json).encode(),
    "get_live_streams": json.dumps(live_streams).encode(),
    "get_vod_categories": json.dumps(vod_cat_json).encode(),
    "get_series_categories": json.dumps(series_cat_json).encode(),
}
LIVE_FILES = {i: (MEDIA / f"live{i}.ts").read_bytes() for i in range(4)}
# Channel 10 (UK: News 10) is a 4:3 picture, to test fitting it to the screen.
LIVE_4X3 = (MEDIA / "live4x3.ts").read_bytes() if (MEDIA / "live4x3.ts").exists() else None
# `touch .devtest/xtream/extra` makes the provider "add" three UK news channels, to test refreshes.
EXTRA_STREAMS = [{"num": 90001 + i, "name": f"UK: News Extra {i + 1}", "stream_type": "live", "stream_id": 90001 + i,
                  "stream_icon": "", "epg_channel_id": None, "added": "1700000000", "category_id": "1",
                  "custom_sid": "", "tv_archive": 0, "direct_source": ""} for i in range(3)]


SERVER_TZ = ZoneInfo("America/New_York")


def disc_png(size: int, color: tuple) -> bytes:
    """A coloured disc on a transparent square, to tell guide icons apart from the provider's gradient logos."""
    rows = bytearray()
    c = (size - 1) / 2
    for y in range(size):
        rows.append(0)
        for x in range(size):
            rows += bytes(color + (255,)) if (x - c) ** 2 + (y - c) ** 2 <= c * c else b"\x00\x00\x00\x00"

    def chunk(kind: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(rows), 9))
            + chunk(b"IEND", b""))


GUIDE_ICONS = [disc_png(96, c) for c in [(255, 196, 0), (0, 200, 160), (240, 80, 120)]]


def guide_icon(sid: int) -> str | None:
    """The guide's icon for a channel: for a third of those without a logo (the rest have neither), for every one whose
    logo is gone (404) and, to check the provider's logo wins, for some with a logo."""
    if sid % 9 == 3 or sid % 10 in (1, 6):
        return f"{HOST}/icon/{sid % len(GUIDE_ICONS)}.png"
    return None


def guide() -> bytes:
    titles = ["World News", "Match Day", "Morning Show", "The Big Film", "Nature Watch", "Top Hits", "Late Talk",
              "Kids Club", "Market Update", "Weather"]
    now = datetime.now(timezone.utc).replace(minute=0, second=0, microsecond=0)
    fmt = lambda t: t.strftime("%Y%m%d%H%M%S +0000")
    rng = random.Random(3)
    out = ['<?xml version="1.0" encoding="UTF-8"?>', '<tv generator-info-name="mock-xtream">']
    epg = [(s["epg_channel_id"], s["tv_archive"]) for s in live_streams if s["epg_channel_id"]]
    for s in live_streams:
        if s["epg_channel_id"]:
            icon = guide_icon(s["stream_id"])
            out.append(f'<channel id="{s["epg_channel_id"]}"><display-name>{s["epg_channel_id"]}</display-name>'
                       + (f'<icon src="{icon}"/>' if icon else "") + "</channel>")
    for i, archive in epg:
        t = now - (timedelta(days=3) if archive else timedelta(hours=3))
        while t < now + timedelta(hours=24):
            length = timedelta(minutes=rng.choice([30, 60, 90]))
            title = rng.choice(titles)
            out.append(f'<programme start="{fmt(t)}" stop="{fmt(t + length)}" channel="{i}"><title>{title}</title>'
                       f'<desc>{title}: today\'s programme with the latest stories.</desc></programme>')
            t += length
    out.append("</tv>")
    return "\n".join(out).encode()


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        LOG.write(f"{time.strftime('%H:%M:%S')} {self.command} {self.path[:160]} {args[1] if len(args) > 1 else ''}\n")

    def send_bytes(self, body: bytes, ctype: str, status: int = 200):
        self.send_response(status)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        if self.command != "HEAD":
            self.wfile.write(body)

    def do_HEAD(self):
        self.do_GET()

    def do_GET(self):
        url = urlparse(self.path)
        q = {k: v[0] for k, v in parse_qs(url.query).items()}
        try:
            if url.path == "/player_api.php":
                return self.api(q)
            if url.path == "/xmltv.php":
                return self.send_bytes(guide(), "application/xml")
            if url.path == "/get.php":
                return self.m3u(q)
            if m := re.fullmatch(r"/(logo|poster)/(\d+)\.png", url.path):
                return self.send_bytes((MEDIA / f"{m.group(1)}{m.group(2)}.png").read_bytes(), "image/png")
            if m := re.fullmatch(r"/icon/(\d+)\.png", url.path):
                return self.send_bytes(GUIDE_ICONS[int(m.group(1)) % len(GUIDE_ICONS)], "image/png")
            if m := re.fullmatch(r"/timeshift/([^/]+)/([^/]+)/(\d+)/(\d{4}-\d\d-\d\d:\d\d-\d\d)/(\d+)\.ts", url.path):
                return self.timeshift(m.group(1), m.group(2), int(m.group(3)), m.group(4), int(m.group(5)))
            if m := re.fullmatch(r"/(?:live/)?([^/]+)/([^/]+)/(\d+)(?:\.ts)?", url.path):
                return self.live(m.group(1), m.group(2), int(m.group(3)))
            if m := re.fullmatch(r"/(movie|series)/([^/]+)/([^/]+)/(\d+)\.mp4", url.path):
                if (m.group(2), m.group(3)) != (USER, PASS):
                    return self.send_bytes(b"denied", "text/plain", 403)
                return self.file_range(MEDIA / "movie.mp4", "video/mp4")
            self.send_bytes(b"not found", "text/plain", 404)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def api(self, q):
        if (q.get("username"), q.get("password")) != (USER, PASS):
            return self.send_bytes(b'{"user_info":{"auth":0}}', "application/json")
        action = q.get("action")
        if action is None:
            body = {"user_info": {"username": USER, "password": PASS, "message": "", "auth": 1, "status": "Active",
                                  "exp_date": "1893456000", "is_trial": "0", "active_cons": "0",
                                  "max_connections": "2", "allowed_output_formats": ["m3u8", "ts", "rtmp"]},
                    "server_info": {"url": "10.0.2.2", "port": str(PORT), "server_protocol": "http",
                                    "timezone": "America/New_York", "timestamp_now": int(time.time())}}
            return self.send_bytes(json.dumps(body).encode(), "application/json")
        if action == "get_live_streams" and (MEDIA / "slow").exists():
            time.sleep(4)
        if action == "get_live_streams" and (MEDIA / "extra").exists():
            return self.send_bytes(json.dumps(live_streams + EXTRA_STREAMS).encode(), "application/json")
        if action in CACHE:
            return self.send_bytes(CACHE[action], "application/json")
        cat = q.get("category_id")
        if action == "get_vod_streams":
            items = [m for m in movies if cat is None or m["category_id"] == cat]
            return self.send_bytes(json.dumps(items).encode(), "application/json")
        if action == "get_series":
            items = [s for s in series_list if cat is None or s["category_id"] == cat]
            return self.send_bytes(json.dumps(items).encode(), "application/json")
        if action == "get_vod_info":
            m = movie_by_id.get(int(q.get("vod_id", "0")))
            if m is None:
                return self.send_bytes(b'{"info":[],"movie_data":[]}', "application/json")
            genre = next(c["category_name"] for c in vod_cat_json if c["category_id"] == m["category_id"])
            body = {"info": {"movie_image": m["stream_icon"], "plot": f"{m['name']} is a gripping story about "
                             "courage, loss and the choices that define us. A test asset for the mock panel.",
                             "genre": genre, "releasedate": m["name"][-5:-1] + "-06-15", "duration_secs": 360,
                             "duration": "00:06:00", "director": "Jane Director", "cast": "Actor One, Actor Two",
                             "rating": m["rating"], "backdrop_path": []},
                    "movie_data": {"stream_id": m["stream_id"], "name": m["name"], "container_extension": "mp4"}}
            return self.send_bytes(json.dumps(body).encode(), "application/json")
        if action == "get_series_info":
            info = series_info.get(int(q.get("series_id", "0")))
            return self.send_bytes(json.dumps(info or {"info": [], "episodes": []}).encode(), "application/json")
        self.send_bytes(b"[]", "application/json")

    def m3u(self, q):
        """The first 300 channels as an Xtream panel's get.php would list them, archive given as `timeshift` days."""
        if (q.get("username"), q.get("password")) != (USER, PASS):
            return self.send_bytes(b"denied", "text/plain", 403)
        names = {c["category_id"]: c["category_name"] for c in live_cat_json}
        lines = [f'#EXTM3U url-tvg="{HOST}/xmltv.php?username={USER}&password={PASS}"']
        for s in live_streams[:300]:
            archive = f' timeshift="{s["tv_archive_duration"]}"' if s["tv_archive"] else ""
            if s["stream_id"] == 1002:
                archive += (f' catchup="default" catchup-source="{HOST}/{USER}/{PASS}/{s["stream_id"]}'
                            '?utc={utc}&end={utcend}&at={Y}-{m}-{d}:{H}-{M}&dur={duration:60}&id={catchup-id}"')
            lines.append(f'#EXTINF:-1 tvg-id="{s["epg_channel_id"] or ""}" tvg-name="{s["name"]}" tvg-logo="{s["stream_icon"]}"'
                         f' group-title="{names[str(s["category_id"])]}"{archive},{s["name"]}')
            lines.append(f"{HOST}/{USER}/{PASS}/{s['stream_id']}")
        self.send_bytes("\n".join(lines).encode(), "audio/x-mpegurl")

    def timeshift(self, user, password, minutes, start, sid):
        """Archive playback; `touch .devtest/xtream/noseek` serves it like a live stream that can't seek."""
        if (user, password) != (USER, PASS):
            return self.send_bytes(b"denied", "text/plain", 403)
        local = datetime.strptime(start, "%Y-%m-%d:%H-%M").replace(tzinfo=SERVER_TZ)
        LOG.write(f"{time.strftime('%H:%M:%S')} TIMESHIFT stream={sid} minutes={minutes} start={start} "
                  f"(server time) = {local.astimezone(timezone.utc):%Y-%m-%d %H:%M} UTC\n")
        if (MEDIA / "noseek").exists():
            return self.live(user, password, sid)
        return self.file_range(MEDIA / "movie.mp4", "video/mp4")

    def live(self, user, password, sid):
        if (user, password) != (USER, PASS):
            return self.send_bytes(b"denied", "text/plain", 403)
        audio = AUDIO_TEST[sid - AUDIO_ID][1] if 0 <= sid - AUDIO_ID < len(AUDIO_TEST) else None
        fail = FAILURE_TEST[sid - FAIL_ID][1] if 0 <= sid - FAIL_ID < len(FAILURE_TEST) else None
        if fail == "404":
            return self.send_bytes(b"not found", "text/plain", 404)
        if fail == "hang":
            self.close_connection = True
            time.sleep(HANG_S)
            return
        if audio:
            data = (MEDIA / "audio" / audio).read_bytes()
        else:
            data = LIVE_4X3 if sid == 1009 and LIVE_4X3 else LIVE_FILES[sid % 4]
        self.send_response(200)
        self.send_header("Content-Type", "video/x-matroska" if audio and audio.endswith(".mkv") else "video/mp2t")
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True
        rate = len(data) / 90 * 1.25
        chunk = 188 * 256
        started = time.time()
        for i in range(0, len(data), chunk):
            if fail and time.time() - started >= FAIL_AFTER_S:
                break
            self.wfile.write(data[i:i + chunk])
            time.sleep(chunk / rate)
        if fail == "reset":
            self.connection.setsockopt(socket.SOL_SOCKET, socket.SO_LINGER, struct.pack("ii", 1, 0))
            self.connection.close()
            raise ConnectionResetError
        if fail == "stall":
            time.sleep(HANG_S)

    def file_range(self, path: Path, ctype: str):
        size = path.stat().st_size
        start, end, status = 0, size - 1, 200
        if m := re.match(r"bytes=(\d*)-(\d*)", self.headers.get("Range", "")):
            start = int(m.group(1) or 0)
            end = min(int(m.group(2)), size - 1) if m.group(2) else size - 1
            status = 206
        self.send_response(status)
        self.send_header("Content-Type", ctype)
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", str(end - start + 1))
        if status == 206:
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        self.end_headers()
        if self.command == "HEAD":
            return
        with path.open("rb") as f:
            f.seek(start)
            left = end - start + 1
            while left > 0:
                block = f.read(min(65536, left))
                if not block:
                    break
                self.wfile.write(block)
                left -= len(block)


ThreadingHTTPServer.daemon_threads = True
ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()

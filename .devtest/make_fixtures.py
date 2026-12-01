"""Builds a test playlist + gzipped XMLTV guide served to the emulator at http://10.0.2.2:8799/."""
import gzip
import random
import re
from datetime import datetime, timedelta, timezone
from pathlib import Path

HERE = Path(__file__).parent
HOST = "http://10.0.2.2:8799"
random.seed(7)

entries = re.findall(r'(#EXTINF:[^\n]*)\n(\S+)', (HERE / "news.m3u").read_text())
wanted = ["24Horas.es", "ABCNewsLive2.us", "CBSNewsBoston.us", "CBSNewsChicago.us", "CBSNewsMiami.us",
          "CBSNewsLosAngeles.us", "CBSNewsColorado.us", "CBSNewsDetroit.us"]
news = []
for want in wanted:
    for info, url in entries:
        if f'tvg-id="{want}' in info and url.startswith("https"):
            news.append((info, url))
            break

demo = [
    ("demo.bbb", "Big Buck Bunny", "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"),
    ("demo.bipbop", "Apple Bipbop", "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"),
    ("demo.akamai", "Akamai Live Test", "https://cph-p2p-msl.akamaized.net/hls/live/2000341/test/master.m3u8"),
    ("demo.tos", "Tears of Steel", "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8"),
]

lines = [f'#EXTM3U url-tvg="{HOST}/epg.xml.gz"']
ids = []
for info, url in news:
    info = re.sub(r'group-title="[^"]*"', 'group-title="News"', info)
    lines += [info, url]
    ids.append(re.search(r'tvg-id="([^"]*)"', info).group(1))
for group in ["Demo streams", "Kids", "Adult"]:
    for tvg, name, url in demo:
        cid = f"{tvg}.{group.split()[0].lower()}"
        label = name if group == "Demo streams" else f"{group} {name}"
        lines += [f'#EXTINF:-1 tvg-id="{cid}" group-title="{group}",{label}', url]
        ids.append(cid)
for i in range(1, 4):
    lines += [f'#EXTINF:-1 group-title="Movies",Some Movie {i}', f"http://example.com/movie/u/p/{i}.mkv"]
(HERE / "test.m3u").write_text("\n".join(lines) + "\n")

titles = ["World News", "The Briefing", "Business Today", "Sports Tonight", "Weather Watch", "Morning Edition",
          "Global Report", "Tech Now", "Documentary: Ocean Life", "Evening News", "Newsroom Live", "Market Close"]
now = datetime.now(timezone.utc).replace(minute=0, second=0, microsecond=0)
fmt = lambda t: t.strftime("%Y%m%d%H%M%S +0000")
xml = ['<?xml version="1.0" encoding="UTF-8"?>', '<!DOCTYPE tv SYSTEM "xmltv.dtd">', '<tv generator-info-name="fixtures">']
for cid in ids:
    xml.append(f'  <channel id="{cid}"><display-name>{cid}</display-name></channel>')
for cid in ids:
    t = now - timedelta(hours=3)
    while t < now + timedelta(hours=12):
        length = timedelta(minutes=random.choice([30, 60, 60, 90]))
        title = random.choice(titles)
        xml.append(f'  <programme start="{fmt(t)}" stop="{fmt(t + length)}" channel="{cid}">'
                   f'<title lang="en">{title}</title><desc lang="en">{title} &amp; more: an in-depth look at '
                   f'the stories that matter today, with analysis and live reports.</desc></programme>')
        t += length
xml.append("</tv>")
with gzip.open(HERE / "epg.xml.gz", "wt", encoding="utf-8") as f:
    f.write("\n".join(xml))
print(f"{len(news)} news + {len(ids) - len(news)} demo channels, guide for {len(ids)} channels")

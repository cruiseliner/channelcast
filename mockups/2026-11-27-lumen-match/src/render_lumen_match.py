#!/usr/bin/env python3
"""News / ChannelCast Lumen-match mockups (2026-11-27).

News is ChannelCast: the TV Home Next News pill opens
com.cruiseliner.channelcast. Current main and Weather sides are 1920x1080
renders of the TV layout in MainActivity.ChannelCastScreen / WeatherUi
(v0.1.23 + Markets strip in the working tree is not on these sheets).
The article-reader current side is a real 1920x1080 TV screenshot
(proof/cc_reader_bbc.png); only the ChannelCast chrome is restyled
on the proposed side. No app code is changed and nothing is installed.
"""
from __future__ import annotations

import os
import shutil
import subprocess
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
OUT = HERE.parent
FULL = OUT / "full"
ASSETS = HERE / "assets"
PROOF_READER = Path("/workspace/channelcast/proof/cc_reader_bbc.png")

ROBOTO = "/usr/share/fonts/truetype/sand-box/google/Roboto/Roboto-VariableFont_wdth,wght.ttf"
OUTFIT = "/usr/share/fonts/truetype/sand-box/google/Outfit/Outfit-VariableFont_wght.ttf"

CHANNELS = [
    "Top Stories",
    "Weather",
    "Local",
    "Space Coast",
    "Markets",
    "Tech",
    "Entertainment",
    "Pro Wrestling",
    "Watchman",
]

HEADLINES = [
    {
        "title": "NASA stacks Artemis hardware at Kennedy ahead of the next lunar test",
        "source": "Florida Today",
        "when": "2026-11-25 11:20",
        "summary": "Crews at Kennedy Space Center moved the core stage into position this week, a visible step toward the next uncrewed lunar test flight. Local roads and airspace notices follow the usual rollout pattern.",
    },
    {
        "title": "Trade tariffs cause whiplash at Port Milwaukee",
        "source": "NPR",
        "when": "2026-11-26 16:40",
        "summary": "Sacha Pfeiffer visits Port Milwaukee to see how shifting tariff rules have affected the flow of goods and the regional economy around the Great Lakes.",
    },
    {
        "title": "Who are the candidates in Brazil's presidential election?",
        "source": "BBC News",
        "when": "2026-11-26 14:12",
        "summary": "Voters are choosing between two very different tickets, as Americas correspondent Ione Wells reports from Rio de Janeiro.",
    },
    {
        "title": "Trump votes early and in person in Florida ahead of midterm elections",
        "source": "USA Today",
        "when": "2026-11-25 18:05",
        "summary": None,
    },
    {
        "title": "Markets pause after a week of mixed signals from the Fed",
        "source": "CNBC",
        "when": "2026-11-25 09:02",
        "summary": "Major indexes ended a choppy week little changed as traders weighed the latest comments on the path of interest rates.",
    },
]

# Illustrative Cape Canaveral weather for the mockup, not a live pull.
HOURS = [
    ("1 PM", 76, "partly cloudy"),
    ("2 PM", 77, "partly cloudy"),
    ("3 PM", 76, "partly cloudy"),
    ("4 PM", 74, "partly cloudy"),
    ("5 PM", 72, "fair"),
    ("6 PM", 70, "fair"),
    ("7 PM", 68, "clear"),
    ("8 PM", 67, "clear"),
]
DAYS = [
    ("Today", "Partly cloudy", 77, 64, "partly cloudy"),
    ("Sat", "Mostly sunny", 79, 65, "sunny"),
    ("Sun", "Scattered showers", 74, 63, "rain"),
]


def icon_svg(kind: str, size: int, color: str) -> str:
    sw = max(1.5, size / 15)
    if "255,255,255" in color or color.endswith("0.86)"):
        cloud_fill = "#14121C"
    elif "FFC857" in color:
        cloud_fill = "#1C1C1E"
    else:
        cloud_fill = "#1C1C1E"
    if kind in ("sunny", "fair", "clear"):
        paths = f"""
        <circle cx="12" cy="12" r="3.6" fill="none" stroke="{color}" stroke-width="{sw}"/>
        <g stroke="{color}" stroke-width="{sw}" stroke-linecap="round">
          <path d="M12 3v2.2M12 18.8V21M3 12h2.2M18.8 12H21"/>
          <path d="M5.4 5.4l1.6 1.6M17 17l1.6 1.6M5.4 18.6l1.6-1.6M17 7l1.6-1.6"/>
        </g>"""
    elif kind in ("partly cloudy",):
        paths = f"""
        <circle cx="9.2" cy="8.4" r="3.2" fill="none" stroke="{color}" stroke-width="{sw}"/>
        <g stroke="{color}" stroke-width="{sw}" stroke-linecap="round">
          <path d="M9.2 3.4v1.5M4.4 8.4H2.9M5.2 4.4l1.1 1.1M13.2 4.4l-1.1 1.1"/>
        </g>
        <path d="M8 16.8h8.6a3.1 3.1 0 0 0-.2-6.2 4.1 4.1 0 0 0-7.6 1.3A3 3 0 0 0 8 16.8z"
              fill="{cloud_fill}" stroke="{color}" stroke-width="{sw}" stroke-linejoin="round"/>"""
    elif kind == "rain":
        paths = f"""
        <path d="M8 14.2h8.6a3.1 3.1 0 0 0-.2-6.2 4.1 4.1 0 0 0-7.6 1.3A3 3 0 0 0 8 14.2z"
              fill="none" stroke="{color}" stroke-width="{sw}" stroke-linejoin="round"/>
        <g stroke="{color}" stroke-width="{sw}" stroke-linecap="round">
          <path d="M10 16.6v2.4M13 16.6v3M16 16.6v2.4"/>
        </g>"""
    else:
        paths = f"""
        <path d="M8 16.2h8.6a3.1 3.1 0 0 0-.2-6.2 4.1 4.1 0 0 0-7.6 1.3A3 3 0 0 0 8 16.2z"
              fill="none" stroke="{color}" stroke-width="{sw}" stroke-linejoin="round"/>"""
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 24 24">{paths}</svg>'


def chrome_shot(html_path: Path, png_path: Path, w: int = 1920, h: int = 1080) -> Path:
    png_path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [
            "google-chrome",
            "--headless=new",
            "--no-sandbox",
            "--disable-gpu",
            "--hide-scrollbars",
            "--allow-file-access-from-files",
            "--force-device-scale-factor=1",
            f"--window-size={w},{h}",
            "--virtual-time-budget=4000",
            f"--screenshot={png_path}",
            "file://" + str(html_path),
        ],
        check=True,
        capture_output=True,
    )
    im = Image.open(png_path).convert("RGB")
    if im.size != (w, h):
        im = im.resize((w, h), Image.Resampling.LANCZOS)
        im.save(png_path)
    print(png_path)
    return png_path


# ---------------------------------------------------------------------------
# Current TV chrome (Material 3 dark, Roboto, amber focus)
# ---------------------------------------------------------------------------

CURRENT_CSS = f"""
@font-face {{ font-family: Roboto; src: url("file://{ROBOTO}"); font-weight: 100 900; font-style: normal; }}
* {{ box-sizing: border-box; margin: 0; padding: 0; }}
html, body {{
  width: 1920px; height: 1080px; overflow: hidden;
  background: #0E1014; color: #E8ECF4;
  font-family: Roboto, sans-serif;
  -webkit-font-smoothing: antialiased;
}}
.app {{ display: flex; width: 1920px; height: 1080px; }}
.sidebar {{
  width: 608px; height: 1080px; background: #12141A;
  padding: 32px; display: flex; flex-direction: column; gap: 16px; flex-shrink: 0;
}}
.brand {{ font-size: 48px; font-weight: 400; line-height: 1.15; letter-spacing: 0; }}
.status {{ font-size: 24px; font-weight: 400; color: #9AA3B5; line-height: 1.3; max-height: 62px; overflow: hidden; }}
.hr {{ height: 1px; background: rgba(232,236,244,0.12); border: 0; }}
.ch-list {{ flex: 1; display: flex; flex-direction: column; gap: 4px; overflow: hidden; }}
.row {{
  display: flex; align-items: center; width: 100%;
  border-radius: 16px; padding: 12px 16px;
  position: relative;
}}
.row.selected {{ background: #2A3344; }}
.row.h-selected {{ background: #1E2633; }}
.row.focused {{ box-shadow: inset 0 0 0 4px #FFC857; }}
.bar {{
  width: 8px; height: 48px; border-radius: 4px; margin-right: 20px; flex-shrink: 0;
  background: transparent;
}}
.bar.selected {{ background: #6B7C93; }}
.bar.focused {{ background: #FFC857; }}
.ch-name {{ font-size: 30px; font-weight: 400; color: #C5CDD8; line-height: 1.2; }}
.ch-name.selected {{ font-weight: 600; color: #F2F5FA; }}
.refresh {{ font-size: 28px; font-weight: 500; color: #E8ECF4; padding: 16px; align-self: flex-start; }}
.main {{
  flex: 1; min-width: 0; height: 1080px; padding: 40px;
  display: flex; flex-direction: column; gap: 16px;
}}
.col-title {{ font-size: 48px; font-weight: 400; line-height: 1.15; }}
.h-list {{ flex: 1; display: flex; flex-direction: column; gap: 12px; overflow: hidden; }}
.h-title {{ font-size: 32px; font-weight: 400; line-height: 1.25; color: #E8ECF4; }}
.h-title.sel {{ font-weight: 600; }}
.h-meta {{ font-size: 24px; color: #9AA3B5; margin-top: 2px; }}
.h-sum {{ font-size: 28px; color: #9AA3B5; margin-top: 8px; line-height: 1.35;
         display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; }}
.story {{
  width: 800px; height: 1080px; background: #161A22; padding: 40px;
  display: flex; flex-direction: column; gap: 24px; flex-shrink: 0; overflow: hidden;
}}
.story-kicker {{ font-size: 28px; font-weight: 500; color: #E8ECF4; letter-spacing: 0.04em; }}
.story-title {{ font-size: 44px; font-weight: 400; line-height: 1.2; }}
.story-meta {{ font-size: 24px; color: #9AA3B5; }}
.story-body {{ font-size: 32px; font-weight: 400; line-height: 1.4; color: #E8ECF4; }}
.open {{ font-size: 32px; font-weight: 500; color: #E8ECF4; padding: 24px 0; }}
/* Weather */
.w-scroll {{ flex: 1; display: flex; flex-direction: column; gap: 18px; overflow: hidden; }}
.alerts {{ display: flex; gap: 16px; }}
.alert {{
  background: #FFB74D; color: #1A1208; font-size: 24px; font-weight: 600;
  border-radius: 40px; padding: 12px 24px;
}}
.card {{ background: #1C1C1E; border-radius: 36px; padding: 22px 28px; }}
.card.hourly, .card.daily, .card.hazard {{ border-radius: 32px; }}
.loc {{ font-size: 28px; font-weight: 500; color: #9AB0D0; }}
.now-row {{ display: flex; align-items: center; gap: 24px; margin-top: 8px; }}
.temp {{ font-size: 72px; font-weight: 700; letter-spacing: -1px; color: #F5F5F7; line-height: 1; }}
.cond {{ font-size: 32px; font-weight: 600; color: #F5F5F7; }}
.wind {{ font-size: 24px; color: #8E8E93; margin-top: 2px; }}
.now-top {{ display: flex; align-items: center; justify-content: space-between; }}
.label {{ font-size: 28px; font-weight: 500; color: #8E8E93; }}
.hours {{ display: flex; gap: 8px; padding: 8px 0 0; }}
.hour {{ width: 128px; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 12px; }}
.hour .t {{ font-size: 22px; color: #8E8E93; }}
.hour .deg {{ font-size: 32px; font-weight: 600; color: #F5F5F7; }}
.day {{ display: flex; align-items: center; gap: 20px; padding: 4px 0; }}
.day .name {{ width: 112px; font-size: 32px; font-weight: 600; color: #F5F5F7; flex-shrink: 0; }}
.day .c {{ flex: 1; font-size: 28px; color: #8E8E93; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }}
.day .hi {{ font-size: 32px; font-weight: 600; color: #F5F5F7; }}
.day .lo {{ font-size: 32px; color: #8E8E93; margin-left: 20px; }}
.hazard-art {{
  height: 100px; border-radius: 32px 32px 0 0;
  background:
    repeating-linear-gradient(135deg, #1a1a1c 0 12px, #161618 12px 24px);
  display: flex; align-items: flex-end; padding: 20px 28px;
  color: #8E8E93; font-size: 22px;
}}
.card.hazard {{ padding: 0; overflow: hidden; }}
.hazard-copy {{ padding: 24px 28px 28px; }}
.hazard-copy .ht {{ font-size: 32px; font-weight: 600; color: #F5F5F7; }}
.hazard-copy .hd {{ font-size: 24px; color: #8E8E93; margin-top: 8px; }}
.src {{ font-size: 22px; color: #8E8E93; padding: 8px 8px 0; }}
"""


def current_sidebar(selected: str, focused_channel: str | None, status: str) -> str:
    rows = []
    for name in CHANNELS:
        sel = name == selected
        foc = name == focused_channel
        cls = "row" + (" selected" if sel else "") + (" focused" if foc else "")
        bar = "bar" + (" focused" if foc else " selected" if sel else "")
        ncls = "ch-name" + (" selected" if sel else "")
        rows.append(
            f'<div class="{cls}"><div class="{bar}"></div><div class="{ncls}">{name}</div></div>'
        )
    return f"""
    <div class="sidebar">
      <div class="brand">ChannelCast</div>
      <div class="status">{status}</div>
      <div class="hr"></div>
      <div class="ch-list">{''.join(rows)}</div>
      <div class="refresh">Refresh</div>
    </div>
    """


def current_main_html() -> str:
    story = HEADLINES[0]
    items = []
    for i, h in enumerate(HEADLINES):
        sel = i == 0
        foc = i == 0
        cls = "row" + (" h-selected" if sel else "") + (" focused" if foc else "")
        bar = "bar" + (" focused" if foc else " selected" if sel else "")
        tcls = "h-title" + (" sel" if sel else "")
        meta = f"{h['source']} · {h['when']}"
        summ = f'<div class="h-sum">{h["summary"]}</div>' if h["summary"] else ""
        items.append(
            f'<div class="{cls}"><div class="{bar}"></div>'
            f'<div><div class="{tcls}">{h["title"]}</div>'
            f'<div class="h-meta">{meta}</div>{summ}</div></div>'
        )
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{CURRENT_CSS}</style></head>
<body><div class="app">
{current_sidebar("Top Stories", None, "top · 24 headlines")}
<div class="main">
  <div class="col-title">Top Stories</div>
  <div class="h-list">{''.join(items)}</div>
</div>
<div class="story">
  <div class="story-kicker">STORY</div>
  <div class="story-title">{story["title"]}</div>
  <div class="story-meta">{story["source"]} · {story["when"]}</div>
  <div class="hr"></div>
  <div class="story-body">{story["summary"]}</div>
  <div class="open">Open article</div>
</div>
</div></body></html>"""


def hours_html(color: str, size: int) -> str:
    bits = []
    for label, temp, kind in HOURS:
        bits.append(
            f'<div class="hour"><div class="t">{label}</div>'
            f'{icon_svg(kind, size, color)}'
            f'<div class="deg">{temp}°</div></div>'
        )
    return "".join(bits)


def days_html(current: bool) -> str:
    bits = []
    icon_c = "#8E8E93" if current else "rgba(255,255,255,0.55)"
    for name, cond, hi, lo, kind in DAYS:
        bits.append(
            f'<div class="day"><div class="name">{name}</div>'
            f'{icon_svg(kind, 56 if current else 56, icon_c)}'
            f'<div class="c">{cond}</div>'
            f'<div class="hi">{hi}°</div><div class="lo">{lo}°</div></div>'
        )
    return "".join(bits)


def current_weather_html() -> str:
    now_icon = icon_svg("partly cloudy", 128, "#FFC857")
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{CURRENT_CSS}</style></head>
<body><div class="app">
{current_sidebar("Weather", "Weather", "Weather · 76° Partly cloudy")}
<div class="main">
  <div class="col-title">Weather</div>
  <div class="w-scroll">
    <div class="alerts"><div class="alert">High Surf Advisory</div></div>
    <div class="card">
      <div class="now-top">
        <div>
          <div class="loc">Cape Canaveral, FL</div>
          <div class="now-row">
            <div class="temp">76°</div>
            <div>
              <div class="cond">Partly cloudy</div>
              <div class="wind">Wind E 8 mph · Humidity 62%</div>
            </div>
          </div>
        </div>
        {now_icon}
      </div>
    </div>
    <div class="card hourly">
      <div class="label" style="padding:0 32px 0;margin-bottom:8px">Hourly</div>
      <div class="hours" style="padding:0 24px 8px">{hours_html("#FFC857", 64)}</div>
    </div>
    <div class="card daily">
      <div class="label" style="margin-bottom:16px">3-day</div>
      {days_html(True)}
    </div>
    <div class="card hazard">
      <div class="hazard-art">NWS MLB graphicast — placeholder, not a live map</div>
      <div class="hazard-copy">
        <div class="ht">Coastal Hazards Outlook</div>
        <div class="hd">Elevated rip current risk and high surf along Brevard beaches through Sunday evening.</div>
      </div>
    </div>
    <div class="src">NWS Melbourne · ZIP 32920</div>
  </div>
</div>
</div></body></html>"""


# ---------------------------------------------------------------------------
# Proposed Lumen chrome
# ---------------------------------------------------------------------------

PROPOSED_CSS = f"""
@font-face {{ font-family: Outfit; src: url("file://{OUTFIT}"); font-weight: 100 900; font-style: normal; }}
* {{ box-sizing: border-box; margin: 0; padding: 0; }}
html, body {{
  width: 1920px; height: 1080px; overflow: hidden;
  background: #050507; color: #fff;
  font-family: Outfit, sans-serif;
  -webkit-font-smoothing: antialiased;
}}
.amb {{
  position: absolute; inset: 0;
  background: #050507;
}}
.amb::after {{
  content: "";
  position: absolute; left: 50%; top: 30%;
  width: 420px; height: 420px;
  transform: translate(-50%, -50%);
  background: url("assets/lumen_ambient.png") center / 100% 100% no-repeat;
  pointer-events: none;
}}
.app {{ display: flex; width: 1920px; height: 1080px; position: relative; }}
.panel {{
  width: 560px; height: 1080px; flex-shrink: 0;
  background: linear-gradient(180deg, #F7141220, #F70C0B11);
  background: linear-gradient(180deg, rgba(20,18,32,0.97), rgba(12,11,17,0.97));
  border-right: 1px solid rgba(255,255,255,0.07);
  box-shadow: inset 0 1px 0 rgba(255,255,255,0.12);
  padding: 28px 20px 20px 24px;
  display: flex; flex-direction: column; gap: 8px;
}}
.brand {{ font-size: 56px; font-weight: 300; line-height: 1.1; }}
.status {{ font-size: 26px; font-weight: 400; color: rgba(255,255,255,0.55); line-height: 1.3; }}
.section {{
  font-size: 22px; font-weight: 500; letter-spacing: 0.16em;
  color: rgba(255,255,255,0.34); text-transform: uppercase; margin: 6px 0 2px;
}}
.ch-list {{ flex: 1; display: flex; flex-direction: column; gap: 2px; }}
.ch {{
  position: relative;
  border-radius: 12px;
  padding: 11px 18px;
  font-size: 32px; font-weight: 400;
  color: rgba(255,255,255,0.72);
  line-height: 1.2;
}}
.ch .nm {{ position: relative; z-index: 1; text-transform: none; letter-spacing: 0; font-size: 32px; font-weight: 400; }}
.focus-slot {{ position: relative; z-index: 3; }}
.focus-slot .glow {{
  position: absolute; z-index: 0; pointer-events: none;
  background: url("assets/lumen_glow.png") center / 100% 100% no-repeat;
}}
.focus-slot.scaled {{ transform: scale(1.05); transform-origin: left center; }}
.focus-slot > .ch, .focus-slot > .h, .focus-slot > .open {{ position: relative; z-index: 1; }}
.ch.dim {{ color: rgba(255,255,255,0.60); }}
.ch.selected {{
  background: rgba(255,255,255,0.12);
  box-shadow: inset 0 0 0 1px rgba(255,255,255,0.14);
  color: #fff;
}}
.ch.selected .nm {{ color: #fff; }}
.ch.focused {{
  background: #fff; color: #0A0C10; font-weight: 400;
  z-index: 1;
}}
.ch.focused .nm {{ color: #0A0C10; }}
.glow {{
  position: absolute; z-index: 0; pointer-events: none;
  background: url("assets/lumen_glow.png") center / 100% 100% no-repeat;
}}
.ch.focused .label, .h.focused .h-title, .h.focused .h-meta, .h.focused .h-sum {{
  color: #0A0C10;
}}
.ch .label {{ position: relative; z-index: 1; }}
.refresh {{
  position: relative;
  margin-top: 8px;
  border-radius: 12px;
  padding: 12px 18px;
  font-size: 32px; color: rgba(255,255,255,0.72);
  background: rgba(255,255,255,0.035);
  box-shadow: inset 0 0 0 1px rgba(255,255,255,0.07);
}}
.main {{
  flex: 1; min-width: 0; height: 1080px;
  padding: 24px 24px 24px 24px;
  display: flex; flex-direction: column; gap: 14px;
  position: relative;
}}
.main-head {{
  display: flex; align-items: flex-start; justify-content: space-between;
  gap: 20px;
  padding: 4px 12px 0 12px;
}}
.col-title {{ font-size: 52px; font-weight: 300; line-height: 1.1; min-width: 0; }}
.clock {{ text-align: right; flex-shrink: 0; }}
.clock .time {{ font-size: 48px; font-weight: 200; line-height: 1; }}
.clock .date {{ font-size: 24px; color: rgba(255,255,255,0.55); margin-top: 4px; }}
.h-list {{ flex: 1; display: flex; flex-direction: column; gap: 8px; overflow: visible; padding: 20px 16px 16px; }}
.focus-slot.scaled > .h {{
  box-shadow: 0 0 22px 5px rgba(150, 80, 255, 0.50);
}}
.h {{
  position: relative;
  border-radius: 12px;
  padding: 14px 20px;
  background: rgba(255,255,255,0.035);
  box-shadow: inset 0 0 0 1px rgba(255,255,255,0.07);
}}
.h.selected {{
  background: rgba(255,255,255,0.12);
  box-shadow: inset 0 0 0 1px rgba(255,255,255,0.14);
}}
.h.focused {{
  background: #fff;
  box-shadow: none;
  z-index: 1;
}}
.h-title {{ font-size: 32px; font-weight: 400; color: #fff; line-height: 1.25; position: relative; z-index: 1; }}
.h.selected .h-title {{ font-weight: 400; }}
.h-meta {{ font-size: 22px; color: rgba(255,255,255,0.55); margin-top: 2px; position: relative; z-index: 1; }}
.h.focused .h-meta, .h.focused .h-sum {{ color: rgba(10,12,16,0.62); }}
.h-sum {{
  font-size: 26px; color: rgba(255,255,255,0.55); margin-top: 6px; line-height: 1.35;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
  position: relative; z-index: 1;
}}
.story {{
  width: 760px; height: 1056px; margin: 12px 12px 12px 0; flex-shrink: 0;
  border-radius: 18px;
  background: linear-gradient(180deg, rgba(20,18,32,0.97), rgba(12,11,17,0.97));
  box-shadow: inset 0 0 0 1px rgba(255,255,255,0.07), inset 0 1px 0 rgba(255,255,255,0.12);
  padding: 36px 36px 32px;
  display: flex; flex-direction: column; gap: 18px; overflow: hidden;
}}
.story-kicker {{
  font-size: 22px; font-weight: 500; letter-spacing: 0.16em;
  color: rgba(255,255,255,0.34); text-transform: uppercase;
}}
.story-title {{ font-size: 52px; font-weight: 300; line-height: 1.2; }}
.story-meta {{ font-size: 26px; color: rgba(255,255,255,0.55); }}
.rule {{ height: 1px; background: rgba(255,255,255,0.07); }}
.story-body {{ font-size: 32px; font-weight: 400; line-height: 1.45; color: rgba(255,255,255,0.86); }}
.open {{
  position: relative;
  align-self: flex-start;
  margin-top: 8px;
  border-radius: 12px;
  padding: 14px 22px;
  font-size: 30px;
  color: rgba(255,255,255,0.86);
  box-shadow: inset 0 0 0 1px rgba(255,255,255,0.14);
  background: rgba(255,255,255,0.035);
}}
/* Weather proposed */
.w-scroll {{ flex: 1; display: flex; flex-direction: column; gap: 12px; overflow: hidden; padding: 0 12px 8px; }}
.alerts {{ display: flex; gap: 12px; }}
.alert {{
  background: #FFB74D; color: #1A1208; font-size: 26px; font-weight: 500;
  border-radius: 12px; padding: 10px 16px;
}}
.gcard {{
  border-radius: 18px;
  background: linear-gradient(180deg, rgba(20,18,32,0.85), rgba(12,11,17,0.85));
  box-shadow: inset 0 0 0 1px rgba(255,255,255,0.07), inset 0 1px 0 rgba(255,255,255,0.12);
  padding: 16px 22px;
}}
.loc {{ font-size: 26px; font-weight: 400; letter-spacing: 0; color: rgba(255,255,255,0.55); text-transform: none; }}
.now-row {{ display: flex; align-items: center; gap: 20px; margin-top: 8px; }}
.temp {{ font-size: 88px; font-weight: 200; letter-spacing: -0.03em; color: #fff; line-height: 1; }}
.cond {{ font-size: 30px; font-weight: 400; color: #fff; }}
.wind {{ font-size: 26px; color: rgba(255,255,255,0.55); margin-top: 2px; }}
.now-top {{ display: flex; align-items: center; justify-content: space-between; }}
.label {{ font-size: 22px; font-weight: 500; letter-spacing: 0.16em; color: rgba(255,255,255,0.34); text-transform: uppercase; }}
.hours {{ display: flex; gap: 4px; padding: 10px 0 0; }}
.hour {{ width: 128px; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 8px; }}
.hour .t {{ font-size: 22px; color: rgba(255,255,255,0.55); }}
.hour .deg {{ font-size: 28px; font-weight: 400; color: #fff; }}
.day {{ display: flex; align-items: center; gap: 16px; padding: 4px 0; }}
.day .name {{ width: 120px; font-size: 28px; color: #fff; flex-shrink: 0; }}
.day .c {{ flex: 1; font-size: 24px; color: rgba(255,255,255,0.55); }}
.day .hi {{ font-size: 28px; color: #fff; }}
.day .lo {{ font-size: 28px; color: rgba(255,255,255,0.55); margin-left: 16px; }}
.hazard-art {{
  height: 72px; border-radius: 18px 18px 0 0;
  background:
    repeating-linear-gradient(135deg, rgba(255,255,255,0.03) 0 12px, rgba(255,255,255,0.015) 12px 24px);
  display: flex; align-items: flex-end; padding: 16px 24px;
  color: rgba(255,255,255,0.55); font-size: 22px;
}}
.gcard.hazard {{ padding: 0; overflow: hidden; position: relative; }}
.gcard.hazard.focused {{
  transform: scale(1.05); transform-origin: center center;
  box-shadow: inset 0 0 0 3px #fff;
  z-index: 2;
}}
.hazard-copy {{ padding: 12px 22px 14px; }}
.hazard-copy .ht {{ font-size: 28px; font-weight: 400; color: #fff; }}
.hazard-copy .hd {{ font-size: 22px; color: rgba(255,255,255,0.55); margin-top: 4px; display: none; }}
.src {{ font-size: 22px; color: rgba(255,255,255,0.34); padding: 2px 8px 0; }}
"""


def glow_style(spread: int = 34) -> str:
    # spread past each edge, used as absolute offsets
    return f"top:-{spread}px;left:-{spread}px;right:-{spread}px;bottom:-{spread}px;"


def proposed_sidebar(selected: str, focused_channel: str | None, status: str) -> str:
    rows = []
    for name in CHANNELS:
        sel = name == selected
        foc = name == focused_channel
        cls = "ch" + (" focused" if foc else " selected" if sel else " dim")
        glow = f'<div class="glow" style="{glow_style()}"></div>' if foc else ""
        inner = f'<div class="{cls}"><span class="nm">{name}</span></div>'
        if foc:
            rows.append(f'<div class="focus-slot scaled"><div class="glow" style="{glow_style()}"></div>{inner}</div>')
        else:
            rows.append(inner)
    return f"""
    <div class="panel">
      <div class="brand">ChannelCast</div>
      <div class="status">{status}</div>
      <div class="section">Channels</div>
      <div class="ch-list">{''.join(rows)}</div>
      <div class="refresh">Refresh</div>
    </div>
    """


def clock() -> str:
    return """<div class="clock"><div class="time">8:12 PM</div><div class="date">Fri, Nov 27</div></div>"""


def proposed_main_html() -> str:
    story = HEADLINES[0]
    items = []
    for i, h in enumerate(HEADLINES):
        sel = i == 0
        foc = i == 0
        cls = "h" + (" focused" if foc else " selected" if sel else "")
        glow = f'<div class="glow" style="{glow_style()}"></div>' if foc else ""
        meta = f"{h['source']} · {h['when']}"
        summ = f'<div class="h-sum">{h["summary"]}</div>' if h["summary"] else ""
        inner = (
            f'<div class="{cls}"><div class="h-title">{h["title"]}</div>'
            f'<div class="h-meta">{meta}</div>{summ}</div>'
        )
        if foc:
            items.append(f'<div class="focus-slot scaled"><div class="glow" style="{glow_style()}"></div>{inner}</div>')
        else:
            items.append(inner)
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{PROPOSED_CSS}</style></head>
<body>
<div class="amb"></div>
<div class="app">
{proposed_sidebar("Top Stories", None, "top · 24 headlines")}
<div class="main">
  <div class="main-head"><div class="col-title">Top Stories</div>{clock()}</div>
  <div class="h-list">{''.join(items)}</div>
</div>
<div class="story">
  <div class="story-kicker">Story</div>
  <div class="story-title">{story["title"]}</div>
  <div class="story-meta">{story["source"]} · {story["when"]}</div>
  <div class="rule"></div>
  <div class="story-body">{story["summary"]}</div>
  <div class="open">Open article</div>
</div>
</div>
</body></html>"""


def proposed_weather_html() -> str:
    now_icon = icon_svg("partly cloudy", 112, "rgba(255,255,255,0.86)")
    # Weather channel is focused (white pill + glow), showing the groups-panel match.
    # Hazard card sits in the stack, unfocused, still openable.
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{PROPOSED_CSS}</style></head>
<body>
<div class="amb"></div>
<div class="app">
{proposed_sidebar("Weather", "Weather", "Weather · 76° Partly cloudy")}
<div class="main">
  <div class="main-head"><div class="col-title">Weather</div>{clock()}</div>
  <div class="w-scroll">
    <div class="alerts"><div class="alert">High Surf Advisory</div></div>
    <div class="gcard">
      <div class="now-top">
        <div>
          <div class="loc">Cape Canaveral, FL</div>
          <div class="now-row">
            <div class="temp">76°</div>
            <div>
              <div class="cond">Partly cloudy</div>
              <div class="wind">Wind E 8 mph · Humidity 62%</div>
            </div>
          </div>
        </div>
        {now_icon}
      </div>
    </div>
    <div class="gcard">
      <div class="label">Hourly</div>
      <div class="hours">{hours_html("rgba(255,255,255,0.86)", 56)}</div>
    </div>
    <div class="gcard">
      <div class="label" style="margin-bottom:8px">3-day</div>
      {days_html(False)}
    </div>
    <div class="gcard hazard">
      <div class="hazard-art">NWS MLB graphicast — placeholder, not a live map</div>
      <div class="hazard-copy">
        <div class="ht">Coastal Hazards Outlook</div>
        <div class="hd">Elevated rip current risk and high surf along Brevard beaches through Sunday evening.</div>
      </div>
    </div>
    <div class="src">NWS Melbourne · ZIP 32920</div>
  </div>
</div>
</div>
</body></html>"""


# ---------------------------------------------------------------------------
# Weather scrolled to graphicasts (02b)
# ---------------------------------------------------------------------------

SCROLLED_EXTRA_CSS = """
.sample-badge {
  position: absolute;
  left: 16px; bottom: 16px;
  background: rgba(0,0,0,0.78);
  color: #F5F5F7;
  font-size: 20px;
  font-weight: 500;
  line-height: 1.2;
  padding: 8px 12px;
  border-radius: 6px;
  letter-spacing: 0.01em;
}
.app.scrolled .hazard-art {
  height: auto;
  padding: 0;
  display: block;
  position: relative;
  overflow: hidden;
  background: #111;
}
.app.scrolled .hazard-art img {
  display: block;
  width: 100%;
  aspect-ratio: 16 / 10;
  height: auto;
  object-fit: cover;
  object-position: left center;
}
.app.scrolled .hazard-copy .hd {
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
"""

CURRENT_SCROLLED_CSS = CURRENT_CSS + SCROLLED_EXTRA_CSS + """
.app.scrolled .main { padding: 28px 40px; }
.app.scrolled .hazard-art { border-radius: 32px 32px 0 0; }
.app.scrolled .hazard-copy { padding: 16px 24px 18px; }
.app.scrolled .card.hazard { position: relative; }
.app.scrolled .card.hazard.focused::after {
  content: "";
  position: absolute;
  inset: 0;
  border-radius: inherit;
  box-shadow: inset 0 0 0 4px #FFC857;
  pointer-events: none;
}
.app.scrolled .w-scroll { gap: 14px; }
"""

PROPOSED_SCROLLED_CSS = PROPOSED_CSS + SCROLLED_EXTRA_CSS + """
.app.scrolled .main { padding: 16px 24px; }
.app.scrolled .w-scroll { padding: 0 12px 0; overflow: visible; }
.app.scrolled .hazard-art { border-radius: 18px 18px 0 0; }
.app.scrolled .hazard-copy .hd { display: -webkit-box; margin-top: 4px; }
.app.scrolled .gcard.hazard { position: relative; overflow: hidden; }
.app.scrolled .gcard.hazard.focused {
  transform: none;
  box-shadow: none;
  z-index: 2;
}
.app.scrolled .gcard.hazard.focused::after {
  content: "";
  position: absolute;
  inset: 0;
  border-radius: inherit;
  box-shadow: inset 0 0 0 3px #fff;
  pointer-events: none;
}
.app.scrolled .hazard-slot {
  position: relative;
  z-index: 3;
  border-radius: 18px;
  box-shadow: 0 0 36px 12px rgba(150, 80, 255, 0.55);
}
.app.scrolled .hazard-slot > .gcard { position: relative; z-index: 1; }
.app.scrolled .hazard-slot .glow {
  position: absolute;
  z-index: 0;
  pointer-events: none;
  background: url("assets/lumen_glow.png") center / 100% 100% no-repeat;
}
"""

RIP_TITLE = "Rip Current Risk"
RIP_CAPTION = (
    "There is a Moderate to High Risk of rip currents at the beaches of "
    "Central Florida. Follow the guidance of lifeguards."
)
RIP_IMG = "assets/graphicast-rip-current.jpg"
SAMPLE_BADGE = "Sample · NWS Melbourne graphicast, 27 Nov 2026"
WX_STATUS = "Weather · 76° Partly cloudy"
WX_SOURCE = "NWS Melbourne · ZIP 32920 · Sample, public graphicast 27 Nov 2026"


def current_weather_scrolled_html() -> str:
    # Weather stays selected; focus is on the graphicast card.
    art = (
        f'<div class="hazard-art">'
        f'<img src="{RIP_IMG}" alt="Rip Current Risk, sample NWS Melbourne graphicast">'
        f"</div>"
    )
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{CURRENT_SCROLLED_CSS}</style></head>
<body><div class="app scrolled">
{current_sidebar("Weather", None, WX_STATUS)}
<div class="main">
  <div class="col-title">Weather</div>
  <div class="w-scroll">
    <div class="card hazard focused">
      {art}
      <div class="hazard-copy">
        <div class="ht">{RIP_TITLE}</div>
        <div class="hd">{RIP_CAPTION}</div>
      </div>
    </div>
    <div class="src">{WX_SOURCE}</div>
  </div>
</div>
</div></body></html>"""


def proposed_weather_scrolled_html() -> str:
    art = (
        f'<div class="hazard-art">'
        f'<img src="{RIP_IMG}" alt="Rip Current Risk, sample NWS Melbourne graphicast">'
        f"</div>"
    )
    card = f"""
    <div class="gcard hazard focused">
      {art}
      <div class="hazard-copy">
        <div class="ht">{RIP_TITLE}</div>
        <div class="hd">{RIP_CAPTION}</div>
      </div>
    </div>"""
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{PROPOSED_SCROLLED_CSS}</style></head>
<body>
<div class="amb"></div>
<div class="app scrolled">
{proposed_sidebar("Weather", None, WX_STATUS)}
<div class="main">
  <div class="main-head"><div class="col-title">Weather</div>{clock()}</div>
  <div class="w-scroll">
    <div class="hazard-slot">
      <div class="glow" style="{glow_style()}"></div>
      {card}
    </div>
    <div class="src">{WX_SOURCE}</div>
  </div>
</div>
</div>
</body></html>"""



def proposed_article(src: Path, dest: Path) -> Path:
    """Keep the real article body; restyle only the ChannelCast top bar."""
    im = Image.open(src).convert("RGB")
    assert im.size == (1920, 1080)
    # Bar occupies the top 96 px in the screenshot.
    bar_h = 96
    body = im.crop((0, bar_h, 1920, 1080))
    out = Image.new("RGB", (1920, 1080), (5, 5, 7))
    # Ambient wash behind the bar area only
    amb = Image.open(ASSETS / "lumen_ambient.png").convert("RGBA")
    amb_r = amb.resize((420, 420), Image.Resampling.LANCZOS)
    canvas_rgba = Image.new("RGBA", (1920, 1080), (5, 5, 7, 255))
    canvas_rgba.paste(amb_r, (1920 // 2 - 210, int(1080 * 0.30) - 210), amb_r)
    out = canvas_rgba.convert("RGB")
    out.paste(body, (0, bar_h))

    bar = Image.new("RGBA", (1920, 1080), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bar)
    for y in range(bar_h):
        tt = y / max(bar_h - 1, 1)
        r = int(20 + (12 - 20) * tt)
        g = int(18 + (11 - 18) * tt)
        b = int(32 + (17 - 32) * tt)
        bd.line([(0, y), (1919, y)], fill=(r, g, b, 247))
    bd.line([(0, 0), (1919, 0)], fill=(255, 255, 255, 31))
    bd.line([(0, bar_h - 1), (1919, bar_h - 1)], fill=(255, 255, 255, 18))
    out = Image.alpha_composite(out.convert("RGBA"), bar).convert("RGB")
    draw = ImageDraw.Draw(out, "RGBA")

    font_light = ImageFont.truetype(OUTFIT, 36)
    font_reg = ImageFont.truetype(OUTFIT, 36)
    # Focused Back: white pill + glow + 1.05x
    back_text = "Back"
    # Measure
    tw = int(draw.textlength(back_text, font=font_reg))
    pill_w, pill_h = tw + 56, 64
    pill_x, pill_y = 28, (bar_h - pill_h) // 2
    # Glow behind pill
    glow = Image.open(ASSETS / "lumen_glow.png").convert("RGBA")
    spread = 34
    gw, gh = pill_w + spread * 2, pill_h + spread * 2
    glow_r = glow.resize((gw, gh), Image.Resampling.LANCZOS)
    # 1.05 scale
    sw, sh = int(pill_w * 1.05), int(pill_h * 1.05)
    sx = pill_x - (sw - pill_w) // 2
    sy = pill_y - (sh - pill_h) // 2
    out_rgba = out.convert("RGBA")
    out_rgba.paste(glow_r, (sx - spread, sy - spread), glow_r)
    draw = ImageDraw.Draw(out_rgba, "RGBA")
    draw.rounded_rectangle((sx, sy, sx + sw, sy + sh), radius=12, fill=(255, 255, 255, 255))
    # Dark text, vertically centered
    bbox = font_reg.getbbox(back_text)
    th = bbox[3] - bbox[1]
    tx = sx + (sw - tw) // 2
    ty = sy + (sh - th) // 2 - bbox[1]
    draw.text((tx, ty), back_text, font=font_reg, fill=(10, 12, 16, 255))

    # Title (from the screenshot's article)
    title = "Archdiocese of New York agrees to $800 million settlement over sexual abuse claims"
    font_title = ImageFont.truetype(OUTFIT, 36)
    # Truncate to fit
    max_w = 1920 - (sx + sw + 40) - 40
    shown = title
    while draw.textlength(shown + "…", font=font_title) > max_w and len(shown) > 10:
        shown = shown[:-1]
    if shown != title:
        shown = shown.rstrip() + "…"
    draw.text((sx + sw + 28, (bar_h - 36) // 2 - 2), shown, font=font_title, fill=(255, 255, 255, 230))

    out_rgba.convert("RGB").save(dest)
    print(dest)
    return dest


def font(path, size, weight_note=""):
    return ImageFont.truetype(path, size)


def compare_sheet(
    title: str,
    subtitle: str,
    current: Path,
    proposed: Path,
    now_label: str,
    prop_label: str,
    bullets: list[str],
    crop: tuple[int, int, int, int],
    dest: Path,
    crop_proposed: tuple[int, int, int, int] | None = None,
) -> Path:
    W, H = 1920, 1080
    sheet = Image.new("RGB", (W, H), (5, 5, 7))
    amb = Image.open(ASSETS / "lumen_ambient.png").convert("RGBA").resize((420, 420), Image.Resampling.LANCZOS)
    base = Image.new("RGBA", (W, H), (5, 5, 7, 255))
    base.paste(amb, (W // 2 - 210, int(H * 0.30) - 210), amb)
    sheet = base.convert("RGB")
    draw = ImageDraw.Draw(sheet)

    f_title = ImageFont.truetype(OUTFIT, 38)
    f_sub = ImageFont.truetype(OUTFIT, 19)
    f_lab = ImageFont.truetype(OUTFIT, 17)
    f_lab_sm = ImageFont.truetype(OUTFIT, 15)
    f_body = ImageFont.truetype(OUTFIT, 19)
    f_bold = ImageFont.truetype(OUTFIT, 19)

    draw.text((32, 34), title, font=f_title, fill=(255, 255, 255))
    # subtitle after title
    tw = draw.textlength(title, font=f_title)
    draw.text((32 + tw + 20, 48), subtitle, font=f_sub, fill=(255, 255, 255, 140) if False else (180, 180, 180))

    def framed(img: Image.Image, box, radius=12):
        x, y, w, h = box
        thumb = img.resize((w, h), Image.Resampling.LANCZOS)
        mask = Image.new("L", (w, h), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), radius=radius, fill=255)
        sheet.paste(thumb, (x, y), mask)
        ImageDraw.Draw(sheet).rounded_rectangle((x, y, x + w - 1, y + h - 1), radius=radius, outline=(255, 255, 255, 26))

    cur = Image.open(current).convert("RGB")
    prop = Image.open(proposed).convert("RGB")

    draw.text((32, 100), now_label, font=f_lab, fill=(180, 180, 180))
    framed(cur, (32, 126, 920, 518))
    draw.text((968, 100), prop_label, font=f_lab, fill=(201, 167, 255))
    framed(prop, (968, 126, 920, 518))

    # Bullets on the left; 1:1 crops on the right, same band (no overlap).
    max_w = 740
    y = 668
    for line in bullets:
        draw.ellipse((32, y + 8, 40, y + 16), fill=(220, 220, 220))
        words = line.split()
        lines, acc = [], ""
        for w in words:
            trial = (acc + " " + w).strip()
            if draw.textlength(trial, font=f_body) <= max_w:
                acc = trial
            else:
                lines.append(acc)
                acc = w
        if acc:
            lines.append(acc)
        for ln in lines:
            if y > 1048:
                break
            draw.text((54, y), ln, font=f_body, fill=(220, 220, 220))
            y += 26
        y += 10

    crop_w, crop_h = 540, 220

    def crop_panel(img, origin_x, label, color, box):
        cx, cy, cw, ch = box
        draw.text((origin_x, 656), label, font=f_lab_sm, fill=color)
        piece = img.crop((cx, cy, cx + cw, cy + ch))
        panel = Image.new("RGB", (crop_w, crop_h), (5, 5, 7))
        panel.paste(piece.crop((0, 0, min(cw, crop_w), min(ch, crop_h))), (0, 0))
        mask = Image.new("L", (crop_w, crop_h), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, crop_w - 1, crop_h - 1), radius=10, fill=255)
        sheet.paste(panel, (origin_x, 680), mask)
        ImageDraw.Draw(sheet).rounded_rectangle(
            (origin_x, 680, origin_x + crop_w - 1, 680 + crop_h - 1), radius=10, outline=(255, 255, 255, 26)
        )

    crop_panel(cur, 820, "DETAIL 1:1 · NOW", (180, 180, 180), crop)
    crop_panel(prop, 1372, "DETAIL 1:1 · PROPOSED", (201, 167, 255), crop_proposed or crop)

    sheet.save(dest)
    print(dest)
    return dest


def write(path: Path, text: str) -> Path:
    path.write_text(text, encoding="utf-8")
    return path


def main() -> None:
    FULL.mkdir(parents=True, exist_ok=True)
    (HERE).mkdir(parents=True, exist_ok=True)

    cur_main_html = write(HERE / "main-current.html", current_main_html())
    prop_main_html = write(HERE / "main-proposed.html", proposed_main_html())
    cur_wx_html = write(HERE / "weather-current.html", current_weather_html())
    prop_wx_html = write(HERE / "weather-proposed.html", proposed_weather_html())
    cur_wx_sc_html = write(HERE / "weather-current-scrolled.html", current_weather_scrolled_html())
    prop_wx_sc_html = write(HERE / "weather-proposed-scrolled.html", proposed_weather_scrolled_html())

    cur_main = chrome_shot(cur_main_html, FULL / "main-current.png")
    prop_main = chrome_shot(prop_main_html, FULL / "main-proposed.png")
    cur_wx = chrome_shot(cur_wx_html, FULL / "weather-current.png")
    prop_wx = chrome_shot(prop_wx_html, FULL / "weather-proposed.png")
    cur_wx_sc = chrome_shot(cur_wx_sc_html, FULL / "weather-scrolled-current.png")
    prop_wx_sc = chrome_shot(prop_wx_sc_html, FULL / "weather-scrolled-proposed.png")

    # Article: real screenshot as current
    cur_art = FULL / "article-current.png"
    shutil.copyfile(PROOF_READER, cur_art)
    # Ensure RGB 1920x1080
    im = Image.open(cur_art).convert("RGB")
    if im.size != (1920, 1080):
        im = im.resize((1920, 1080), Image.Resampling.LANCZOS)
    im.save(cur_art)
    prop_art = proposed_article(PROOF_READER, FULL / "article-proposed.png")

    compare_sheet(
        title="News / ChannelCast: main screen",
        subtitle="same layout and remote path · Lumen look only",
        current=cur_main,
        proposed=prop_main,
        now_label="NOW · RENDER OF CURRENT TV UI",
        prop_label="PROPOSED · LUMEN MATCH v2 (LARGER TYPE)",
        bullets=[
            "The left column, headline list, Story pane and Open article stay put. First OK still opens the story; a second OK, or Open article, still opens the reader.",
            "The channel list becomes a Lumen glass panel like the guide’s Groups menu. Focus is a white pill at 1.05× with the #9650FF glow; a selected row that is not focused is grey glass. The amber box and the thick colour bar go away.",
            "Refresh stays at the bottom, now a glass row. Type is larger for TV viewing — channels, headlines, the story pane and the clock — still Outfit, with 12 px of edge room for the focus zoom. Lavender is only for live/now.",
        ],
        crop=(600, 130, 540, 220),
        dest=OUT / "01-main-compare.png",
    )

    compare_sheet(
        title="ChannelCast: Weather",
        subtitle="same Now, hourly, 3-day and graphicast stack",
        current=cur_wx,
        proposed=prop_wx,
        now_label="NOW · RENDER OF CURRENT TV UI",
        prop_label="PROPOSED · LUMEN MATCH v2 (LARGER TYPE)",
        bullets=[
            "Weather still replaces the headline list. Now, Hourly, 3-day, a graphicast card and the NWS Melbourne line stay in the same order. Opening a graphicast still uses Open article.",
            "Cards become Lumen glass panels (18 px corners, hairline edge, no blur). The High Surf Advisory stays amber — that colour means a weather alert, not Lumen’s live/now lavender.",
            "Focus on Weather matches the guide’s Groups panel: a white pill, 1.05× and the #9650FF glow. Type is the same larger TV scale as the main screen. Figures are illustrative Cape Canaveral sample data; the graphicast picture is an honest placeholder.",
        ],
        crop=(0, 200, 540, 220),
        dest=OUT / "02-weather-compare.png",
    )

    compare_sheet(
        title="ChannelCast: Weather, scrolled to graphicasts",
        subtitle="same graphicast cards and Open article path · Lumen look only",
        current=cur_wx_sc,
        proposed=prop_wx_sc,
        now_label="NOW · RENDER OF CURRENT TV UI",
        prop_label="PROPOSED · LUMEN MATCH v2 (LARGER TYPE)",
        bullets=[
            "The view is scrolled so a graphicast card is fully on screen and focused. Weather stays selected in the channel list. Opening the card still uses Open article. Title, caption and the NWS Melbourne · ZIP 32920 source line are all visible.",
            "The picture is a sample from the public NWS Melbourne graphicast (Rip Current Risk, fetched 27 Nov 2026), shown with the app’s left-anchored 16:10 cover-crop. It is labelled as a sample, not a live in-app screenshot.",
            "Proposed focus is a 3 px white ring and the #9650FF glow. The 1.05× zoom is skipped on this tall card so the graphic, title, caption and source stay fully on screen. Type is the same larger TV scale as the other v2 sheets. Current focus is the amber ring.",
        ],
        crop=(648, 836, 540, 220),
        dest=OUT / "02b-weather-scrolled-compare.png",
        crop_proposed=(572, 840, 540, 220),
    )

    compare_sheet(
        title="ChannelCast: in-app article reader",
        subtitle="publisher page unchanged · only the ChannelCast bar is restyled",
        current=cur_art,
        proposed=prop_art,
        now_label="NOW · REAL TV SCREENSHOT",
        prop_label="PROPOSED · LUMEN MATCH v2 (LARGER TYPE)",
        bullets=[
            "Back still sits in the top bar and still leaves the reader. The article itself is the publisher’s page in the WebView, so its type and layout do not change.",
            "The slate Material bar becomes a Lumen glass bar. Focused Back is a white pill at 1.05× with the #9650FF glow. Back and the bar title use the same larger TV type as the main screen.",
            "The current side is a real 1920×1080 TV screenshot (proof/cc_reader_bbc.png). The proposed side keeps that article body and only replaces the ChannelCast chrome. Many stories will still look like the publisher’s page unless they fall back to ChannelCast’s plain summary view.",
        ],
        crop=(0, 0, 540, 220),
        dest=OUT / "03-article-reader-compare.png",
    )


if __name__ == "__main__":
    main()

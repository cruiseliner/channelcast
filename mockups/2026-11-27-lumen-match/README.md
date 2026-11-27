# News / ChannelCast: Lumen look (2026-11-27)

Mockups only. No ChannelCast, TV Home Next or OpenTV code was changed, and nothing was installed on the TV.

## Where News and ChannelCast live

They are the same app. The TV Home Next **News** pill opens ChannelCast (`com.cruiseliner.channelcast.tv.debug`, `channelcast://open`). There is no separate News app in TV Home Next or in the OpenTV Lumen fork. OpenTV only has news *channels* in the guide playlist.

The screens below are the ChannelCast Android TV UI (the thing Adam sees when he presses News).

## Sheets

Each compare sheet is 1920×1080, current on the left and proposed on the right. These files are **v2** (larger type for TV viewing). Full-size 1920×1080 screens are in `full/`. Render with `python3 src/render_lumen_match.py` (needs google-chrome).

| # | Sheet | Full-size | Current side | What changes |
|---|---|---|---|---|
| 1 | `01-main-compare.png` | `full/main-*.png` | Render of the current TV layout in `ChannelCastScreen` (v0.1.23) | Three panes stay: channels, headlines, Story / Open article. The channel list becomes a Lumen glass panel like the guide’s Groups menu. Focus is a white pill at 1.05× with the #9650FF glow; a selected row that is not focused is grey glass. The amber box and the thick colour bar go away. Refresh stays at the bottom as a glass row. Outfit type, black canvas, quiet violet wash, clock at the top right, 12 px edge room. |
| 2 | `02-weather-compare.png` | `full/weather-*.png` | Render of the current Weather tab (`WeatherDashboardContent`, TV density) | Weather still replaces the headline list. Now, Hourly, 3-day, a graphicast card and the NWS Melbourne line stay in the same order. Cards become Lumen glass. The High Surf Advisory stays amber (a weather alert, not Lumen’s live/now lavender). Focus on Weather matches the Groups panel. The graphicast picture on this un-scrolled sheet is still a labelled placeholder so the title stays on screen. |
| 2b | `02b-weather-scrolled-compare.png` | `full/weather-scrolled-*.png` | Render of the current Weather tab, scrolled so a graphicast card is fully visible and focused | Same stack and Open article path. The graphic is a sample from the public NWS Melbourne graphicast (Rip Current Risk, fetched 27 Nov 2026), left-anchored 16:10 cover-crop as the app does, labelled as a sample. Title, caption and the NWS Melbourne · ZIP 32920 source line are all on screen. Proposed focus is a 3 px white ring and the #9650FF glow; the 1.05× zoom is skipped on this tall card so nothing is clipped. Current focus is the amber ring. Weather stays selected in the channel list. |
| 3 | `03-article-reader-compare.png` | `full/article-*.png` | **Real** 1920×1080 TV screenshot (`proof/cc_reader_bbc.png`). The reader chrome still matches `ArticleActivity`. | Back still leaves the reader. Only the ChannelCast top bar is restyled (Lumen glass, focused Back as a white pill with the #9650FF glow). The article body is the publisher’s WebView page and is not redrawn. |

Headline and weather copy on the renders is illustrative (Cape Canaveral sample weather, ZIP 32920) so both sides can be compared fairly. It is not a live pull of the Now/Hourly/3-day figures. Sheet 02 uses a labelled graphicast placeholder so the title stays on the un-scrolled view. Sheet 02b uses a real public NWS Melbourne graphicast image (Rip Current Risk, https://www.weather.gov/images/mlb/graphicast/4.png, fetched 27 Nov 2026), cropped left-anchored to 16:10 as `HazardGraphicCard` does, and labelled as a sample — not a live in-app screenshot. Climate and Forecast items from that feed are omitted, matching the app filter. Older ChannelCast TV shots in `proof/` were not used as the current main/Weather sides: they predate the Weather dashboard, Local, Space Coast, display-name-only channels, amber focus, and story summaries.


## v2 type scale (27 Nov, after Adam asked for a larger font)

The proposed (right-hand) side is v2. Hierarchy, glass, glow and 12 px edge room are unchanged. Headline list summaries are clamped to two lines so the larger type still fits without clipping. On sheet 02 the graphicast caption is omitted so the title stays on the un-scrolled view; sheet 02b shows the title, caption and source. Current (left-hand) sides keep the Material type scale.

Sizes are CSS pixels on the 1920×1080 proposed screens:

| Role | v1 | v2 |
|---|---|---|
| App name (ChannelCast) | 40 | 56 |
| Screen title (Top Stories / Weather) | 40 | 52 |
| Clock time | 40 | 48 |
| Status line, clock date | 19 | 26 / 24 |
| Section labels (CHANNELS, STORY, HOURLY, 3-DAY) | 17 | 22 |
| Channel names, Refresh | 22 | 32 |
| Headline title | 22 | 32 |
| Headline source / time | 17 | 22 |
| Headline summary | 19 | 26 |
| Story title | 36 | 52 |
| Story source / time | 19 | 26 |
| Story body | 22 | 32 |
| Open article | 22 | 30 |
| Weather alert, location, wind | 19 | 26 |
| Temperature | 72 | 88 |
| Condition | 22 | 30 |
| Hourly time | 17 | 22 |
| Hourly and 3-day temperatures, day name | 22 | 28 |
| 3-day condition | 19 | 24 |
| Graphicast title | 22 | 28 |
| Graphicast caption, source line | 17 | 22 |
| Reader Back and bar title | 28 | 36 |

## What stays the same (function and navigation)

- Channel order: Top Stories, Weather, Local, Space Coast, Markets, Tech, Entertainment, Pro Wrestling, Watchman.
- Default landing on Top Stories. Refresh still forces a fetch.
- First OK on a headline still opens the Story pane; a second OK, or Open article, still opens the in-app reader. Back still leaves the reader.
- Weather still swaps the headline list for the dashboard. Opening a graphicast still uses the same Open article path.
- Markets quotes, when that tab is open, are unchanged in these mockups (not shown). No new buttons, search, photos on the TV list, or new panes.

## Reference lock

Primary direction is the OpenTV Lumen tokens already on the TV (`LumenTheme` in the lumen.4 fork), not a new brand.

- Preserve: black canvas `#050507` and static `#262238` wash at 0.42; white = where the remote is (white pill or 3 px white ring, 1.05×, dark text); grey glass = selected; `#9650FF` glow at ~60%, 34 px outer radius; glass panels (hairline edge, 18 px corners, no blur); Outfit Light for titles, Regular otherwise; 6 dp / 12 px edge room; Groups-style left panel.
- Lavender `#C9A7FF` stays live/now only. It is not used on Refresh, Open article, STORY, or selected channels.
- Amber stays on weather alerts. Green/red stay on market quotes if that tab is restyled later.
- Refero live styles were unavailable (subscription inactive). Direction is locked to Lumen plus the craft floor (no decorative blur, no thick colour bars, no emoji as the weather icon system — simple stroke icons stand in for NWS PNGs on these mockups).

## Risks to function

- The 1.05× focus zoom and the glow need the 12 px edge room, or a focused row at the screen edge can be clipped. The guide already uses this margin for the same reason.
- The Story pane still appears and disappears when a headline is selected, so the headline column still changes width. That behaviour is unchanged.
- The in-app reader will never look fully Lumen for most stories, because the body is the publisher’s own page in the WebView. Only ChannelCast’s chrome (and the plain-summary fallback) can pick up the look.
- Glass and glow on the TCL must stay static (no blur, no animated gradients), the same GPU budget as the guide.
- Weather and graphicast cards must remain focusable and still open the article path. The Markets ticker, when shown, must remain unfocusable.
- Stretching headline rows to fill the screen the way the guide fills its grid would show fewer stories, so these mockups keep a dense readable list.

Nothing in this folder should go on the TV until Adam approves a build.

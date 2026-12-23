<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png" width="120" alt="白い熊 文字 icon" />

# 白い熊 文字

**A browser of every Unicode character for Android, in black and yellow — with a search that finds things.**

“left arrow” finds LEFTWARDS ARROW. So do “tick”, “nbsp”, “やじるし” and `/^LATIN .* WITH CARON$/`.

**📥 Latest release: [`0.1.3+001`](https://github.com/ShiroiKuma0/shiroikuma-moji/releases/latest)** — [all releases »](https://github.com/ShiroiKuma0/shiroikuma-moji/releases)

</div>

---

It was written to replace two character maps whose search is a plain match on the formal name,
whose grid does not zoom and which show nothing of how characters relate. This is not a fork of
them or of anything else: the app is written from scratch, in Kotlin and Compose. It carries
its own data — Unicode 18.0 and CLDR 49 — so it does not depend on what the system knows.

## 🔎 A search that finds things

- **Words in any order**, whole words before word starts before parts of words, and a fuzzy
  match when little is found. Names, aliases, keywords, cross-references and a hand-kept list
  of synonyms are all searched.
- **Regular expressions** over the names, between slashes or with the `.*` chip.
- **Direct hits**: `U+2190`, `0x2190`, a pasted character or text, an HTML entity, a LaTeX name.
- **Filters**: `block:`, `script:`, `cat:`, `age:`, `font:`, and `han:` for readings.
- **In Japanese and Czech too**: Japanese names, readings and keywords; Czech names of all blocks.
- **Earlier searches** are at hand as soon as the search field is entered.

## 🔠 The grid

All 172,873 assigned characters in one grid, block after block. **Pinch to zoom**: the
characters grow and shrink under the fingers and the columns follow. A scroll handle names the
block it passes; an index lists blocks, scripts, categories and Unicode versions. Unassigned
code points can be shown. Characters are collected into a strip to copy several at once.

## 🔬 A character’s page

The glyph, large and zoomable, with metric lines; names and notes; every property; the
notations (UTF-8, UTF-16, HTML, CSS, escapes, LaTeX), each copied by a tap; the same character
in every font of the system and in imported ones, and which font really draws it; related
characters; **look-alikes**, with the two glyphs laid over each other; readings, meaning,
strokes and radical for Han.

## 🧰 And more

- **Inspect a text** — shared from another app or chosen in its selection menu — character by
  character: what is invisible, what turns the direction, what only looks like a Latin letter,
  mixed scripts, the four normalisation forms.
- **Find by drawing**: draw a shape, and the characters nearest to it are listed.
- **Emoji and sequences** taken apart into their parts.
- **Han lookup** by radical and strokes, or by reading.
- **Font coverage**: what a font covers, block by block.
- **Favourites and collections**, and a home-screen widget of the favourites.
- A character without a glyph in any system font is drawn from the bundled GNU Unifont, dimmer,
  so that a fallback is visibly one.
- No network permission.

## Licences

The app is under GPL-3.0-or-later. It contains data of the Unicode Consortium (Unicode-3.0) and
GNU Unifont (OFL-1.1); see [`licenses/`](licenses/).

## Building

```
git clone https://github.com/ShiroiKuma0/shiroikuma-moji
cd shiroikuma-moji
./gradlew assembleDebug
```

JDK 21. The packed Unicode data is in the repository; `tools/unicode/fetch.sh` and
`tools/unicode/build.py` make it anew from the sources.

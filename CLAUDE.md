# 白い熊 文字 (shiroikuma-moji)

An OWN project, not a fork: a browser of all Unicode characters whose centre is a search that
finds things (“left arrow” finds LEFTWARDS ARROW). Address 白い熊 as **白い熊**.

- App ID and namespace `shiroikuma.moji`; Kotlin and Compose, one `:app` module; GPL-3.0-or-later.
- Branch `main` only, no upstream. Own numbering (`APP_VERSION` + `BUILD_NUMBER` in
  `gradle.properties`): the **own-versioning** skill comes before every build.
- Languages: English, Japanese and Czech, all complete. The app's own strings are written in
  ONE table, `tools/strings.py`, which rewrites the tail of the three `strings.xml` — add a
  string there, never in one file alone.
- Plan: `~/.claude/plans/serialized-wobbling-tiger-of-522e7003-bdd1-4900-bc58-b6e4c51d006e.md`
  (its section 8 lists the later builds: text inspector, emoji sequences, collections, …).

## Build

`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew buildFork < /dev/null` — the signed
release APK to `~/tmp/shiroikuma-moji_<APP_VERSION>+<NNN>_arm64-v8a.apk`; it raises
`BUILD_NUMBER` and `FORK_VERSION_CODE`. Unit tests: `./gradlew testDebugUnitTest`.

## The data

- `tools/unicode/fetch.sh` fetches the pinned sources (Unicode 18.0.0, CLDR 49) into the
  gitignored `.scratch/ucd/`; `tools/unicode/build.py` packs them into
  `app/src/main/assets/unicode/` (`core.bin`, `index.bin`, `han.bin`), which ARE committed.
  A new Unicode version: raise the pins, fetch, build, run the tests.
- The packs are stored uncompressed and memory-mapped (`data/Pack.kt`). A character is addressed
  by its code point or by its ORDINAL — its place among the assigned characters — which is what
  the grid and the search count in.
- `tools/unicode/synonyms.tsv`, `synonyms_ja.tsv` and `yomi.tsv` are hand-kept: a word that
  should find a character and does not is added there, with a line in
  `app/src/test/resources/search-golden.tsv`.

## Where things live

- `data/` the packs (`Ucd`, `Han`, `Fold`); `search/` the word index and the ranking — pure
  Kotlin, tested on the JVM (`SearchTest`).
- `font/Cmap.kt` reads which characters a font file has; `font/Fonts.kt` the bundled, imported
  and system fonts. `Paint.hasGlyph` asks the whole fallback chain, so coverage of ONE font is
  always read from its `cmap`.
- `Moji.kt` loads the data on a thread of its own; `Store.kt` is the app's own state (prefs
  `shiroikuma_moji`, carried by the backup).
- `ui/Glyphs.kt` decides how a character is drawn (system font, Unifont in the dimmer fallback
  role, a dashed box with a short name for shapeless characters) — main thread only.
  `ui/GlyphGrid.kt` is the grid: one Canvas per row, the pinch changes the cell size and the
  columns follow. `ui/Nav.kt` is the stack of screens; `MainActivity` hosts them.
- `ui/InspectScreen.kt` takes a text apart; `draw/Shapes.kt` matches a drawing against 16 × 16
  signatures of the characters, made once and kept in the cache directory; `MojiWidget.kt` is
  the favourites widget (its layouts carry no colour — roles are set in code).
- Other apps reach the app by `ACTION_SEND` / `ACTION_PROCESS_TEXT` (text → inspector) and by
  `shiroikuma.moji.action.SHOW` with the extra `codePoint` (int) or `text` (kxkb's character card).
- Czech block names are made by `tools/unicode/blocks_cs.py` (rules + a hand table).
- `sk/` and `diag/` are the black-yellow UI layer and the diagnostics, ported from
  `shiroikuma-matrix` on 2026-12-14. The app has no settings screen of its own: its options are
  in the grid's ⋮ menu and in the “Characters” section of the UI page.
- The look follows the **black-yellow-theme** skill in full. The icon is the four cells 文 A ← あ
  (白い熊, 2026-12-14); its generator is
  `.scratch/icon/icon.py`.

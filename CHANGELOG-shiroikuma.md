# Changelog — 白い熊 文字

## 0.1.3+001 — 2026-12-23

### 白い熊 文字

- **The house tab bar** in “Find an ideograph” (by radical, by reading) and in “Blocks, scripts,
  categories” (blocks, scripts, categories, versions, each with its icon and its count): one line
  that wraps the tab in front, round shoulders, nothing filled. Its colours and measures are in
  “Bars” on the UI page.
- **The count in the field** on the other screens that narrow a list: “found / all” in “Find an
  ideograph” by reading, in “Blocks, scripts, categories” and in “Emoji and sequences”, where it
  leaves the title.
- “Find an ideograph” by radical: the count stands beside the radical, and the chips of the
  further strokes carry their counts in the filter look; a tap on the chosen one goes back to all.

## 0.1.3+000 — 2026-12-23

- **The filter look on the main search** (the black-yellow theme, “Filters”). The search field
  shows how many were found of how many characters there are, and its ✕ clears the words and
  every filter. Under it a share bar shows how what was found falls into letters, marks,
  numbers, punctuation, symbols and the rest; a tap on a part shows that kind alone.
- The filter row shows what is on as tokens with ✕ — or the pinned filters (Emoji, Han, Latin,
  Symbols at first) — then the history, the collecting switch and the fold button with the
  number of things that are on.
- The fold-under, open until it is folded, one line per group or every chip (“All” / “Less”):
  State, Script (every script, with counts), Is (emoji, mirrored, space, invisible, ideograph),
  Version, Font (the bundled and the imported fonts) and Sort by (nearest first, code point,
  name). Chips and lines are rearranged by holding and dragging; a chip carried up into the row
  is pinned. With no words in the field, a filter turns the grid into what it finds.
- A filter typed into the search (`bidi:AN`) works as before and stands in the row as a token.
- The UI page has a section “Filters” with the colours and measures, and “Reset the order of
  the filters” in Maintenance; order and pins travel in the export.

## 0.1.2+000 — 2026-12-23

- **Backup by the sister apps** (the sister-app contract, version 2): 白い熊 応用管理 can back
  the app up with its data and restore it, and the backup batch of 白い熊 自由作業盤 can write
  its backup. A provider at `shiroikuma.moji.automation` (describe, export, import, cancel)
  moves the archive through a file descriptor for a caller whose package name, uid and signing
  certificate are checked; the actions `EXPORT_STATE`, `LIST_CATEGORIES` and `CANCEL_EXPORT`
  serve the batch. The manifest declares the contract, so 応用管理 knows the app as a sister app.
- In “Export / Import” on the UI page: “Automation export” (on), “Use authorization token?”
  (off), the token while it is asked for, and “All files access”, which the batch needs to
  write into its own directory.
- New permissions: all files access (granted only by hand), foreground service, wake lock.

## 0.1.1+000 — 2026-12-23

- **The block in its groups**: on the page of a character, “Group” and “Block” open the block
  as a grid cut into the groups of the names list, each under its subheading with its range,
  the character marked. “Group” lands on the heading of the group, “Block” on the character;
  Back returns to the page.
- **More rows lead somewhere**: “Direction”, “East Asian width”, “Combining class”, “Numeric”,
  “Mirrored” and “Emoji” list the characters that share the value; for an ideograph, “Strokes”
  and “Grade” do. “Also in scripts” and “Keywords” are rows of small pills, one for every
  script and keyword.
- **New search filters**: `bidi:`, `eaw:`, `ccc:`, `num:`, `strokes:` and `grade:`.
- A long press copies the value of every row of the page, also of one that leads somewhere.

## 0.1.0+003 — 2026-12-14

- Fixed: the pills of the earlier searches showed their icon only, without the words.

## 0.1.0+002 — 2026-12-14

- The earlier searches are offered as a row of pills as soon as the search field is entered; a
  tap searches again. A search is remembered once its results were looked at, not only when one
  of them was opened.

## 0.1.0+001 — 2026-12-14

- Fixed: the pinch stopped at the first change of the number of columns. The size now follows
  the fingers through the whole gesture.

## 0.1.0+000 — 2026-12-14

- **Inspect a text**: a text typed, pasted, shared from another app or chosen in its selection
  menu is taken apart grapheme by grapheme and character by character; what cannot be seen,
  what turns the direction and what only looks like a Latin letter is marked, mixed scripts are
  warned of, and the four normalisation forms are compared.
- **Emoji and sequences**: the named sequences as a list; a tap takes one apart.
- **Collections**: named lists of characters beside the favourites — made, renamed, deleted,
  filled from a pasted text, copied and shared as text.
- **Find by drawing**: draw a character, and those of the nearest shape are listed.
- **A home-screen widget** of the favourite characters; a tap copies one.
- **Another app can show a character here**: the action `shiroikuma.moji.action.SHOW` with the
  extra `codePoint` or `text`.
- The grid can show the unassigned code points of every block.
- Czech names of all blocks.
- The history also keeps what was searched for.
- The `.*` chip, the metric lines chip and the font chips say what they do on a long press.
- The bundled fonts are compressed in the package: the APK shrinks by about 9 MB.

## 0.0.0+003 — 2026-12-14

- The rows of a character's page carry an icon: orange where a tap copies the value, yellow
  where it leads somewhere.

## 0.0.0+002 — 2026-12-14

- The rows of the index, of the font coverage and of the font picker carry an icon in the
  colour of their kind.
- The “Characters” section of the UI page is a base section and has a preview.

## 0.0.0+001 — 2026-12-14

- The pinch zoom of the grid is continuous: a cell is exactly as large as the fingers make it,
  and the columns change when one more fits or one fits no longer.
- A long press on the ⋮ button opens the UI page.
- A long press on any other icon button says what it does.
- Collecting: a switch under the search; while it is on, a tap on a character adds it to the
  strip instead of opening its page.
- A button for the recently viewed characters under the search.

## 0.0.0+000 — 2026-12-14

An own project, written from scratch; there is no upstream. Unicode 18.0.0, CLDR 49.

- **Search that finds things.** Every word has to be found, in any order, as a whole word, the
  beginning of one or a part of one; a misspelt word finds what is spelt nearly so. Names,
  aliases, keywords in English, Japanese and Czech, HTML and LaTeX names, hand-kept synonyms and
  the meanings of ideographs are searched. Regular expressions between slashes or by a switch.
  A pasted character or a code point in any notation. Filters `block:`, `script:`, `cat:`,
  `age:`, `font:`, `han:` and `is:`.
- **The grid** of all 172,873 characters in their blocks. Two fingers change the size of the
  cells and the characters flow anew; a handle at the edge runs through everything.
- **The page of a character**: the glyph large, with the lines of the font; names; properties;
  every notation, copied by a tap; the glyph in other fonts and the system fonts that have it;
  related characters; look-alikes laid over each other in two colours; readings, meaning and
  variants of an ideograph.
- Blocks, scripts, categories and versions as an index. Favourites, recently viewed, and a
  strip that collects characters to copy.
- **Font coverage**: what a font has of every block, and two fonts compared.
- **Find an ideograph** by radical and strokes, or by reading.
- GNU Unifont draws what no system font has, in a dimmer colour.
- The black-yellow look with its UI page; English, Japanese and Czech.

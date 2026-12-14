#!/bin/sh
# Fetches the sources of the character data into .scratch/ucd (gitignored). The versions are pinned
# here: change them, run this, then build.py, and say so in the changelog.
set -eu
UNICODE=18.0.0
CLDR=release-49
dir="$(cd "$(dirname "$0")/../.." && pwd)/.scratch/ucd"
mkdir -p "$dir" && cd "$dir"
get() { [ -s "$2" ] || curl -fsSL --retry 3 -o "$2" "$1"; }
ucd=https://www.unicode.org/Public/$UNICODE/ucd
for f in UnicodeData NameAliases NamesList Index Blocks Scripts ScriptExtensions DerivedAge PropList \
         EastAsianWidth StandardizedVariants NamedSequences CJKRadicals PropertyValueAliases; do
  get "$ucd/$f.txt" "$f.txt"
done
get "$ucd/emoji/emoji-data.txt" emoji-data.txt
get "$ucd/emoji/emoji-variation-sequences.txt" emoji-variation-sequences.txt
get "$ucd/Unihan.zip" Unihan.zip
[ -s Unihan_Readings.txt ] || unzip -oq Unihan.zip
get "https://www.unicode.org/Public/$UNICODE/emoji/emoji-test.txt" emoji-test.txt
get "https://www.unicode.org/Public/$UNICODE/security/confusables.txt" confusables.txt
get "https://www.unicode.org/Public/$UNICODE/security/intentional.txt" intentional.txt
cldr=https://raw.githubusercontent.com/unicode-org/cldr/$CLDR/common
for l in en en_001 ja cs; do
  get "$cldr/annotations/$l.xml" "annotations_$l.xml"
  get "$cldr/annotationsDerived/$l.xml" "derived_$l.xml"
done
get "$cldr/main/ja.xml" main_ja.xml
get "$cldr/main/en.xml" main_en.xml
get "$cldr/main/cs.xml" main_cs.xml
get https://html.spec.whatwg.org/entities.json entities.json
get https://raw.githubusercontent.com/JuliaLang/julia/master/stdlib/REPL/src/latex_symbols.jl latex_symbols.jl
# The names kxkb's generator expects.
for p in "annotations_ja.xml ja.xml" "derived_ja.xml ja_derived.xml"; do set -- $p; cp -f "$1" "$2"; done
ls -la

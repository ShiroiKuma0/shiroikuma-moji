#!/usr/bin/env python3
"""Builds the character data of 白い熊 文字 from the Unicode Character Database, Unihan, CLDR and a few
lists of names people type.

    tools/unicode/fetch.sh                       fetches the pinned sources into .scratch/ucd
    python3 tools/unicode/build.py               writes app/src/main/assets/unicode/{core,index,han}.bin

A pack is "MOJI", a version, a count, then a table of sections (four-letter tag, offset, length) and
the sections themselves, little-endian. What each section holds is said where it is written, and read
again in app/src/main/java/shiroikuma/moji/data/. A character is known by its ORDINAL: its place among
all assigned characters in code point order (surrogates and private use left out).
"""
import json
import re
import struct
import subprocess
import sys
import unicodedata
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
SRC = ROOT / ".scratch/ucd"
OUT = ROOT / "app/src/main/assets/unicode"
HERE = Path(__file__).resolve().parent
UNICODE, CLDR = "18.0.0", "49"
FORMAT = 1


def lines(name):
    for line in (SRC / name).read_text(encoding="utf8").splitlines():
        line = line.split("#", 1)[0].strip()
        if line:
            yield [f.strip() for f in line.split(";")]


def span(text):
    a, _, b = text.partition("..")
    return int(a, 16), int(b or a, 16)


def pack(path, sections):
    head = 12 + 12 * len(sections)
    table, body, at = b"", b"", head
    for tag, data in sections:
        pad = (-at) % 4
        body += b"\0" * pad
        at += pad
        table += struct.pack("<4sII", tag.encode().ljust(4), at, len(data))
        body += data
        at += len(data)
    path.write_bytes(b"MOJI" + struct.pack("<II", FORMAT, len(sections)) + table + body)
    print(f"{path.name}: {at / 1048576:.2f} MB, " + ", ".join(f"{t.strip()} {len(d) // 1024}k" for t, d in sections))


def u32s(values):
    return struct.pack(f"<{len(values)}I", *values)


def blob(texts):
    """Offsets (one more than there are texts) and the texts themselves, UTF-8, end to end."""
    offsets, data = [0], bytearray()
    for t in texts:
        data += t.encode("utf8")
        offsets.append(len(data))
    return u32s(offsets), bytes(data)


def text(rows):
    return "\n".join("\t".join(str(c) for c in r) for r in rows).encode("utf8")


def fold(s):
    """As Fold.kt does it: lower case, marks taken off, so that a word is found however it is written."""
    s = unicodedata.normalize("NFD", s.lower())
    return "".join(c for c in s if unicodedata.category(c) != "Mn").replace("ł", "l").replace("đ", "d").replace("ø", "o").replace("ß", "ss")


WORD = re.compile(r"[0-9a-zà-￿]+")
STOP = set("a an and are as at be by for from in is it of on or the to with not also e.g i.e etc used use see".split())


def tokens(s):
    return WORD.findall(fold(s))


# ------------------------------------------------------------------------------------------------ UnicodeData
GC = "Lu Ll Lt Lm Lo Mn Mc Me Nd Nl No Pc Pd Ps Pe Pi Pf Po Sm Sc Sk So Zs Zl Zp Cc Cf Cs Co Cn".split()
BIDI = "L R AL EN ES ET AN CS NSM BN B S WS ON LRE LRO RLE RLO PDF LRI RLI FSI PDI".split()
EAW = "N Na H W F A".split()
ALGO = {"CJK Ideograph": "CJK UNIFIED IDEOGRAPH-", "Tangut Ideograph": "TANGUT IDEOGRAPH-", "Jurchen Character": "JURCHEN CHARACTER-",
        "Seal Character": "SEAL CHARACTER-", "Hangul Syllable": "HANGUL SYLLABLE "}

name, gc, ccc, bidi, decomp, numeric, mirrored, case = {}, {}, {}, {}, {}, {}, set(), {}
ranges = []  # (first, last, prefix) of the names made by rule
first = None
for f in lines("UnicodeData.txt"):
    cp = int(f[0], 16)
    if f[1].endswith(", First>"):
        first = cp
        continue
    if f[1].endswith(", Last>"):
        kind = f[1][1:-7]
        if f[2] in ("Cs", "Co"):
            continue
        prefix = next(v for k, v in ALGO.items() if kind.startswith(k))
        ranges.append((first, cp, prefix))
        for c in range(first, cp + 1):
            gc[c], ccc[c], bidi[c] = f[2], int(f[3]), f[4]
        continue
    name[cp], gc[cp], ccc[cp], bidi[cp] = f[1], f[2], int(f[3]), f[4]
    if f[5]:
        parts = f[5].split()
        tag = parts[0][1:-1] if parts[0].startswith("<") else ""
        decomp[cp] = (tag, [int(p, 16) for p in parts if not p.startswith("<")])
    if f[8]:
        numeric[cp] = f[8]
    if f[9] == "Y":
        mirrored.add(cp)
    if f[12] or f[13] or f[14]:
        case[cp] = (f[12], f[13], f[14])

chars = sorted(gc)
ordinal = {cp: i for i, cp in enumerate(chars)}
N = len(chars)
runs = []
for cp in chars:
    if runs and runs[-1][1] == cp - 1:
        runs[-1][1] = cp
    else:
        runs.append([cp, cp])
print(f"{N} characters in {len(runs)} runs, {len(name)} names written out, {len(ranges)} ranges named by rule")


def per_char(file, default, index, column=1):
    out = bytearray([default]) * N
    for f in lines(file):
        a, b = span(f[0])
        v = index(f[column])
        for cp in range(a, b + 1):
            i = ordinal.get(cp)
            if i is not None:
                out[i] = v
    return out


# ------------------------------------------------------------------------------------------------ properties
script_code = {f[2]: f[1] for f in lines("PropertyValueAliases.txt") if f[0] == "sc"}
script_long = {v: k for k, v in script_code.items()}
scripts = ["Zzzz"] + sorted(c for c in script_code.values() if c != "Zzzz")
sc = per_char("Scripts.txt", 0, lambda long: scripts.index(script_code[long]))
ages = sorted({f[1] for f in lines("DerivedAge.txt")}, key=lambda v: [int(p) for p in v.split(".")])
age = per_char("DerivedAge.txt", 0, ages.index)
eaw = per_char("EastAsianWidth.txt", 0, EAW.index)
flags = bytearray(N)
FLAG = {"Emoji": 1, "Emoji_Presentation": 2, "White_Space": 4, "Variation_Selector": 16, "Default_Ignorable_Code_Point": 32,
        "Extended_Pictographic": 64, "Ideographic": 128}
for file in ("emoji-data.txt", "PropList.txt"):
    for f in lines(file):
        bit = FLAG.get(f[1])
        if bit:
            a, b = span(f[0])
            for cp in range(a, b + 1):
                if cp in ordinal:
                    flags[ordinal[cp]] |= bit
for cp in mirrored:
    flags[ordinal[cp]] |= 8
scx = {}
for f in lines("ScriptExtensions.txt"):
    a, b = span(f[0])
    for cp in range(a, b + 1):
        scx[cp] = f[1]


def cldr_names(file, element):
    found = {}
    body = (SRC / file).read_text(encoding="utf8")
    for m in re.finditer(rf'<{element} type="([A-Za-z0-9_]+)"(?: alt="[^"]*")?>([^<]*)</{element}>', body):
        found.setdefault(m.group(1), m.group(2))
    return found


script_names = {l: cldr_names(f"main_{l}.xml", "script") for l in ("en", "ja", "cs")}
script_rows = [(c, script_long[c].replace("_", " "), script_names["ja"].get(c, ""), script_names["cs"].get(c, "")) for c in scripts]

# ------------------------------------------------------------------------------------------------ Japanese tables (kxkb's generator)
JA = SRC / "ja"
JA.mkdir(exist_ok=True)
subprocess.run([sys.executable, str(HERE / "names_ja.py"), str(SRC), str(JA)], check=True, stdout=subprocess.DEVNULL)
blocks_ja = {}
for row in (JA / "blocks_ja.tsv").read_text(encoding="utf8").splitlines():
    key, _, ja = row.split("\t")
    blocks_ja[key] = ja
import blocks_cs  # noqa: E402
scripts_cs = {blocks_cs.key(script_long[c]): script_names["cs"].get(c, "") for c in scripts}
blocks = []
for f in lines("Blocks.txt"):
    a, b = span(f[0])
    if any(a <= cp <= b for cp in (0xD800, 0xDC00, 0xDB80, 0xE000, 0xF0000, 0x100000)):
        continue
    blocks.append((a, b, f[1], blocks_ja.get(re.sub(r"[^a-z0-9]", "", f[1].lower()), ""), blocks_cs.czech(f[1], scripts_cs)))
print("blocks without a Czech name:", [b[2] for b in blocks if not b[4]])
name_ja = {}
for row in (JA / "names_ja.tsv").read_text(encoding="utf8").splitlines():
    t, _, n = row.partition("\t")
    if len(t) == 1:
        name_ja[ord(t)] = n
kana = {}
for row in (JA / "kanji_ja.tsv").read_text(encoding="utf8").splitlines():
    h, _, r = row.partition("\t")
    kana[int(h, 16)] = r
lookalike = {}
for row in (JA / "lookalikes.tsv").read_text(encoding="utf8").splitlines():
    group = [int(h, 16) for h in row.split()]
    for cp in group:
        lookalike[cp] = [c for c in group if c != cp]

# ------------------------------------------------------------------------------------------------ what is told of a character
# One record per kind: a byte for the kind, two for the length, then the text.
(D_FORMAL, D_ALIAS, D_NOTE, D_XREF, D_DECOMP, D_JA, D_KW_EN, D_KW_JA, D_KW_CS, D_NAME_EN, D_NAME_CS, D_ENTITY, D_LATEX, D_NUMERIC, D_CASE,
 D_LOOKALIKE, D_COMPOSES, D_VARIANT, D_SUBHEAD, D_INDEX, D_SYNONYM, D_SCX) = range(1, 23)
detail = defaultdict(list)
# What a character is found by: word -> the best field it was seen in.
(F_NAME, F_ALIAS, F_KEYWORD, F_SYNONYM, F_HAN, F_FAINT, F_HAN_MINOR) = range(7)
F_RELATED = F_NOTE = F_FAINT
# LEFTWARDS is also found as LEFT, as a whole word: the names of the standard are not how people ask.
STEM = re.compile(r"^(left|right|up|down|north|south|east|west|back|for|in|out|side)wards$")
found = defaultdict(dict)


def tell(cp, kind, value):
    if cp in ordinal and value:
        detail[cp].append((kind, value))


def index(cp, field, words, stop=False):
    if cp not in ordinal:
        return
    mine = found[cp]
    for w in words:
        if stop and (w in STOP or len(w) < 2):
            continue
        if mine.get(w, 9) > field:
            mine[w] = field
        m = STEM.match(w)
        if m and mine.get(m.group(1), 9) > field:
            mine[m.group(1)] = field


ntok = bytearray(N)
for cp, n in name.items():
    own = f"{cp:04x}"
    words = [w for w in tokens(n) if w != own]
    index(cp, F_NAME, words)
    ntok[ordinal[cp]] = min(len(words), 255)
for a, b, prefix in ranges:
    for cp in range(a, b + 1):
        ntok[ordinal[cp]] = 3

for f in lines("NameAliases.txt"):
    cp = int(f[0], 16)
    tell(cp, D_FORMAL, f"{f[1]}\t{f[2]}")
    index(cp, F_NAME if f[2] in ("correction", "control") else F_ALIAS, tokens(f[1]))

xref = defaultdict(list)
cp, subhead = None, ""
for raw in (SRC / "NamesList.txt").read_text(encoding="utf8").splitlines():
    if raw.startswith("@"):
        m = re.match(r"@\t\t(.+)", raw)
        if m:
            subhead = m.group(1)
        elif raw.startswith("@@\t"):
            subhead = ""
        continue
    m = re.match(r"([0-9A-F]{4,6})\t", raw)
    if m:
        cp = int(m.group(1), 16)
        tell(cp, D_SUBHEAD, subhead)
        continue
    if cp is None or not raw.startswith("\t") or len(raw) < 3:
        continue
    mark, body = raw[1], raw[3:].strip()
    if mark == "=":
        tell(cp, D_ALIAS, body)
        index(cp, F_ALIAS, tokens(body))
    elif mark == "*":
        tell(cp, D_NOTE, body)
        index(cp, F_NOTE, tokens(body), stop=True)
    elif mark == "x":
        m = re.search(r"([0-9A-F]{4,6})\)?$", body)
        if m:
            xref[cp].append(int(m.group(1), 16))
for cp, targets in xref.items():
    tell(cp, D_XREF, " ".join(f"{t:X}" for t in dict.fromkeys(targets) if t in ordinal))

for raw in (SRC / "Index.txt").read_text(encoding="utf8").splitlines():
    term, _, h = raw.rpartition("\t")
    if term and re.fullmatch(r"[0-9A-F]{4,6}", h):
        cp = int(h, 16)
        if cp in name and fold(term) != fold(name[cp]):
            tell(cp, D_INDEX, term)
            index(cp, F_ALIAS, tokens(term))

composes = defaultdict(list)
for cp, (tag, parts) in decomp.items():
    tell(cp, D_DECOMP, tag + " " + " ".join(f"{p:X}" for p in parts))
    for p in set(parts):
        if p != cp:
            composes[p].append(cp)
for cp, users in composes.items():
    tell(cp, D_COMPOSES, " ".join(f"{u:X}" for u in sorted(users)[:400]))
for cp, v in numeric.items():
    tell(cp, D_NUMERIC, v)
for cp, (up, low, title) in case.items():
    tell(cp, D_CASE, f"{up}\t{low}\t{title}")
for cp, others in lookalike.items():
    tell(cp, D_LOOKALIKE, " ".join(f"{o:X}" for o in others if o in ordinal))
for cp, v in scx.items():
    tell(cp, D_SCX, v)
for f in lines("StandardizedVariants.txt"):
    seq = [int(h, 16) for h in f[0].split()]
    tell(seq[0], D_VARIANT, f"{seq[1]:X}\t{f[1]}")
for cp, n in name_ja.items():
    tell(cp, D_JA, n)


def annotations(lang):
    keywords, tts = {}, {}
    for file in (f"annotations_{lang}.xml", f"derived_{lang}.xml"):
        body = (SRC / file).read_text(encoding="utf8")
        for m in re.finditer(r'<annotation cp="([^"]+)"( type="tts")?>([^<]*)</annotation>', body):
            t = m.group(1).replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", '"')
            t = t.replace("️", "") if len(t) == 2 else t
            (tts if m.group(2) else keywords)[t] = m.group(3).replace("&amp;", "&")
    return keywords, tts


cldr = {l: annotations(l) for l in ("en", "en_001", "ja", "cs")}
for lang, kw_kind, name_kind in (("en", D_KW_EN, D_NAME_EN), ("ja", D_KW_JA, 0), ("cs", D_KW_CS, D_NAME_CS)):
    keywords, tts = cldr[lang]
    if lang == "en":
        for t, v in cldr["en_001"][0].items():
            keywords[t] = keywords.get(t, "") + " | " + v if t in keywords else v
    for t, v in keywords.items():
        if len(t) == 1:
            words = list(dict.fromkeys(w.strip() for w in v.split("|") if w.strip()))
            tell(ord(t), kw_kind, " | ".join(words))
            if lang != "ja":
                index(ord(t), F_KEYWORD, tokens(v))
    for t, v in tts.items():
        if len(t) == 1 and name_kind:
            tell(ord(t), name_kind, v)
            index(ord(t), F_ALIAS if lang == "en" else F_KEYWORD, tokens(v))

entity = defaultdict(list)
for key, value in json.loads((SRC / "entities.json").read_text(encoding="utf8")).items():
    if key.endswith(";") and len(value["codepoints"]) == 1:
        entity[value["codepoints"][0]].append(key[1:-1])
for cp, names in entity.items():
    tell(cp, D_ENTITY, " ".join(sorted(names, key=lambda n: (len(n), n))))
    index(cp, F_SYNONYM, [fold(n) for n in names])
latex = defaultdict(list)
for m in re.finditer(r'^\s*"\\\\([^"]+)" => "([^"]+)"', (SRC / "latex_symbols.jl").read_text(encoding="utf8"), re.M):
    target = m.group(2)
    if target.startswith("\\"):
        continue
    if len(target) == 1:
        latex[ord(target)].append("\\" + m.group(1).replace("\\\\", "\\"))
for cp, names in latex.items():
    names = list(dict.fromkeys(names))
    tell(cp, D_LATEX, " ".join(names))
    index(cp, F_SYNONYM, [w for n in names for w in tokens(n)])
for raw in (HERE / "synonyms.tsv").read_text(encoding="utf8").splitlines():
    if raw.startswith("#") or "\t" not in raw:
        continue
    words, _, hexes = raw.partition("\t")
    for h in hexes.split():
        tell(int(h, 16), D_SYNONYM, words)
        index(int(h, 16), F_SYNONYM, tokens(words))

# What is said of a neighbour is said, faintly, of the character too: the keywords and synonyms of
# what it points to and of what points to it.
near = defaultdict(set)
for cp, targets in xref.items():
    for t in targets:
        near[cp].add(t)
        near[t].add(cp)
strong = {cp: [w for w, f in words.items() if f in (F_KEYWORD, F_SYNONYM)] for cp, words in found.items()}
for cp, others in near.items():
    for o in others:
        index(cp, F_RELATED, strong.get(o, ()))

# ------------------------------------------------------------------------------------------------ Unihan
han = defaultdict(dict)
WANT = {"kRSUnicode", "kTotalStrokes", "kDefinition", "kMandarin", "kCantonese", "kJapaneseOn", "kJapaneseKun", "kHangul", "kVietnamese",
        "kSimplifiedVariant", "kTraditionalVariant", "kSemanticVariant", "kSpecializedSemanticVariant", "kZVariant", "kJapaneseNewVariant",
        "kJapaneseOldVariant", "kSpoofingVariant", "kJoyoKanji", "kJinmeiyoKanji", "kGradeLevel"}
for file in ("Unihan_IRGSources.txt", "Unihan_Readings.txt", "Unihan_Variants.txt", "Unihan_OtherMappings.txt", "Unihan_DictionaryLikeData.txt"):
    for raw in (SRC / file).read_text(encoding="utf8").splitlines():
        if raw.startswith("U+"):
            c, field, value = raw.split("\t", 2)
            if field in WANT:
                han[int(c[2:], 16)][field] = value
han_cps = sorted(cp for cp in han if "kRSUnicode" in han[cp] and cp in ordinal)
H = len(han_cps)
rad, res, strokes, grade = bytearray(H), bytearray(H), bytearray(H), bytearray(H)
reads, defs, variants = [], [], []


def definition_of(h):
    return h.get("kDefinition", "")


def targets(value):
    return " ".join(dict.fromkeys(re.findall(r"U\+([0-9A-F]+)", value)))


for i, cp in enumerate(han_cps):
    h = han[cp]
    r, _, s = h["kRSUnicode"].split()[0].partition(".")
    rad[i] = int(r.rstrip("'"))
    res[i] = int(s) & 0xFF
    strokes[i] = min(int(h.get("kTotalStrokes", "0").split()[0]), 255)
    # 1–6 the school year, 8 the other jōyō kanji, 9 jinmeiyō; 0 none of them.
    grade[i] = int(h["kGradeLevel"].split()[0]) if "kGradeLevel" in h and "kJoyoKanji" in h else 8 if "kJoyoKanji" in h else 9 if "kJinmeiyoKanji" in h else 0
    # Of two ideographs found alike, the commoner comes first.
    ntok[ordinal[cp]] = 1 if grade[i] in range(1, 9) else 2 if grade[i] == 9 else 3 if "kMandarin" in h and definition_of(h) else 4
    mandarin, vietnamese = h.get("kMandarin", ""), h.get("kVietnamese", "")
    hangul = " ".join(p.split(":")[0] for p in h.get("kHangul", "").split())
    reads.append("\t".join((h.get("kJapaneseOn", "").lower(), h.get("kJapaneseKun", "").lower(), kana.get(cp, ""), mandarin, fold(mandarin),
                            h.get("kCantonese", ""), hangul, vietnamese, fold(vietnamese))).rstrip("\t"))
    definition = h.get("kDefinition", "")
    defs.append(definition)
    if definition:
        # A meaning said in one word, among the first, is what the character means; the rest only touches on it.
        plain = re.sub(r"\([^)]*\)|U\+[0-9A-F]+", "", definition)
        glosses = [[w for w in tokens(g) if w not in STOP] for g in re.split(r"[;,]", plain)]
        glosses = [g for g in glosses if g]
        index(cp, F_HAN, [g[0] for g in glosses[:3] if len(g) == 1])
        index(cp, F_HAN_MINOR, tokens(plain), stop=True)
    variants.append("\t".join(f"{letter} {targets(h[field])}" for letter, field in (
        ("S", "kSimplifiedVariant"), ("T", "kTraditionalVariant"), ("M", "kSemanticVariant"), ("P", "kSpecializedSemanticVariant"),
        ("Z", "kZVariant"), ("N", "kJapaneseNewVariant"), ("O", "kJapaneseOldVariant"), ("X", "kSpoofingVariant")) if field in h))
radicals = []
for f in lines("CJKRadicals.txt"):
    if not f[0].endswith("'") and f[0].isdigit():
        radicals.append((f[0], f[1], f[2]))
print(f"{H} ideographs with a radical, {sum(1 for d in defs if d)} with a meaning, {sum(1 for r in reads if r)} with a reading")
ro, rb = blob(reads)
do, db = blob(defs)
vo, vb = blob(variants)
pack(OUT / "han.bin", [
    ("CPS", u32s(han_cps)), ("RAD", bytes(rad)), ("RES", bytes(res)), ("STRK", bytes(strokes)), ("GRAD", bytes(grade)),
    ("REDO", ro), ("REDB", rb), ("DEFO", do), ("DEFB", db), ("VARO", vo), ("VARB", vb), ("RADS", text(radicals)),
])

# ------------------------------------------------------------------------------------------------ sequences
sequences = []
for raw in (SRC / "emoji-test.txt").read_text(encoding="utf8").splitlines():
    m = re.match(r"([0-9A-F ]+?)\s*; fully-qualified\s*# \S+ E[\d.]+ (.+)", raw)
    if m and " " in m.group(1):
        sequences.append((m.group(1), m.group(2)))
for f in lines("NamedSequences.txt"):
    sequences.append((f[1], f[0]))

# ------------------------------------------------------------------------------------------------ core.bin
named = sorted(name)
no, nb = blob(name[cp] for cp in named)
told = sorted(detail)
records = []
for cp in told:
    data = bytearray()
    for kind, value in detail[cp]:
        raw = value.encode("utf8")[:65535]
        data += struct.pack("<BH", kind, len(raw)) + raw
    records.append(bytes(data))
offsets, at = [0], 0
for r in records:
    at += len(r)
    offsets.append(at)
yomi = [r.split("\t") for r in (HERE / "yomi.tsv").read_text(encoding="utf8").splitlines() if "\t" in r and not r.startswith("#")]
ja_extra = defaultdict(list)
for raw in (HERE / "synonyms_ja.tsv").read_text(encoding="utf8").splitlines():
    if "\t" in raw and not raw.startswith("#"):
        words, _, hexes = raw.partition("\t")
        for h in hexes.split():
            ja_extra[int(h, 16)] += [w.strip() for w in words.split(",")]


def ja_entry(cp):
    parts = [name_ja.get(cp, "")] + cldr["ja"][0].get(chr(cp), "").split(" | ") + ja_extra.get(cp, [])
    parts = [p for p in dict.fromkeys(parts) if p]
    joined = "|".join(parts)
    # A reading is marked, so that it counts as found inside the entry and never as the whole of it.
    return "|".join(parts + ["〜" + reading for word, reading in yomi if word in joined and reading not in joined])


ja_cps = sorted(cp for cp in ordinal if cp in name_ja or chr(cp) in cldr["ja"][0] or cp in ja_extra)
jo, jb = blob(ja_entry(cp) for cp in ja_cps)
meta = [("unicode", UNICODE), ("cldr", CLDR), ("gc", " ".join(GC)), ("bidi", " ".join(BIDI)), ("eaw", " ".join(EAW)), ("ages", " ".join(ages))]
pack(OUT / "core.bin", [
    ("META", text(meta)),
    ("RUNS", u32s([v for r in runs for v in r])),
    ("GC", bytes(GC.index(gc[cp]) for cp in chars)), ("SC", bytes(sc)), ("AGE", bytes(age)), ("BIDI", bytes(BIDI.index(bidi[cp]) for cp in chars)),
    ("CCC", bytes(ccc[cp] for cp in chars)), ("EAW", bytes(eaw)), ("FLAG", bytes(flags)),
    ("NAMC", u32s(named)), ("NAMO", no), ("NAMB", nb),
    ("RNGS", text((a, b, p) for a, b, p in ranges)),
    ("DETC", u32s(told)), ("DETO", u32s(offsets)), ("DETB", b"".join(records)),
    ("BLKS", text(blocks)), ("SCRS", text(script_rows)), ("SEQS", text(sequences)),
    ("JAC", u32s(ja_cps)), ("JAO", jo), ("JAB", jb),
])

# ------------------------------------------------------------------------------------------------ index.bin
# The words in the order Kotlin's String.compareTo gives; for each the characters it finds, as
# (ordinal << 3 | field), ascending, each written as the difference to the one before, in 7-bit groups.
postings = defaultdict(list)
for cp, words in found.items():
    o = ordinal[cp]
    for w, f in words.items():
        postings[w].append(o << 3 | f)
words = sorted(postings, key=lambda w: w.encode("utf-16-be"))
data, offsets = bytearray(), [0]
for w in words:
    last = 0
    for v in sorted(postings[w]):
        d = v - last
        last = v
        while d >= 0x80:
            data.append(d & 0x7F | 0x80)
            d >>= 7
        data.append(d)
    offsets.append(len(data))
pack(OUT / "index.bin", [("WORD", "\n".join(words).encode("utf8")), ("POFF", u32s(offsets)), ("POST", bytes(data)), ("NTOK", bytes(ntok))])
print(f"{len(words)} words, {sum(len(p) for p in postings.values())} postings")

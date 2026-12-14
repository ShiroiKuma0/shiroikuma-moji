"""Czech names of the blocks. Unicode and CLDR give none, so they are made here: a block named
after a script takes CLDR's Czech name of that script, the endings (Supplement, Extended-A, …) are
put into Czech by rule, and what is named after neither is kept by hand in HAND."""
import re

HAND = {
    "Basic Latin": "Základní latinka", "Latin-1": "Latinka-1", "IPA Extensions": "Rozšíření IPA",
    "Spacing Modifier Letters": "Modifikační písmena s mezerou", "Combining Diacritical Marks": "Kombinující diakritická znaménka",
    "Combining Diacritical Marks for Symbols": "Kombinující diakritická znaménka pro symboly", "Greek and Coptic": "Řečtina a koptština",
    "Unified Canadian Aboriginal Syllabics": "Sjednocené slabičné písmo kanadských domorodců", "Khmer Symbols": "Khmerské symboly",
    "Vedic Extensions": "Védská rozšíření", "Phonetic Extensions": "Fonetická rozšíření", "Latin Extended Additional": "Latinka – další rozšíření",
    "General Punctuation": "Obecná interpunkce", "Superscripts and Subscripts": "Horní a dolní indexy", "Currency Symbols": "Symboly měn",
    "Letterlike Symbols": "Symboly podobné písmenům", "Number Forms": "Číselné tvary", "Arrows": "Šipky", "Mathematical Operators": "Matematické operátory",
    "Miscellaneous Technical": "Různé technické znaky", "Control Pictures": "Obrázky řídicích znaků", "Optical Character Recognition": "Optické rozpoznávání znaků",
    "Enclosed Alphanumerics": "Alfanumerické znaky v rámečku", "Enclosed Alphanumeric": "Alfanumerické znaky v rámečku", "Enclosed Ideographic": "Ideogramy v rámečku",
    "Box Drawing": "Kreslení rámečků", "Block Elements": "Blokové prvky", "Geometric Shapes": "Geometrické tvary", "Miscellaneous Symbols": "Různé symboly",
    "Dingbats": "Ozdobné znaky", "Miscellaneous Mathematical Symbols-A": "Různé matematické symboly A", "Miscellaneous Mathematical Symbols-B": "Různé matematické symboly B",
    "Supplemental Arrows-A": "Doplňkové šipky A", "Supplemental Arrows-B": "Doplňkové šipky B", "Supplemental Arrows-C": "Doplňkové šipky C",
    "Braille Patterns": "Braillovy vzory", "Supplemental Mathematical Operators": "Doplňkové matematické operátory",
    "Miscellaneous Symbols and Arrows": "Různé symboly a šipky", "Supplemental Punctuation": "Doplňková interpunkce", "CJK Radicals": "Radikály CJK",
    "Kangxi Radicals": "Radikály Kchang-si", "Ideographic Description Characters": "Znaky pro popis ideogramů", "CJK Symbols and Punctuation": "Symboly a interpunkce CJK",
    "Hangul Compatibility Jamo": "Kompatibilní džamo hangulu", "Hangul Jamo": "Džamo hangulu", "Kanbun": "Kanbun", "CJK Strokes": "Tahy CJK",
    "Katakana Phonetic Extensions": "Katakana – fonetická rozšíření", "Enclosed CJK Letters and Months": "Písmena a měsíce CJK v rámečku",
    "CJK Compatibility": "Kompatibilita CJK", "CJK Unified Ideographs": "Sjednocené ideogramy CJK", "Yijing Hexagram Symbols": "Hexagramy I-ťing",
    "Yi Syllables": "Slabiky písma i", "Yi Radicals": "Radikály písma i", "Modifier Tone Letters": "Modifikační tónová písmena",
    "Common Indic Number Forms": "Společné indické číselné tvary", "Hangul Syllables": "Slabiky hangulu", "CJK Compatibility Ideographs": "Kompatibilní ideogramy CJK",
    "Alphabetic Presentation Forms": "Abecední prezentační tvary", "Arabic Presentation Forms-A": "Arabské prezentační tvary A", "Arabic Presentation Forms-B": "Arabské prezentační tvary B",
    "Variation Selectors": "Variační selektory", "Vertical Forms": "Svislé tvary", "Combining Half Marks": "Kombinující poloviční znaménka",
    "CJK Compatibility Forms": "Kompatibilní tvary CJK", "Small Form Variants": "Malé varianty tvarů", "Halfwidth and Fullwidth Forms": "Tvary s poloviční a plnou šířkou",
    "Specials": "Zvláštní znaky", "Linear B Syllabary": "Lineární písmo B – slabičné znaky", "Linear B Ideograms": "Lineární písmo B – ideogramy",
    "Aegean Numbers": "Egejské číslice", "Ancient Greek Numbers": "Starořecké číslice", "Ancient Symbols": "Starověké symboly", "Phaistos Disc": "Disk z Faistu",
    "Coptic Epact Numbers": "Koptské epaktové číslice", "Cypriot Syllabary": "Kyperské slabičné písmo", "Meroitic Hieroglyphs": "Meroitské hieroglyfy",
    "Meroitic Cursive": "Meroitská kurzíva", "Rumi Numeral Symbols": "Číselné symboly rúmí", "Sinhala Archaic Numbers": "Sinhálské archaické číslice",
    "Cuneiform": "Klínové písmo", "Cuneiform Numbers and Punctuation": "Klínové písmo – číslice a interpunkce", "Early Dynastic Cuneiform": "Raně dynastické klínové písmo",
    "Archaic Cuneiform Numerals": "Archaické klínopisné číslice", "Egyptian Hieroglyphs": "Egyptské hieroglyfy",
    "Egyptian Hieroglyph Format Controls": "Egyptské hieroglyfy – formátovací znaky", "Anatolian Hieroglyphs": "Anatolské hieroglyfy",
    "Ideographic Symbols and Punctuation": "Ideografické symboly a interpunkce", "Tangut Components": "Tangutské komponenty", "Khitan Small Script": "Malé kitanské písmo",
    "Jurchen Radicals": "Džürčenské radikály", "Kana": "Kana", "Small Kana Extension": "Malá kana – rozšíření", "Shorthand Format Controls": "Těsnopis – formátovací znaky",
    "Symbols for Legacy Computing": "Symboly starších počítačů", "Znamenny Musical Notation": "Znamenná notace", "Byzantine Musical Symbols": "Byzantské hudební symboly",
    "Musical Symbols": "Hudební symboly", "Ancient Greek Musical Notation": "Starořecká hudební notace", "Kaktovik Numerals": "Kaktovické číslice",
    "Mayan Numerals": "Mayské číslice", "Tai Xuan Jing Symbols": "Symboly Tchaj-süan-ťing", "Counting Rod Numerals": "Číslice počítacích tyčinek",
    "Mathematical Alphanumeric Symbols": "Matematické alfanumerické symboly", "Sutton SignWriting": "Suttonové znakové písmo", "Indic Siyaq Numbers": "Indické číslice sijáq",
    "Ottoman Siyaq Numbers": "Osmanské číslice sijáq", "Arabic Mathematical Alphabetic Symbols": "Arabské matematické abecední symboly", "Mahjong Tiles": "Kameny mahjongu",
    "Domino Tiles": "Kameny domina", "Playing Cards": "Hrací karty", "Miscellaneous Symbols and Pictographs": "Různé symboly a piktogramy", "Emoticons": "Emotikony",
    "Ornamental Dingbats": "Ornamentální ozdobné znaky", "Transport and Map Symbols": "Dopravní a mapové symboly", "Alchemical Symbols": "Alchymistické symboly",
    "Supplemental Symbols and Pictographs": "Doplňkové symboly a piktogramy", "Chess Symbols": "Šachové symboly", "Symbols and Pictographs": "Symboly a piktogramy", "Tags": "Značky",
}

# Scripts CLDR has no Czech name for.
HAND.update({
    "Old Sogdian": "Starosogdské písmo", "Sogdian": "Sogdské písmo", "Old Uyghur": "Staroujgurské písmo", "Chorasmian": "Chórezmské písmo",
    "Elymaic": "Elymaidské písmo", "Yezidi": "Jezídské písmo", "Hatran": "Hatránské písmo", "Sidetic": "Sidétské písmo",
    "Cypro-Minoan": "Kypro-minojské písmo", "Seal": "Pečetní písmo", "Zanabazar Square": "Zanabazarovo čtvercové písmo",
})
for _name in ("Osage", "Vithkuqi", "Todhri", "Garay", "Multani", "Tulu-Tigalari", "Newa", "Ahom", "Dogra", "Dives Akuru", "Nandinagari", "Soyombo",
              "Sunuwar", "Bhaiksuki", "Marchen", "Masaram Gondi", "Tolong Siki", "Makasar", "Kawi", "Gurung Khema", "Tangsa", "Kirat Rai",
              "Medefaidrin", "Beria Erfe", "Toto", "Wancho", "Nag Mundari", "Ol Onal", "Tai Yo"):
    HAND[_name] = "Písmo " + _name[0].lower() + _name[1:]

ENDINGS = [
    (r" Extension ([A-Z])$", " – rozšíření {}"), (r" Extended-([A-Z])$", " – rozšíření {}"), (r" Extended$", " – rozšíření"),
    (r" Extensions$", " – rozšíření"), (r" Supplement$", " – dodatek"),
]


def key(text):
    return re.sub(r"[^a-z0-9]", "", text.lower())


def czech(block, scripts):
    """The Czech name of [block]; scripts maps key(English script name) to CLDR's Czech name. '' when none can be made."""
    def base(name):
        if name in HAND:
            return HAND[name]
        cs = scripts.get(key(name), "")
        if not cs:
            return ""
        cs = cs[0].upper() + cs[1:]
        # CLDR names many scripts by a bare adjective ("arabské"): the noun is added.
        return cs + " písmo" if re.search(r"(ské|cké|né|ké|ové|zké)$", cs) and "písmo" not in cs else cs
    whole = base(block)
    if whole:
        return whole
    for pattern, ending in ENDINGS:
        m = re.search(pattern, block)
        if m:
            inner = czech(block[:m.start()], scripts)
            return inner + ending.format(*m.groups()) if inner else ""
    return ""

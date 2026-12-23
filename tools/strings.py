#!/usr/bin/env python3
"""The app's own strings, written once for the three languages: python3 tools/strings.py
rewrites everything after the marker line in values/, values-ja/ and values-cs/strings.xml."""
import re
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
MARK = "    <!-- 文字: the app's own strings (written by tools/strings.py) -->\n"
S = {}


def add(block):
    for line in block.strip("\n").split("\n"):
        if not line.strip() or line.startswith("#"):
            continue
        key, en, ja, cs = [p.strip() for p in line.split("¦")]
        assert key not in S, key
        S[key] = (en, ja, cs)


add("""
sk_size_glyph_cell_line ¦ Width of the grid’s lines ¦ 一覧の枠線の太さ ¦ Šířka linek mřížky
sk_size_glyph_fill ¦ Size of a character in its cell ¦ 枠の中の文字の大きさ ¦ Velikost znaku v buňce
sk_font_glyph ¦ Font of the characters ¦ 文字のフォント ¦ Písmo znaků
loading ¦ Reading the character data… ¦ 文字データを読み込んでいます… ¦ Načítají se data o znacích…
loading_failed ¦ The character data could not be read: %1$s ¦ 文字データを読み込めませんでした: %1$s ¦ Data o znacích se nepodařilo načíst: %1$s
search_hint ¦ Name, word, code point, character, /regex/ ¦ 名前、言葉、符号位置、文字、/正規表現/ ¦ Název, slovo, kódový bod, znak, /regex/
search_clear ¦ Clear ¦ 消去 ¦ Vymazat
search_regex ¦ Regular expression ¦ 正規表現 ¦ Regulární výraz
search_count ¦ %1$d found ¦ %1$d 件 ¦ Nalezeno: %1$d
search_none ¦ Nothing found. ¦ 見つかりませんでした。 ¦ Nic nenalezeno.
search_regex_error ¦ The expression cannot be read: %1$s ¦ 正規表現を読めません: %1$s ¦ Výraz nelze přečíst: %1$s
search_busy ¦ Searching… ¦ 検索しています… ¦ Hledá se…
menu ¦ Menu ¦ メニュー ¦ Nabídka
menu_index ¦ Blocks, scripts, categories ¦ ブロック、用字系、分類 ¦ Bloky, písma, kategorie
menu_han ¦ Find an ideograph ¦ 漢字を探す ¦ Najít ideogram
menu_fonts ¦ Font coverage ¦ フォントの収録範囲 ¦ Pokrytí písma
menu_favourites ¦ Favourites ¦ お気に入り ¦ Oblíbené
menu_recent ¦ Recently viewed ¦ 最近見た文字 ¦ Naposledy zobrazené
menu_codes ¦ Code points in the grid ¦ 一覧に符号位置を表示 ¦ Kódové body v mřížce
menu_names ¦ Search results with names ¦ 検索結果を名前付きで表示 ¦ Výsledky hledání s názvy
menu_help ¦ How to search ¦ 検索の使い方 ¦ Jak hledat
menu_ui ¦ 白い熊 文字 UI ¦ 白い熊 文字 UI ¦ 白い熊 文字 UI
help_body ¦ Words — every word has to be found, in any order, as a whole word, the beginning of one or inside one: “left arrow” finds LEFTWARDS ARROW. Names, aliases, keywords in English, Japanese and Czech, HTML and LaTeX names and the meanings of ideographs are searched; a misspelt word finds what is spelt nearly so.\\n\\nA character — paste it, or write its code point: U+2190, 0x2190, \\\\u2190, &amp;#8592;, 2190.\\n\\nA regular expression — between slashes, or with the “.*” switch on: /^LATIN .* WITH CARON$/. It is tried on names and aliases, without regard to case.\\n\\nFilters — alone or with words:\\nblock:arrows\\nscript:greek  script:Grek\\ncat:Lu  cat:S\\nage:18  age:&gt;=15\\nfont:unifont\\nhan:bun  han:ブン  han:wen\\nis:emoji  is:space  is:invisible  is:mirrored\\nbidi:R  eaw:W  ccc:230  num:19\\nstrokes:4  grade:1 ¦ 言葉 — すべての言葉が、順不同で、単語全体・単語の先頭・単語の一部のいずれかとして見つかる必要があります。「left arrow」で LEFTWARDS ARROW が見つかります。名前、別名、英語・日本語・チェコ語のキーワード、HTML と LaTeX の名前、漢字の意味を検索します。つづりを間違えても、近いつづりの言葉が見つかります。\\n\\n文字 — 貼り付けるか、符号位置を書きます: U+2190、0x2190、\\\\u2190、&amp;#8592;、2190。\\n\\n正規表現 — スラッシュで囲むか、「.*」を入にします: /^LATIN .* WITH CARON$/。名前と別名に対して、大文字と小文字を区別せずに照合します。\\n\\n絞り込み — 単独でも、言葉と一緒でも使えます:\\nblock:arrows\\nscript:greek  script:Grek\\ncat:Lu  cat:S\\nage:18  age:&gt;=15\\nfont:unifont\\nhan:bun  han:ブン  han:wen\\nis:emoji  is:space  is:invisible  is:mirrored\\nbidi:R  eaw:W  ccc:230  num:19\\nstrokes:4  grade:1 ¦ Slova — každé slovo se musí najít, v libovolném pořadí, jako celé slovo, začátek slova nebo jeho část: „left arrow“ najde LEFTWARDS ARROW. Hledá se v názvech, aliasech, klíčových slovech v angličtině, japonštině a češtině, v názvech HTML a LaTeXu a ve významech ideogramů; slovo s překlepem najde to, co se píše podobně.\\n\\nZnak — vložte jej, nebo napište jeho kódový bod: U+2190, 0x2190, \\\\u2190, &amp;#8592;, 2190.\\n\\nRegulární výraz — mezi lomítky, nebo se zapnutým přepínačem „.*“: /^LATIN .* WITH CARON$/. Zkouší se na názvech a aliasech, bez ohledu na velikost písmen.\\n\\nFiltry — samostatně nebo se slovy:\\nblock:arrows\\nscript:greek  script:Grek\\ncat:Lu  cat:S\\nage:18  age:&gt;=15\\nfont:unifont\\nhan:bun  han:ブン  han:wen\\nis:emoji  is:space  is:invisible  is:mirrored\\nbidi:R  eaw:W  ccc:230  num:19\\nstrokes:4  grade:1
block_open ¦ Choose a block ¦ ブロックを選ぶ ¦ Vybrat blok
copy ¦ Copy ¦ コピー ¦ Kopírovat
copied ¦ Copied: %1$s ¦ コピーしました: %1$s ¦ Zkopírováno: %1$s
share ¦ Share ¦ 共有 ¦ Sdílet
strip_add ¦ Add to the strip ¦ 帯に追加 ¦ Přidat do pásu
strip_copy ¦ Copy the strip ¦ 帯をコピー ¦ Kopírovat pás
strip_back ¦ Remove the last character ¦ 最後の文字を削除 ¦ Odebrat poslední znak
strip_clear ¦ Empty the strip ¦ 帯を空にする ¦ Vyprázdnit pás
favourite_add ¦ Add to favourites ¦ お気に入りに追加 ¦ Přidat k oblíbeným
favourite_remove ¦ Remove from favourites ¦ お気に入りから削除 ¦ Odebrat z oblíbených
open_page ¦ Open its page ¦ ページを開く ¦ Otevřít stránku
recent_clear ¦ Clear the list ¦ 一覧を消去 ¦ Vymazat seznam
empty_favourites ¦ No favourites yet. Hold a character and choose “Add to favourites”. ¦ お気に入りはまだありません。文字を長押しして「お気に入りに追加」を選んでください。 ¦ Zatím žádné oblíbené. Podržte znak a zvolte „Přidat k oblíbeným“.
empty_recent ¦ No character has been opened yet. ¦ まだ文字を開いていません。 ¦ Zatím nebyl otevřen žádný znak.
index_title ¦ Blocks, scripts, categories ¦ ブロック、用字系、分類 ¦ Bloky, písma, kategorie
index_blocks ¦ Blocks ¦ ブロック ¦ Bloky
index_scripts ¦ Scripts ¦ 用字系 ¦ Písma
index_categories ¦ Categories ¦ 分類 ¦ Kategorie
index_versions ¦ Versions ¦ バージョン ¦ Verze
index_filter ¦ Filter this list ¦ この一覧を絞り込む ¦ Filtrovat tento seznam
count_characters ¦ %1$d characters ¦ %1$d 文字 ¦ Znaků: %1$d
version_of ¦ Unicode %1$s ¦ Unicode %1$s ¦ Unicode %1$s
detail_previous ¦ Previous character ¦ 前の文字 ¦ Předchozí znak
detail_next ¦ Next character ¦ 次の文字 ¦ Následující znak
detail_unassigned ¦ Not an assigned character ¦ 割り当てられていない符号位置 ¦ Nepřiřazený kódový bod
detail_metrics ¦ Lines of the font ¦ フォントの基準線 ¦ Linky písma
detail_drawn_fallback ¦ No system font has this character; it is drawn by %1$s. ¦ この文字を持つシステムフォントはありません。%1$s で描いています。 ¦ Tento znak nemá žádné systémové písmo; je vykreslen písmem %1$s.
detail_drawn_none ¦ No font on this phone has this character. ¦ この端末にはこの文字を持つフォントがありません。 ¦ Tento znak nemá žádné písmo v tomto telefonu.
detail_no_shape ¦ This character has no shape of its own. ¦ この文字には固有の形がありません。 ¦ Tento znak nemá vlastní tvar.
sec_names ¦ Names ¦ 名前 ¦ Názvy
sec_properties ¦ Properties ¦ 特性 ¦ Vlastnosti
sec_notations ¦ Written as ¦ 表記 ¦ Zápisy
sec_fonts ¦ In other fonts ¦ ほかのフォントで ¦ V jiných písmech
sec_related ¦ Related characters ¦ 関連する文字 ¦ Příbuzné znaky
sec_lookalikes ¦ Look-alikes ¦ 似た文字 ¦ Podobné znaky
sec_han ¦ Ideograph ¦ 漢字 ¦ Ideogram
sec_notes ¦ Notes of the standard ¦ 規格の注記 ¦ Poznámky standardu
name_japanese ¦ Japanese ¦ 日本語 ¦ Japonsky
name_czech ¦ Czech ¦ チェコ語 ¦ Česky
name_alias ¦ Also called ¦ 別名 ¦ Také
name_formal ¦ Formal alias ¦ 正式な別名 ¦ Formální alias
name_index ¦ In the index ¦ 索引での名前 ¦ V rejstříku
name_keywords ¦ Keywords ¦ キーワード ¦ Klíčová slova
name_group ¦ Group ¦ 小見出し ¦ Skupina
prop_block ¦ Block ¦ ブロック ¦ Blok
prop_script ¦ Script ¦ 用字系 ¦ Písmo
prop_script_also ¦ Also used in ¦ ほかの用字系 ¦ Používá se také v
prop_category ¦ Category ¦ 分類 ¦ Kategorie
prop_version ¦ Since ¦ 追加されたバージョン ¦ Od verze
prop_bidi ¦ Direction ¦ 書字方向 ¦ Směr
prop_width ¦ East Asian width ¦ 東アジアの文字幅 ¦ Východoasijská šířka
prop_combining ¦ Combining class ¦ 結合クラス ¦ Třída skládání
prop_mirrored ¦ Mirrored in right-to-left text ¦ 右から左の文では鏡像 ¦ Zrcadlí se v textu zprava doleva
prop_numeric ¦ Numeric value ¦ 数値 ¦ Číselná hodnota
prop_emoji ¦ Emoji ¦ 絵文字 ¦ Emoji
prop_emoji_text ¦ yes, shown as text unless asked otherwise ¦ はい（指定がなければ文字として表示） ¦ ano, bez dalšího se zobrazuje jako text
prop_emoji_picture ¦ yes, shown as a picture ¦ はい（絵として表示） ¦ ano, zobrazuje se jako obrázek
yes ¦ yes ¦ はい ¦ ano
note_utf8 ¦ UTF-8 ¦ UTF-8 ¦ UTF-8
note_utf16 ¦ UTF-16 ¦ UTF-16 ¦ UTF-16
note_decimal ¦ Decimal ¦ 十進 ¦ Desítkově
note_html ¦ HTML ¦ HTML ¦ HTML
note_css ¦ CSS ¦ CSS ¦ CSS
note_escape ¦ Java, JavaScript ¦ Java、JavaScript ¦ Java, JavaScript
note_python ¦ Python ¦ Python ¦ Python
note_url ¦ In an address ¦ URL の中 ¦ V adrese
note_latex ¦ LaTeX ¦ LaTeX ¦ LaTeX
note_code ¦ Code point ¦ 符号位置 ¦ Kódový bod
fonts_chosen ¦ Chosen font ¦ 選んだフォント ¦ Zvolené písmo
fonts_lacks ¦ not in this font ¦ このフォントにはありません ¦ v tomto písmu není
fonts_system_with ¦ System fonts with this character ¦ この文字を持つシステムフォント ¦ Systémová písma s tímto znakem
fonts_system_none ¦ none ¦ なし ¦ žádné
fonts_system_reading ¦ Reading the system’s fonts… ¦ システムフォントを読み込んでいます… ¦ Načítají se systémová písma…
fonts_system_unknown ¦ This version of Android does not list its fonts. ¦ この Android のバージョンではフォントの一覧を取得できません。 ¦ Tato verze Androidu svá písma nevypisuje.
fonts_import ¦ Import a font… ¦ フォントを取り込む… ¦ Importovat písmo…
fonts_import_note ¦ A TTF, OTF or TTC file. It is then shown here for every character, and can be chosen as the font of the characters on the UI page. ¦ TTF、OTF、TTC ファイル。取り込むと、どの文字でもここに表示され、UI ページで文字のフォントとして選べます。 ¦ Soubor TTF, OTF nebo TTC. Poté se zde zobrazuje u každého znaku a lze jej zvolit jako písmo znaků na stránce UI.
fonts_imported ¦ Font imported: %1$s ¦ フォントを取り込みました: %1$s ¦ Písmo importováno: %1$s
fonts_import_failed ¦ This file is not a usable font. ¦ このファイルはフォントとして使えません。 ¦ Tento soubor není použitelné písmo.
rel_xref ¦ See also ¦ 関連項目 ¦ Viz také
rel_decomposes ¦ Made of ¦ 分解 ¦ Skládá se z
rel_decomposes_as ¦ Made of (%1$s) ¦ 分解（%1$s） ¦ Skládá se z (%1$s)
rel_composes ¦ Part of ¦ この文字を含む文字 ¦ Je součástí
rel_case ¦ Other case ¦ 大文字・小文字 ¦ Jiná velikost
rel_variants ¦ Variation sequences ¦ 異体字シーケンス ¦ Variační sekvence
rel_sequences ¦ Sequences with this character ¦ この文字を含むシーケンス ¦ Sekvence s tímto znakem
rel_neighbours ¦ Neighbours in the block ¦ ブロック内の前後 ¦ Sousedé v bloku
rel_more ¦ All %1$d ¦ %1$d 件すべて ¦ Všech %1$d
rel_none ¦ The standard relates no other character to this one. ¦ 規格上、この文字に関連する文字はありません。 ¦ Standard k tomuto znaku nevztahuje žádný jiný.
look_compare ¦ Laid over each other ¦ 重ねて比較 ¦ Položené přes sebe
look_tap ¦ A tap lays a character over this one; a long press opens its page. ¦ タップするとこの文字に重ねて表示し、長押しするとその文字のページを開きます。 ¦ Klepnutím položíte znak přes tento; dlouhým stisknutím otevřete jeho stránku.
look_note ¦ Characters that are easily taken for this one (Unicode confusables). ¦ この文字と見間違えやすい文字（Unicode の confusables）。 ¦ Znaky, které lze s tímto snadno zaměnit (Unicode confusables).
han_radical ¦ Radical ¦ 部首 ¦ Radikál
han_radical_value ¦ %1$d %2$s, and %3$d strokes ¦ %1$d %2$s、部首内画数 %3$d ¦ %1$d %2$s a %3$d tahů
han_strokes ¦ Strokes ¦ 総画数 ¦ Tahů
han_grade ¦ Taught in Japan ¦ 日本での学習 ¦ Výuka v Japonsku
han_grade_year ¦ school year %1$d ¦ 小学校 %1$d 年 ¦ %1$d. ročník
han_grade_joyo ¦ jōyō kanji, secondary school ¦ 常用漢字（中学校以降） ¦ džójó kandži, střední škola
han_grade_jinmei ¦ kanji for names ¦ 人名用漢字 ¦ kandži pro jména
han_on ¦ On reading ¦ 音読み ¦ Čtení on
han_kun ¦ Kun reading ¦ 訓読み ¦ Čtení kun
han_japanese ¦ Japanese ¦ 日本語 ¦ Japonsky
han_mandarin ¦ Mandarin ¦ 中国語（普通話） ¦ Mandarínsky
han_cantonese ¦ Cantonese ¦ 広東語 ¦ Kantonsky
han_korean ¦ Korean ¦ 朝鮮語 ¦ Korejsky
han_vietnamese ¦ Vietnamese ¦ ベトナム語 ¦ Vietnamsky
han_meaning ¦ Meaning ¦ 意味 ¦ Význam
han_var_s ¦ Simplified form ¦ 簡体字 ¦ Zjednodušený tvar
han_var_t ¦ Traditional form ¦ 繁体字 ¦ Tradiční tvar
han_var_m ¦ Same meaning ¦ 同じ意味の字 ¦ Stejný význam
han_var_p ¦ Same meaning in one sense ¦ 一部の意味で同じ字 ¦ Stejný význam v jednom smyslu
han_var_z ¦ Same character, another shape ¦ 同じ字の別の形 ¦ Týž znak, jiný tvar
han_var_n ¦ New Japanese form ¦ 新字体 ¦ Nový japonský tvar
han_var_o ¦ Old Japanese form ¦ 旧字体 ¦ Starý japonský tvar
han_var_x ¦ Mistaken for ¦ 取り違えやすい字 ¦ Zaměňuje se s
han_title ¦ Find an ideograph ¦ 漢字を探す ¦ Najít ideogram
han_by_radical ¦ By radical ¦ 部首から ¦ Podle radikálu
han_by_reading ¦ By reading ¦ 読みから ¦ Podle čtení
han_reading_hint ¦ A reading: ブン, やま, bun, wén, wen, saan1 ¦ 読み: ブン、やま、bun、wén、wen、saan1 ¦ Čtení: ブン, やま, bun, wén, wen, saan1
han_reading_note ¦ The whole reading has to be the same. The kanji taught first come first. ¦ 読み全体が一致する字を探します。早く習う漢字が先に並びます。 ¦ Shodovat se musí celé čtení. Dříve vyučované kandži jsou první.
han_pick_radical ¦ Tap a radical. ¦ 部首を選んでください。 ¦ Klepněte na radikál.
han_radical_chosen ¦ Radical %1$d %2$s ¦ 部首 %1$d %2$s ¦ Radikál %1$d %2$s
han_other_radical ¦ Another radical ¦ 別の部首 ¦ Jiný radikál
han_plus ¦ + %1$d ¦ + %1$d ¦ + %1$d
han_plus_strokes ¦ Radical and %1$d strokes ¦ 部首 + %1$d 画 ¦ Radikál a %1$d tahů
han_all ¦ All ¦ すべて ¦ Vše
cover_title ¦ Font coverage ¦ フォントの収録範囲 ¦ Pokrytí písma
cover_font ¦ Font: %1$s ¦ フォント: %1$s ¦ Písmo: %1$s
cover_other ¦ Compare with: %1$s ¦ 比較するフォント: %1$s ¦ Porovnat s: %1$s
cover_other_none ¦ Compare with another font… ¦ 別のフォントと比較… ¦ Porovnat s jiným písmem…
cover_other_clear ¦ Stop comparing ¦ 比較をやめる ¦ Ukončit porovnání
cover_pick ¦ Choose a font ¦ フォントを選ぶ ¦ Vybrat písmo
cover_group_bundled ¦ In the app ¦ アプリ内蔵 ¦ V aplikaci
cover_group_imported ¦ Imported ¦ 取り込んだフォント ¦ Importovaná
cover_group_system ¦ Of the system ¦ システム ¦ Systémová
cover_reading ¦ Reading the font… ¦ フォントを読み込んでいます… ¦ Načítá se písmo…
cover_total ¦ %1$s: %2$d of %3$d characters (%4$s), in %5$d blocks ¦ %1$s: %3$d 文字のうち %2$d 文字（%4$s）、%5$d ブロック ¦ %1$s: %2$d z %3$d znaků (%4$s), v %5$d blocích
cover_empty ¦ Nothing could be read from this font. ¦ このフォントからは何も読み取れませんでした。 ¦ Z tohoto písma se nepodařilo nic přečíst.
cover_row ¦ %1$d of %2$d · %3$s ¦ %2$d 文字のうち %1$d · %3$s ¦ %1$d z %2$d · %3$s
cover_in ¦ Characters of %1$s in “%2$s” ¦ 「%2$s」のうち %1$s にある文字 ¦ Znaky písma %1$s v bloku „%2$s“
cover_show_has ¦ In %1$s (%2$d) ¦ %1$s にある（%2$d） ¦ V písmu %1$s (%2$d)
cover_show_lacks ¦ Not in %1$s (%2$d) ¦ %1$s にない（%2$d） ¦ Není v písmu %1$s (%2$d)
cover_show_only ¦ Only in %1$s (%2$d) ¦ %1$s にだけある（%2$d） ¦ Pouze v písmu %1$s (%2$d)
cover_show_both ¦ In both (%1$d) ¦ 両方にある（%1$d） ¦ V obou (%1$d)
cover_all_blocks ¦ Blocks without a single character too ¦ 一文字もないブロックも表示 ¦ Také bloky bez jediného znaku
collect ¦ Collect characters ¦ 文字を集める ¦ Sbírat znaky
collect_hint ¦ Tap characters to collect them here. ¦ 文字をタップすると、ここに集まります。 ¦ Klepnutím na znaky je sem nasbíráte.
tip_collect ¦ While this is on, a tap on a character adds it to the strip at the foot of the screen instead of opening its page. The strip is copied as a whole. ¦ 入にすると、文字をタップしたときにページを開かず、画面下の帯に追加します。帯はまとめてコピーできます。 ¦ Je-li zapnuto, klepnutí na znak jej přidá do pásu u dolního okraje místo otevření jeho stránky. Pás se kopíruje celý.
tip_recent ¦ The characters whose pages were opened, the latest first. ¦ ページを開いた文字を、新しい順に表示します。 ¦ Znaky, jejichž stránky byly otevřeny, od nejnovějšího.
tip_favourite ¦ Keeps this character in the list of favourites, or takes it out of it. ¦ この文字をお気に入りに追加、または削除します。 ¦ Přidá tento znak do oblíbených, nebo jej z nich odebere.
tip_strip_add ¦ Adds this character to the end of the strip, where characters are collected to be copied together. ¦ この文字を帯の末尾に追加します。帯に集めた文字はまとめてコピーできます。 ¦ Přidá tento znak na konec pásu, kde se znaky sbírají ke společnému zkopírování.
tip_copy ¦ Copies this to the clipboard. ¦ クリップボードにコピーします。 ¦ Zkopíruje toto do schránky.
tip_strip_copy ¦ Copies all collected characters to the clipboard. ¦ 集めた文字をすべてクリップボードにコピーします。 ¦ Zkopíruje všechny nasbírané znaky do schránky.
tip_strip_back ¦ Removes the last collected character. ¦ 最後に集めた文字を削除します。 ¦ Odebere poslední nasbíraný znak.
tip_strip_clear ¦ Removes all collected characters. ¦ 集めた文字をすべて削除します。 ¦ Odebere všechny nasbírané znaky.
tip_step ¦ Goes to the neighbouring character in code point order. A swipe across the large character does the same. ¦ 符号位置の順で隣の文字に移動します。大きな文字を左右にスワイプしても移動できます。 ¦ Přejde na sousední znak v pořadí kódových bodů. Totéž udělá přejetí přes velký znak.
tip_back ¦ Goes back to the previous screen. ¦ 前の画面に戻ります。 ¦ Vrátí se na předchozí obrazovku.
tip_recent_clear ¦ Empties the list of recently viewed characters. ¦ 最近見た文字の一覧を空にします。 ¦ Vyprázdní seznam naposledy zobrazených znaků.
menu_unassigned ¦ Unassigned code points in the grid ¦ 未割り当ての符号位置を一覧に表示 ¦ Nepřiřazené kódové body v mřížce
menu_inspect ¦ Inspect a text ¦ テキストを調べる ¦ Prozkoumat text
menu_sequences ¦ Emoji and sequences ¦ 絵文字とシーケンス ¦ Emoji a sekvence
menu_collections ¦ Collections ¦ コレクション ¦ Sbírky
menu_draw ¦ Find by drawing ¦ 描いて探す ¦ Najít kreslením
history ¦ History ¦ 履歴 ¦ Historie
history_searches ¦ Searches ¦ 検索 ¦ Hledání
history_clear ¦ Clear the searches ¦ 検索履歴を消去 ¦ Vymazat hledání
tip_history ¦ The characters whose pages were opened, and what was searched for, the latest first. ¦ ページを開いた文字と検索した言葉を、新しい順に表示します。 ¦ Znaky, jejichž stránky byly otevřeny, a hledané výrazy, od nejnovějšího.
tip_regex ¦ While this is on, what is typed is read as a regular expression and tried on the names and aliases of all characters. ¦ 入にすると、入力を正規表現として読み、すべての文字の名前と別名に照合します。 ¦ Je-li zapnuto, zadaný text se čte jako regulární výraz a zkouší se na názvech a aliasech všech znaků.
tip_metrics ¦ Draws the lines of the font behind the large character: the baseline, the ascent and descent, and the width the character takes. ¦ 大きな文字の背後にフォントの基準線を描きます。ベースライン、アセント、ディセント、文字の幅です。 ¦ Vykreslí za velkým znakem linky písma: účaří, horní a dolní dotah a šířku znaku.
tip_font ¦ Draws the large character in this font. A dimmed chip is a font that does not have the character. ¦ 大きな文字をこのフォントで描きます。薄く表示されるのは、この文字を持たないフォントです。 ¦ Vykreslí velký znak tímto písmem. Ztlumené písmo tento znak nemá.
inspect_title ¦ Inspect a text ¦ テキストを調べる ¦ Prozkoumat text
inspect_hint ¦ Type or paste a text ¦ テキストを入力または貼り付け ¦ Napište nebo vložte text
inspect_paste ¦ Paste ¦ 貼り付け ¦ Vložit
inspect_empty ¦ A text typed or pasted here is taken apart character by character: what cannot be seen is shown, and what only looks like something else is marked. Any app can send a text here through its selection menu or by sharing. ¦ ここに入力または貼り付けたテキストを一文字ずつ分解します。見えない文字を表示し、別の文字に見えるだけの文字に印を付けます。ほかのアプリからも、選択メニューや共有でテキストを送れます。 ¦ Text napsaný nebo vložený sem se rozloží znak po znaku: zobrazí se, co není vidět, a označí se, co se jen tváří jako něco jiného. Text sem může poslat každá aplikace z nabídky výběru nebo sdílením.
inspect_counts ¦ %1$d graphemes · %2$d code points · %3$d UTF-16 units · %4$d UTF-8 bytes ¦ 書記素 %1$d · 符号位置 %2$d · UTF-16 単位 %3$d · UTF-8 バイト %4$d ¦ Grafémů: %1$d · kódových bodů: %2$d · jednotek UTF-16: %3$d · bajtů UTF-8: %4$d
inspect_scripts ¦ Scripts: %1$s ¦ 用字系: %1$s ¦ Písma: %1$s
inspect_mixed ¦ Letters of several scripts are mixed: %1$s ¦ 複数の用字系の文字が混ざっています: %1$s ¦ Mísí se písmena několika písem: %1$s
inspect_invisible ¦ %1$d characters that cannot be seen ¦ 見えない文字 %1$d 個 ¦ Neviditelných znaků: %1$d
inspect_bidi ¦ %1$d characters that turn the direction of the text ¦ 文字の方向を変える文字 %1$d 個 ¦ Znaků měnících směr textu: %1$d
inspect_lookalike ¦ %1$d characters that look like a Latin letter or digit and are not ¦ ラテン文字や数字に見えるが別の文字 %1$d 個 ¦ Znaků, které vypadají jako latinské písmeno nebo číslice, a nejsou jimi: %1$d
inspect_forms ¦ Normalisation forms ¦ 正規化形式 ¦ Normalizační formy
inspect_form_same ¦ %1$s — the text is in this form ¦ %1$s — このテキストはこの形式です ¦ %1$s — text je v této formě
inspect_form_differs ¦ %1$s — differs, %2$d code points ¦ %1$s — 異なります（符号位置 %2$d） ¦ %1$s — liší se, kódových bodů: %2$d
inspect_flag_invisible ¦ cannot be seen ¦ 見えない ¦ není vidět
inspect_flag_bidi ¦ turns the direction ¦ 方向を変える ¦ mění směr
inspect_flag_lookalike ¦ looks like %1$s ¦ %1$s に見える ¦ vypadá jako %1$s
inspect_flag_combining ¦ sits on the character before ¦ 前の文字に付く ¦ přisedá k předchozímu znaku
inspect_more ¦ Only the first %1$d graphemes are shown. ¦ 最初の %1$d 個の書記素のみ表示しています。 ¦ Zobrazeno je jen prvních %1$d grafémů.
inspect_open ¦ Take apart ¦ 分解する ¦ Rozložit
sequences_title ¦ Emoji and sequences ¦ 絵文字とシーケンス ¦ Emoji a sekvence
sequences_filter ¦ Filter by name ¦ 名前で絞り込む ¦ Filtrovat podle názvu
sequences_note ¦ Several characters that are drawn as one. A tap takes a sequence apart. ¦ 複数の文字が一つの形で描かれるものです。タップするとシーケンスを分解します。 ¦ Několik znaků vykreslených jako jeden. Klepnutím sekvenci rozložíte.
collections_title ¦ Collections ¦ コレクション ¦ Sbírky
collections_new ¦ New collection ¦ 新しいコレクション ¦ Nová sbírka
collections_name ¦ Name ¦ 名前 ¦ Název
collections_chars ¦ Characters (optional): type or paste them ¦ 文字（任意）: 入力または貼り付け ¦ Znaky (nepovinné): napište je nebo vložte
collections_create ¦ Create ¦ 作成 ¦ Vytvořit
collections_rename ¦ Rename ¦ 名前を変更 ¦ Přejmenovat
collections_delete ¦ Delete ¦ 削除 ¦ Smazat
collections_delete_ask ¦ Delete the collection “%1$s” with its %2$d characters? The characters themselves are not touched. ¦ コレクション「%1$s」（%2$d 文字）を削除しますか？文字そのものには影響しません。 ¦ Smazat sbírku „%1$s“ s %2$d znaky? Samotných znaků se to netýká.
collections_copy ¦ Copy as text ¦ テキストとしてコピー ¦ Kopírovat jako text
collections_taken ¦ A collection needs a name that no other has. ¦ コレクションには、ほかと重ならない名前が必要です。 ¦ Sbírka potřebuje název, který nemá žádná jiná.
collections_empty ¦ No collection yet. Make one with the + above; characters are added from their long-press menu. ¦ コレクションはまだありません。上の + で作成し、文字の長押しメニューから追加します。 ¦ Zatím žádná sbírka. Vytvořte ji tlačítkem + nahoře; znaky se přidávají z nabídky po dlouhém stisknutí.
collections_add ¦ Add to a collection ¦ コレクションに追加 ¦ Přidat do sbírky
collections_remove ¦ Remove from this collection ¦ このコレクションから削除 ¦ Odebrat z této sbírky
collections_added ¦ Added to “%1$s”. ¦ 「%1$s」に追加しました。 ¦ Přidáno do sbírky „%1$s“.
collections_empty_one ¦ This collection is empty. Characters are added from their long-press menu. ¦ このコレクションは空です。文字の長押しメニューから追加します。 ¦ Tato sbírka je prázdná. Znaky se přidávají z nabídky po dlouhém stisknutí.
draw_title ¦ Find by drawing ¦ 描いて探す ¦ Najít kreslením
draw_hint ¦ Draw the character here. ¦ ここに文字を描いてください。 ¦ Sem nakreslete znak.
draw_clear ¦ Clear ¦ 消去 ¦ Vymazat
draw_undo ¦ Undo the last stroke ¦ 最後の一画を取り消す ¦ Vrátit poslední tah
draw_preparing ¦ Learning the shapes of the characters: %1$d %% ¦ 文字の形を読み込んでいます: %1$d %% ¦ Učí se tvary znaků: %1$d %%
draw_note ¦ Compared by shape with symbols, letters and the kanji taught in Japan — not with every ideograph. The size and the place of the drawing do not matter. ¦ 記号、文字、日本で習う漢字と形で比較します（すべての漢字ではありません）。描く大きさや位置は関係ありません。 ¦ Porovnává se podle tvaru se symboly, písmeny a kandži vyučovanými v Japonsku — ne se všemi ideogramy. Na velikosti a umístění kresby nezáleží.
widget_name ¦ Favourite characters ¦ お気に入りの文字 ¦ Oblíbené znaky
widget_description ¦ The favourite characters; a tap copies one. ¦ お気に入りの文字。タップでコピーします。 ¦ Oblíbené znaky; klepnutím se znak zkopíruje.
widget_empty ¦ No favourites yet ¦ お気に入りはまだありません ¦ Zatím žádné oblíbené
widget_copied ¦ Copied %1$s ¦ %1$s をコピーしました ¦ Zkopírováno: %1$s
close ¦ Close ¦ 閉じる ¦ Zavřít
gc_lu ¦ Uppercase letter ¦ 大文字 ¦ Velké písmeno
gc_ll ¦ Lowercase letter ¦ 小文字 ¦ Malé písmeno
gc_lt ¦ Titlecase letter ¦ タイトル文字 ¦ Titulkové písmeno
gc_lm ¦ Modifier letter ¦ 修飾文字 ¦ Modifikační písmeno
gc_lo ¦ Other letter ¦ その他の字 ¦ Jiné písmeno
gc_mn ¦ Nonspacing mark ¦ 幅なし結合記号 ¦ Znaménko bez šířky
gc_mc ¦ Spacing mark ¦ 幅あり結合記号 ¦ Znaménko se šířkou
gc_me ¦ Enclosing mark ¦ 囲み結合記号 ¦ Obkružující znaménko
gc_nd ¦ Decimal digit ¦ 十進数字 ¦ Desítková číslice
gc_nl ¦ Letter number ¦ 文字による数字 ¦ Písmenná číslice
gc_no ¦ Other number ¦ その他の数字 ¦ Jiné číslo
gc_pc ¦ Connector punctuation ¦ 連結用句読点 ¦ Spojovací interpunkce
gc_pd ¦ Dash ¦ ダッシュ ¦ Pomlčka
gc_ps ¦ Opening bracket ¦ 始め括弧 ¦ Otevírací závorka
gc_pe ¦ Closing bracket ¦ 終わり括弧 ¦ Zavírací závorka
gc_pi ¦ Opening quotation mark ¦ 始め引用符 ¦ Počáteční uvozovka
gc_pf ¦ Closing quotation mark ¦ 終わり引用符 ¦ Koncová uvozovka
gc_po ¦ Other punctuation ¦ その他の句読点 ¦ Jiná interpunkce
gc_sm ¦ Mathematical symbol ¦ 数学記号 ¦ Matematický symbol
gc_sc ¦ Currency symbol ¦ 通貨記号 ¦ Symbol měny
gc_sk ¦ Modifier symbol ¦ 修飾記号 ¦ Modifikační symbol
gc_so ¦ Other symbol ¦ その他の記号 ¦ Jiný symbol
gc_zs ¦ Space ¦ 空白 ¦ Mezera
gc_zl ¦ Line separator ¦ 行区切り ¦ Oddělovač řádků
gc_zp ¦ Paragraph separator ¦ 段落区切り ¦ Oddělovač odstavců
gc_cc ¦ Control character ¦ 制御文字 ¦ Řídicí znak
gc_cf ¦ Format character ¦ 書式文字 ¦ Formátovací znak
gc_other ¦ Other ¦ その他 ¦ Jiné
bidi_l ¦ left to right ¦ 左から右 ¦ zleva doprava
bidi_r ¦ right to left ¦ 右から左 ¦ zprava doleva
bidi_al ¦ right to left, Arabic ¦ 右から左（アラビア文字） ¦ zprava doleva, arabské
bidi_en ¦ European number ¦ ヨーロッパの数字 ¦ evropská číslice
bidi_es ¦ European number separator ¦ ヨーロッパ数字の区切り ¦ oddělovač evropských číslic
bidi_et ¦ European number terminator ¦ ヨーロッパ数字の終端 ¦ zakončení evropského čísla
bidi_an ¦ Arabic number ¦ アラビアの数字 ¦ arabská číslice
bidi_cs ¦ common number separator ¦ 数字共通の区切り ¦ společný oddělovač čísel
bidi_nsm ¦ nonspacing mark ¦ 幅なし記号 ¦ znaménko bez šířky
bidi_bn ¦ boundary neutral ¦ 境界中立 ¦ neutrální na hranici
bidi_b ¦ paragraph separator ¦ 段落区切り ¦ oddělovač odstavců
bidi_s ¦ segment separator ¦ 区分区切り ¦ oddělovač úseků
bidi_ws ¦ white space ¦ 空白 ¦ mezera
bidi_on ¦ neutral ¦ 中立 ¦ neutrální
bidi_control ¦ direction control ¦ 方向の制御 ¦ řízení směru
eaw_n ¦ neutral ¦ 中立 ¦ neutrální
eaw_na ¦ narrow ¦ 狭い ¦ úzký
eaw_h ¦ half-width ¦ 半角 ¦ poloviční šířka
eaw_w ¦ wide ¦ 広い ¦ široký
eaw_f ¦ full-width ¦ 全角 ¦ plná šířka
eaw_a ¦ ambiguous ¦ 曖昧 ¦ nejednoznačný
sk_automation_title ¦ Automation ¦ 自動化 ¦ Automatizace
sk_automation_enabled ¦ Automation export ¦ 自動化による保存 ¦ Zálohování automatizací
sk_automation_enabled_note ¦ Sister apps may trigger this app’s export and back its data up: 白い熊 自由作業盤 in its backup batch, 白い熊 応用管理 for a backup with data and its restore. ¦ 姉妹アプリがこのアプリの保存を実行し、データを保存できます。白い熊 自由作業盤は一括保存で、白い熊 応用管理はデータ付きの保存と復元で使います。 ¦ Sesterské aplikace smějí spustit zálohu této aplikace a zálohovat její data: 白い熊 自由作業盤 při hromadné záloze, 白い熊 応用管理 při záloze s daty a při jejich obnovení.
sk_automation_use_token ¦ Use authorization token? ¦ 認証トークンを使いますか？ ¦ Používat autorizační token?
sk_automation_use_token_off_note ¦ Off: any sister app may drive the automation. The data door checks the caller’s identity and signature either way. ¦ オフ：どの姉妹アプリも自動化を実行できます。データの受け渡しでは、いずれの場合も呼び出し元の身元と署名を確認します。 ¦ Vypnuto: automatizaci smí řídit kterákoli sesterská aplikace. Při předávání dat se totožnost a podpis volajícího ověřují v každém případě.
sk_automation_use_token_on_note ¦ On: a caller must also present the token below. The data door checks the caller’s identity and signature either way. ¦ オン：呼び出し元は下のトークンも提示する必要があります。データの受け渡しでは、いずれの場合も呼び出し元の身元と署名を確認します。 ¦ Zapnuto: volající musí předložit také níže uvedený token. Při předávání dat se totožnost a podpis volajícího ověřují v každém případě.
sk_automation_token_note ¦ Tap to copy the whole token. ¦ タップするとトークン全体をコピーします。 ¦ Klepnutím zkopírujete celý token.
sk_automation_token_copied ¦ Token copied. ¦ トークンをコピーしました。 ¦ Token byl zkopírován.
sk_automation_token_regenerate ¦ Regenerate the token ¦ トークンを作り直す ¦ Vytvořit nový token
sk_automation_token_regenerate_note ¦ Copies pasted into other apps stop working and must be replaced. ¦ ほかのアプリに貼り付けたトークンは使えなくなるため、差し替えが必要です。 ¦ Kopie vložené do jiných aplikací přestanou platit a je třeba je nahradit.
sk_automation_token_regenerated ¦ New token made. ¦ 新しいトークンを作りました。 ¦ Nový token byl vytvořen.
sk_automation_storage ¦ All files access ¦ すべてのファイルへのアクセス ¦ Přístup ke všem souborům
sk_automation_storage_granted ¦ Granted. The backup batch can write into its own directory. ¦ 許可されています。一括保存は指定のディレクトリに書き込めます。 ¦ Povoleno. Hromadná záloha může zapisovat do svého adresáře.
sk_automation_storage_missing ¦ Not granted — the backup batch cannot write into its own directory. Tap to allow it. ¦ 許可されていません。一括保存は指定のディレクトリに書き込めません。タップして許可してください。 ¦ Nepovoleno — hromadná záloha nemůže zapisovat do svého adresáře. Klepnutím přístup povolíte.
sk_automation_channel ¦ Backup automation ¦ 保存の自動化 ¦ Automatizace záloh
sk_automation_exporting ¦ Writing the backup… ¦ 保存しています… ¦ Zapisuje se záloha…
sk_automation_importing ¦ Restoring the backup… ¦ 復元しています… ¦ Obnovuje se záloha…
sk_ui_sec_filters ¦ Filters ¦ 絞り込み ¦ Filtry
sk_ui_reset_filters ¦ Reset the order of the filters ¦ 絞り込みの並び順を初期化 ¦ Obnovit pořadí filtrů
sk_ui_reset_filters_note ¦ Puts the filters, their groups and the pinned ones back as they were at first. ¦ 絞り込み、その組、固定したものを最初の状態に戻します。 ¦ Vrátí filtry, jejich skupiny a připnuté filtry do původního stavu.
sk_role_filter_on ¦ Filter: its accent ¦ 絞り込み: 強調色 ¦ Filtr: zvýraznění
sk_role_filter_off ¦ Filter: frame of one that is off ¦ 絞り込み: オフのときの枠 ¦ Filtr: rámeček vypnutého
sk_role_filter_glow ¦ Filter: glow of the fold button ¦ 絞り込み: 開閉ボタンの光 ¦ Filtr: záře tlačítka rozbalení
sk_role_filter_badge ¦ Filter: badge with the number that are on ¦ 絞り込み: オンの数の印 ¦ Filtr: odznak s počtem zapnutých
sk_role_filter_count ¦ Filter: how many were found ¦ 絞り込み: 見つかった数 ¦ Filtr: počet nalezených
sk_role_kind_letter ¦ Kind: letters ¦ 種類: 字 ¦ Druh: písmena
sk_role_kind_mark ¦ Kind: marks ¦ 種類: 結合記号 ¦ Druh: diakritická znaménka
sk_role_kind_number ¦ Kind: numbers ¦ 種類: 数字 ¦ Druh: číslice
sk_role_kind_punctuation ¦ Kind: punctuation ¦ 種類: 句読点 ¦ Druh: interpunkce
sk_role_kind_symbol ¦ Kind: symbols ¦ 種類: 記号 ¦ Druh: symboly
sk_role_kind_other ¦ Kind: other ¦ 種類: その他 ¦ Druh: ostatní
sk_size_filter_on_frame ¦ Frame of a filter that is on ¦ オンの絞り込みの枠 ¦ Rámeček zapnutého filtru
sk_size_filter_off_frame ¦ Frame of a filter that is off ¦ オフの絞り込みの枠 ¦ Rámeček vypnutého filtru
sk_size_filter_glow ¦ Strength of the glow ¦ 光の強さ ¦ Síla záře
sk_size_filter_bar ¦ Height of the share bar ¦ 割合の帯の高さ ¦ Výška pruhu podílů
sk_size_filter_bar_chosen ¦ Height of the chosen part of the share bar ¦ 割合の帯の選んだ部分の高さ ¦ Výška zvolené části pruhu podílů
sk_size_filter_dim ¦ Brightness of the parts not chosen ¦ 選んでいない部分の明るさ ¦ Jas nezvolených částí
sk_size_filter_badge ¦ Size of the badge ¦ 印の大きさ ¦ Velikost odznaku
sk_size_filter_chip ¦ Least height of a chip ¦ 札の最小の高さ ¦ Nejmenší výška štítku
filter_all ¦ All ¦ すべて ¦ Vše
filter_more ¦ All ¦ すべて ¦ Vše
filter_less ¦ Less ¦ 少なく ¦ Méně
filter_clear ¦ Clear ¦ 解除 ¦ Zrušit
filter_none_on ¦ No filter is on ¦ 絞り込みなし ¦ Žádný filtr není zapnut
filter_help ¦ Hold a chip and drag it: rearrange, or pin it up in the row. ¦ 札を長押しして動かすと、並べ替えたり上の行に固定したりできます。 ¦ Štítek podržte a přetáhněte: přeuspořádáte jej, nebo připnete nahoru do řádku.
filter_help_chip ¦ A tap switches it on or off. Hold it and carry it to move it within its line, or up into the row to pin it there; carried back down from the row, it is unpinned. ¦ タップでオン・オフを切り替えます。長押しして動かすと行の中で並べ替えられ、上の行まで運ぶとそこに固定されます。上の行から下へ戻すと固定が外れます。 ¦ Klepnutím jej zapnete nebo vypnete. Podržením a přenesením jej přesunete v jeho řádku, nebo nahoru do řádku, kde se připne; přenesením z řádku zpět dolů se odepne.
filter_help_group ¦ A group of filters. Hold its name and carry it up or down to move the whole line. ¦ 絞り込みの組です。名前を長押しして上下に運ぶと、行ごと動かせます。 ¦ Skupina filtrů. Podržte její název a přeneste jej nahoru či dolů, přesune se celý řádek.
filter_fold ¦ Fold the filters ¦ 絞り込みを畳む ¦ Sbalit filtry
filter_unfold ¦ Unfold the filters ¦ 絞り込みを開く ¦ Rozbalit filtry
filter_switch_off ¦ Switch off ¦ オフにする ¦ Vypnout
filter_group_state ¦ State ¦ 種類 ¦ Druh
filter_group_script ¦ Script ¦ 用字系 ¦ Písmo
filter_group_is ¦ Is ¦ 性質 ¦ Je
filter_group_version ¦ Version ¦ バージョン ¦ Verze
filter_group_font ¦ Font ¦ フォント ¦ Font
filter_group_sort ¦ Sort by ¦ 並び順 ¦ Řadit podle
filter_kind_letter ¦ Letters ¦ 字 ¦ Písmena
filter_kind_mark ¦ Marks ¦ 結合記号 ¦ Znaménka
filter_kind_number ¦ Numbers ¦ 数字 ¦ Číslice
filter_kind_punctuation ¦ Punctuation ¦ 句読点 ¦ Interpunkce
filter_kind_symbol ¦ Symbols ¦ 記号 ¦ Symboly
filter_kind_other ¦ Other ¦ その他 ¦ Ostatní
filter_is_emoji ¦ Emoji ¦ 絵文字 ¦ Emoji
filter_is_mirrored ¦ Mirrored ¦ 鏡像 ¦ Zrcadlené
filter_is_space ¦ Space ¦ 空白 ¦ Mezera
filter_is_invisible ¦ Invisible ¦ 見えない文字 ¦ Neviditelné
filter_is_ideograph ¦ Ideograph ¦ 漢字 ¦ Ideogram
filter_sort_nearest ¦ Nearest first ¦ 近い順 ¦ Nejbližší první
filter_sort_code ¦ Code point ¦ 符号位置 ¦ Kódový bod
filter_sort_name ¦ Name ¦ 名前 ¦ Název
filter_note_typed ¦ A filter typed into the search. ¦ 検索欄に入力した絞り込みです。 ¦ Filtr napsaný do hledání.
filter_note_kind ¦ Characters of this kind only. The share bar under the search shows how many of what was found are of each kind. ¦ この種類の文字だけを表示します。検索欄の下の帯は、見つかった文字の種類ごとの割合です。 ¦ Jen znaky tohoto druhu. Pruh pod hledáním ukazuje, kolik nalezených znaků je kterého druhu.
filter_note_script ¦ Characters of this script only. ¦ この用字系の文字だけを表示します。 ¦ Jen znaky tohoto písma.
filter_note_version ¦ Characters added in this version of Unicode. ¦ この Unicode バージョンで追加された文字です。 ¦ Znaky přidané v této verzi Unicode.
filter_note_font ¦ Characters this font has. ¦ このフォントに収録されている文字です。 ¦ Znaky, které tento font obsahuje.
filter_note_sort ¦ The order in which what was found is shown. ¦ 見つかった文字を表示する順番です。 ¦ Pořadí, v němž se nalezené znaky zobrazují.
sk_role_tab_label ¦ Tab: label of the one in front ¦ タブ: 手前のタブの文字 ¦ Záložka: popisek té vpředu
sk_role_tab_dim ¦ Tab: label of those behind ¦ タブ: 後ろのタブの文字 ¦ Záložka: popisek těch vzadu
sk_role_tab_frame ¦ Tab: its line ¦ タブ: 線 ¦ Záložka: linka
sk_size_tab_frame ¦ Width of the tab line ¦ タブの線の太さ ¦ Šířka linky záložek
sk_size_tab_label ¦ Size of the tab labels ¦ タブの文字の大きさ ¦ Velikost popisků záložek
""")


def esc(text):
    return text.replace("'", "\\'").replace("’", "’") if False else text.replace("'", "\\'")


for lang, column in (("", 0), ("-ja", 1), ("-cs", 2)):
    path = RES / f"values{lang}/strings.xml"
    body = path.read_text(encoding="utf8")
    head = body[:body.index(MARK)] if MARK in body else body[:body.rindex("</resources>")]
    lines = [f'    <string name="{k}"' + (' translatable="false"' if k == "menu_ui" else "") + f">{esc(v[column])}</string>\n" for k, v in S.items() if not (k == "menu_ui" and lang)]
    path.write_text(head + MARK + "".join(lines) + "</resources>\n", encoding="utf8")
print(len(S), "strings")

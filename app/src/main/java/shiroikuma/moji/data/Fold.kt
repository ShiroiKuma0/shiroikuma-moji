package shiroikuma.moji.data

import java.text.Normalizer
import java.util.Locale

/**
 * How a word is brought to the form it is looked up in — the same in tools/unicode/build.py, which
 * writes the index: lower case, marks taken off, so that "šipka" finds what "sipka" finds.
 */
object Fold {
    private val MARKS = Regex("\\p{Mn}+")
    private val WORD = Regex("[0-9a-z\\u00e0-\\ud7ff\\ue000-\\uffff]+")

    fun fold(text: String): String {
        val lower = text.lowercase(Locale.ROOT)
        // Nothing to take off plain ASCII, which is nearly every query.
        if (lower.all { it.code < 0x80 }) return lower
        return MARKS.replace(Normalizer.normalize(lower, Normalizer.Form.NFD), "")
            .replace("ł", "l").replace("đ", "d").replace("ø", "o").replace("ß", "ss")
    }

    fun tokens(text: String): List<String> = WORD.findAll(fold(text)).map { it.value }.toList()

    /** Katakana as hiragana, and width forms as the plain ones, so that やじるし finds ヤジルシ. */
    fun kana(text: String): String {
        val plain = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val out = StringBuilder(plain.length)
        for (c in plain) out.append(if (c in 'ァ'..'ヶ') (c.code - 0x60).toChar() else c)
        return out.toString().lowercase(Locale.ROOT)
    }

    fun isKana(text: String): Boolean = text.isNotEmpty() && text.all { it in 'ぁ'..'ゟ' || it in '゠'..'ヿ' }
}

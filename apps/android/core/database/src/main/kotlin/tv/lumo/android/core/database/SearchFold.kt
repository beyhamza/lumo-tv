package tv.lumo.android.core.database

import java.text.Normalizer
import java.util.Locale

private val COMBINING_MARKS = Regex("\\p{Mn}+")

/**
 * The text the offline search compares, on both sides: lower case, no accents
 * (S21-00).
 *
 * The server folds with PostgreSQL's `unaccent` (migration `0025`); this is the
 * same idea for the cache, so a search that finds « Été » online with « ete »
 * still finds it on a train. The television keyboard has no accented keys.
 * The ligatures `unaccent` spells out are spelled out here too.
 */
fun foldForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .replace("œ", "oe").replace("Œ", "OE")
        .replace("æ", "ae").replace("Æ", "AE")
        .replace("ß", "ss")
        .lowercase(Locale.ROOT)

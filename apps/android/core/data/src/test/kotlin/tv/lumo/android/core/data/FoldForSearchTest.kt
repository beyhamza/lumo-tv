package tv.lumo.android.core.data

import org.junit.Assert.assertEquals
import org.junit.Test
import tv.lumo.android.core.database.foldForSearch

/** The offline search's folding, the cache's twin of the API's `lumo_fold` (S21-00). */
class FoldForSearchTest {

    @Test
    fun accentsAndCaseAreFolded() {
        assertEquals("ete a la plage", foldForSearch("Été à la Plage"))
        assertEquals("chaine 01", foldForSearch("CHAÎNE 01"))
    }

    @Test
    fun ligaturesAreSpelledOut() {
        assertEquals("coeur", foldForSearch("Cœur"))
        assertEquals("strasse", foldForSearch("Straße"))
    }

    @Test
    fun plainTextIsLeftAlone() {
        assertEquals("le voyage 2", foldForSearch("le voyage 2"))
    }
}

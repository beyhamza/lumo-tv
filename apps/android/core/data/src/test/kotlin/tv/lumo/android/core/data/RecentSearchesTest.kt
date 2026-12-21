package tv.lumo.android.core.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tv.lumo.android.core.data.repository.RecentSearchesRepository

/** The recent-search rule of the prototype (S21-01). */
class RecentSearchesTest {

    @Test
    fun `a query is kept lower case, newest first, once`() {
        val list = RecentSearchesRepository.merged(listOf("phare", "voyage"), "  Voyage ")

        assertThat(list).containsExactly("voyage", "phare").inOrder()
    }

    @Test
    fun `one letter is not a search`() {
        assertThat(RecentSearchesRepository.merged(listOf("phare"), "v")).containsExactly("phare")
    }

    @Test
    fun `six at most, the oldest dropped`() {
        val six = listOf("a1", "a2", "a3", "a4", "a5", "a6")

        assertThat(RecentSearchesRepository.merged(six, "new"))
            .containsExactly("new", "a1", "a2", "a3", "a4", "a5").inOrder()
    }
}

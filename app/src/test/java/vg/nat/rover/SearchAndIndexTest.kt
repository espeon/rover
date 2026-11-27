package vg.nat.rover

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndIndexTest {
    @Test fun searchMatchesRenamedAndOriginalLabelsIgnoringCaseAndAccents() {
        assertTrue(matchesSearch("cafe", "Café", "Books"))
        assertTrue(matchesSearch("BOOK", "Café", "Books"))
        assertTrue(matchesSearch("", "Café", "Books"))
        assertFalse(matchesSearch("map", "Café", "Books"))
    }

    @Test fun hiddenAppsAreIncludedOnlyInAnActiveSearchWhenEnabled() {
        assertFalse(searchIncludes(hidden = true, includeHidden = false, query = "book"))
        assertFalse(searchIncludes(hidden = true, includeHidden = true, query = ""))
        assertTrue(searchIncludes(hidden = true, includeHidden = true, query = "book"))
        assertTrue(searchIncludes(hidden = false, includeHidden = false, query = ""))
    }

    @Test fun indexPointsToThePageOfTheFirstMatchingLabel() {
        val labels = listOf("1Password", "Alpha", "Apple", "Beta", "Bravo", "Charlie", "Éclair")
        assertEquals(linkedMapOf("#" to 0, "A" to 0, "B" to 1, "C" to 1, "É" to 2), letterPages(labels, 3, Locale.ENGLISH))
        assertEquals(emptyMap<String, Int>(), letterPages(emptyList(), 3, Locale.ENGLISH))
    }
}

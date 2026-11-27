package vg.nat.rover

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class TypographyTest {
    @Test fun caseTransformsRespectTheCurrentLocale() {
        assertEquals("istanbul", applyTextCase("Istanbul", "lower", Locale.ENGLISH))
        assertEquals("İSTANBUL", applyTextCase("istanbul", "upper", Locale.forLanguageTag("tr")))
        assertEquals("Hello World", applyTextCase("hELLO WORLD", "title", Locale.ENGLISH))
        assertEquals("MiXeD", applyTextCase("MiXeD", "asIs", Locale.ENGLISH))
    }
}

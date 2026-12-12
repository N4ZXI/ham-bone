package app.hambone

import app.hambone.data.fullNameFromFcc
import org.junit.Assert.assertEquals
import org.junit.Test

class NameFormatTest {

    @Test
    fun fccNameBecomesFirstMiddleLast() {
        assertEquals("John Q Smith", fullNameFromFcc("SMITH, JOHN Q"))
        assertEquals("John Smith", fullNameFromFcc("SMITH, JOHN"))
        assertEquals("Mary Ann Van Der Berg", fullNameFromFcc("VAN DER BERG, MARY ANN"))
    }

    @Test
    fun apostrophesAndHyphensKeepTheirCapitals() {
        assertEquals("Mary O'Brien", fullNameFromFcc("O'BRIEN, MARY"))
        assertEquals("Jean-Luc Picard", fullNameFromFcc("PICARD, JEAN-LUC"))
    }

    @Test
    fun aNameWithoutACommaIsKeptAsOneName() {
        assertEquals("John Smith", fullNameFromFcc("John Smith"))
        assertEquals("Smith", fullNameFromFcc("Smith"))
        assertEquals("", fullNameFromFcc(""))
        assertEquals("", fullNameFromFcc("   "))
    }
}

package app.hambone

import app.hambone.data.VecDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VecDirectoryTest {

    @Test
    fun matchesArlTags() {
        val info = VecDirectory.find("ARRL/VEC")
        assertEquals("ARRL/VEC", info.name)
        assertTrue(info.links.any { it.url.contains("arrl.org") })
        assertTrue(info.becomeVe.contains("18"))
    }

    @Test
    fun matchesW5yiAndLaurelTags() {
        assertEquals("W5YI VEC", VecDirectory.find("W5YI VEC").name)
        assertEquals("Laurel VEC", VecDirectory.find("LAUREL VEC").name)
    }

    @Test
    fun matchesGreaterLaAndSandarcTags() {
        assertEquals("Greater LA VEC (GLAARG)", VecDirectory.find("Greater LA VEC").name)
        assertEquals("SANDARC VEC", VecDirectory.find("SANDARC VEC").name)
    }

    @Test
    fun otherTagsGetGeneralEntryWithFccList() {
        val info = VecDirectory.find("Some Other VEC")
        assertEquals("Some Other VEC", info.name)
        assertTrue(info.links.any { it.url.contains("fcc.gov") })
        assertTrue(info.about.contains("FCC"))
    }

    @Test
    fun everyEntryHasContactAndVeText() {
        for (name in VecDirectory.knownNames()) {
            val info = VecDirectory.find(name)
            assertTrue(name, info.contact.isNotEmpty())
            assertTrue(name, info.becomeVe.isNotBlank())
            assertTrue(name, info.links.isNotEmpty())
        }
    }
}

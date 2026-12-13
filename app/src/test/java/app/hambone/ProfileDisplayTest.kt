package app.hambone

import app.hambone.data.Profile
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileDisplayTest {

    @Test
    fun classLettersFollowTheCallSign() {
        assertEquals("KD4LDX/T", Profile(name = "Ann", call = "KD4LDX", licenseClass = "Technician").callWithClass)
        assertEquals("N4ZXI/G", Profile(name = "Bruce", call = "N4ZXI", licenseClass = "General").callWithClass)
        assertEquals("N4ZXI/A", Profile(name = "Bruce", call = "N4ZXI", licenseClass = "Advanced").callWithClass)
        assertEquals("N4ZXI/AE", Profile(name = "Bruce", call = "N4ZXI", licenseClass = "Amateur Extra").callWithClass)
        assertEquals("WN4ZXI/N", Profile(name = "Bruce", call = "WN4ZXI", licenseClass = "Novice").callWithClass)
    }

    @Test
    fun unknownOrMissingClassGivesTheBareCall() {
        assertEquals("N4ZXI", Profile(call = "N4ZXI").callWithClass)
        assertEquals("N4ZXI", Profile(call = "N4ZXI", licenseClass = "Club").callWithClass)
    }

    @Test
    fun displayJoinsNameAndCall() {
        val profile = Profile(name = "Ann G Orand", call = "KD4LDX", licenseClass = "Technician")
        assertEquals("Ann G Orand - KD4LDX/T", profile.display)
        assertEquals("Ann G Orand", Profile(name = "Ann G Orand").display)
        assertEquals("KD4LDX/AE", Profile(call = "KD4LDX", licenseClass = "Amateur Extra").display)
        assertEquals("No operator set", Profile().display)
    }
}

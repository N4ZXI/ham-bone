package app.hambone

import app.hambone.data.SessionFinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionFinderTest {

    @Test
    fun readsTheSessionList() {
        val page = SessionFinder.parseSearch(LIST_HTML)
        assertEquals(93, page.total)
        assertEquals(2, page.rows.size)
        val first = page.rows[0]
        assertEquals("/exam_sessions/garland-tx-75040-4903-321", first.path)
        assertEquals("Garland TX 75040-4903", first.title)
        assertEquals("01/02/2027", first.date)
        assertEquals("WB9ZPH VE Team-Garland", first.sponsor)
        assertEquals("Freeman Heights Baptist Church", first.locationName)
        assertTrue(first.timeText.startsWith("10:00 AM"))
        assertEquals("Remote / Online", page.rows[1].locationName)
    }

    @Test
    fun readsDetailsContactAndAddress() {
        val url = "https://www.arrl.org/exam_sessions/garland-tx-75040-4903-321"
        val session = SessionFinder.parseDetail(DETAIL_HTML, url, null)
        assertNotNull(session)
        session!!
        assertEquals("Garland TX 75040-4903", session.title)
        assertEquals("Jan 02 2027", session.dateText)
        assertTrue(session.timeText.startsWith("10:00 AM"))
        assertEquals("ARRL/VEC", session.vec)
        assertEquals("Janet G. Crenshaw", session.contactName)
        assertEquals("(972) 302-9992", session.contactPhone)
        assertEquals("wb9zph@gmail.com", session.contactEmail)
        assertEquals("https://hamstudy.org/sessions/wb9zph", session.website)
        assertEquals("Freeman Heights Baptist Church", session.locationName)
        assertEquals("1120 N Garland Ave", session.street)
        assertEquals("Garland, TX 75040-4903", session.cityLine)
        assertFalse(session.remote)
        assertEquals("1120 N Garland Ave, Garland, TX 75040", session.geoQuery)
    }

    @Test
    fun remoteSessionHasNoStreetAddress() {
        val session = SessionFinder.parseDetail(REMOTE_HTML, "https://www.arrl.org/x", null)!!
        assertTrue(session.remote)
        assertNull(session.geoQuery)
        assertEquals("Remote / Online", session.locationName)
        assertEquals("N5FTW.Testing@gmail.com", session.contactEmail)
        assertEquals("Darrell Alan. Carothers", session.contactName)
        assertFalse(session.hasPin)
    }

    @Test
    fun contactWithoutPhoneStillReads() {
        val session = SessionFinder.parseDetail(NO_PHONE_HTML, "https://www.arrl.org/y", null)!!
        assertEquals("Charles R. Dockery", session.contactName)
        assertTrue(session.contactPhone.isBlank())
        assertEquals("chuck@n7uq.com", session.contactEmail)
        assertEquals("LAUREL VEC", session.vec)
        assertEquals("7030 Highway 78", session.street)
        assertEquals("Sachse, TX 75048", session.cityLine)
        assertEquals("7030 Highway 78, Sachse, TX 75048", session.geoQuery)
    }

    @Test
    fun geocodeCacheAvoidsSecondLookup() {
        val cache = MemoryCache()
        cache.put("508 parker rd, wylie, tx 75098", "33.0151,-96.53")
        cache.writes = 0
        val point = SessionFinder.geocode("508 Parker Rd, Wylie, TX 75098", cache)
        assertEquals(33.0151, point!!.first, 0.00001)
        assertEquals(-96.53, point.second, 0.00001)
        assertEquals(0, cache.writes)
    }

    @Test
    fun directionsPointAtThePin() {
        val base = SessionFinder.parseDetail(DETAIL_HTML, "https://www.arrl.org/x", null)!!
        assertNull(SessionFinder.directionsUrl(base))
        val pinned = base.copy(lat = 32.9219818, lon = -96.6480094)
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=32.9219818,-96.6480094",
            SessionFinder.directionsUrl(pinned),
        )
    }

    @Test
    fun searchUrlUsesZipRadiusAndPage() {
        assertEquals(
            "https://www.arrl.org/exam_sessions/search/page:2/Location.zip:76034/Location.area:25/model:Event",
            SessionFinder.searchUrl("76034", 25, 2),
        )
    }

    @Test
    fun readsUsZipFromPostcode() {
        assertEquals("76034", SessionFinder.zipFromPostcode("76034"))
        assertEquals("76034", SessionFinder.zipFromPostcode("76034-1234"))
        assertNull(SessionFinder.zipFromPostcode("SW1A 1AA"))
        assertNull(SessionFinder.zipFromPostcode(null))
    }

    private class MemoryCache : app.hambone.data.GeocodeCache {
        private val map = mutableMapOf<String, String>()
        var writes = 0
        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String) {
            map[key] = value
            writes++
        }
    }

    private companion object {
        const val LIST_HTML = """
            <div class="nav"><span>Results 1 to 2 of 93</span></div>
            <ul>
            <li>
            <h3>
            <p class="sections">Exam Session</p>
            <span>01/02/2027 | </span>
            <a href="/exam_sessions/garland-tx-75040-4903-321" title="Garland TX 75040-4903">Garland TX 75040-4903</a>
            </h3>
            <p>
            <strong>Sponsor:</strong> WB9ZPH VE Team-Garland<br/>
            <strong>Location:</strong> Freeman Heights Baptist Church<br/>
            <strong>Time:</strong> 10:00 AM (Walk-ins allowed) <br/>
            <a href="/exam_sessions/garland-tx-75040-4903-321" title="Learn More"><strong>Learn More</strong></a>
            </p>
            </li>
            <li>
            <h3>
            <p class="sections">Exam Session</p>
            <span>01/03/2027 | </span>
            <a href="/exam_sessions/arlington-tx-76004-9999-32" title="Arlington TX 76004-9999">Arlington TX 76004-9999</a>
            </h3>
            <p>
            <strong>Sponsor:</strong> Unsponsored<br/>
            <strong>Location:</strong> Remote / Online<br/>
            <strong>Time:</strong> 12:00 PM (No Walk-ins / Register or Call ahead) <br/>
            </p>
            </li>
            </ul>
        """

        const val DETAIL_HTML = """
            <h2>
            Garland TX 75040-4903
            </h2>
            <div class="article">
            <p>EXAM SESSION</p> <span>01/02/2027</span>
            <p>
            <strong>Sponsor:</strong> WB9ZPH VE Team-Garland<br/>
            <strong>Date:</strong> Jan 02 2027 <br/>
            <strong>Time:</strong> 10:00 AM		(Walk-ins allowed)
            <br/>
            <strong>Contact:</strong>
            Janet		G.
            	Crenshaw<br/>
            (972) 302-9992<br/>
            <strong>Email:</strong> <a href="mailto:x">&#119;&#98;&#57;&#122;&#112;&#104;&#64;&#103;&#109;&#97;&#105;&#108;&#46;&#99;&#111;&#109;</a><br/>
            <strong>VEC:</strong> <a href="https://www.fcc.gov/x" title="ARRL/VEC">ARRL/VEC</a><br/>
            <strong>Location:</strong>
            Freeman Heights Baptist Church<br/>
            1120 N Garland Ave<br/>
            (Between Walnut &amp; Buckingham)<br/>
            Visit website for more info<br/>
            Garland	 TX		 75040-4903<br/>
            <strong>Website: </strong><a href='https://hamstudy.org/sessions/wb9zph' target='_blank'>https://hamstudy.org/sessions/wb9zph</a>
            </p>
            <div class="clear"></div>
            </div>
        """

        const val REMOTE_HTML = """
            <h2>Arlington TX 76004-9999</h2>
            <div class="article">
            <p>EXAM SESSION</p><span>01/03/2027</span>
            <p>
            <strong>Sponsor:</strong> Unsponsored<br/>
            <strong>Date:</strong> Jan 03 2027 <br/>
            <strong>Time:</strong> 12:00 PM		(No Walk-ins / Register or Call ahead)
            <br/>
            <strong>Contact:</strong>
            Darrell	Alan.
            	Carothers<br/>
            (817) 832-4333<br/>
            <strong>Email:</strong> <a href="mailto:x">N5FTW.Testing@gmail.com</a><br/>
            <strong>VEC:</strong> <a href="https://www.fcc.gov/x" title="Greater LA VEC">Greater LA VEC</a><br/>
            <strong>Location:</strong>
            Remote / Online<br/>
            Remote/ Online<br/>
            Please register via HamStudy.org<br/>
            Arlington TX 76004-9999<br/>
            </p>
            <div class="clear"></div>
            </div>
        """

        const val NO_PHONE_HTML = """
            <h2>Sachse TX 75048</h2>
            <div class="article">
            <p>EXAM SESSION</p><span>01/16/2027</span>
            <p>
            <strong>Sponsor:</strong> W5SRA Amateur Radio Club<br/>
            <strong>Date:</strong> Jan 16 2027 <br/>
            <strong>Time:</strong> 9:00 AM		(Walk-ins allowed)
            <br/>
            <strong>Contact:</strong>
            Charles	R.
            	Dockery<br/>
            <strong>Email:</strong> <a href="mailto:x">chuck@n7uq.com</a><br/>
            <strong>VEC:</strong> <a href="https://www.fcc.gov/x" title="LAUREL VEC">LAUREL VEC</a><br/>
            <strong>Location:</strong>
            North Pointe Church<br/>
            7030 Highway 78<br/>
            Sachse TX 75048<br/>
            <strong>Website: </strong><a href='https://ham.study/sessions/laurel/75048/inperson' target='_blank'>https://ham.study/sessions/laurel/75048/inperson</a>
            </p>
            <div class="clear"></div>
            </div>
        """
    }
}

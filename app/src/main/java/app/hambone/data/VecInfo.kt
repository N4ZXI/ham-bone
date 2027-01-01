package app.hambone.data

import java.util.Locale

/** One link in a VEC info panel. */
data class VecLink(val label: String, val url: String)

/** What a VEC is, how to contact it and how to become a VE with it. */
data class VecInfo(
    val name: String,
    val keys: List<String>,
    val about: String,
    val contact: List<String>,
    val becomeVe: String,
    val links: List<VecLink>,
)

/**
 * Details for the VEC tags (coordinator names) that appear on ARRL exam
 * session listings. Facts come from each VEC's own web pages and the FCC list
 * of Volunteer Examiner Coordinators. Any other tag gets a general entry with
 * the FCC list link.
 */
object VecDirectory {

    private const val FCC_LIST =
        "https://www.fcc.gov/wireless/bureau-divisions/mobility-division/amateur-radio-service/volunteer-examiner-coordinators"

    private val entries: List<VecInfo> = listOf(
        VecInfo(
            name = "ARRL/VEC",
            keys = listOf("arrl"),
            about = "ARRL VEC is the Volunteer Examiner Coordinator of the American " +
                "Radio Relay League and the largest VEC in the US. A VEC is an " +
                "organization approved by the FCC to accredit Volunteer Examiners " +
                "(VEs), coordinate exam sessions and send exam results to the FCC. " +
                "ARRL VEC teams give exams for new licenses and for upgrades.",
            contact = listOf(
                "ARRL VEC, 225 Main St, Newington, CT 06111",
                "Phone: 1-860-594-0300 (VEs toll free: 1-800-927-7583)",
                "Fax: 1-860-594-0339",
                "Email: vec@arrl.org",
            ),
            becomeVe = "You must be 18 or older, hold a General, Advanced or Extra " +
                "class license, and never have had your license suspended or revoked. " +
                "Read the ARRL Volunteer Examiner Manual, chapter 2. Complete the ARRL " +
                "VE application form and its open-book review (40 questions). Email, " +
                "fax or mail the form to ARRL VEC. If another VEC already accredited " +
                "you, send a copy of that accreditation instead of the review. The VE " +
                "badge and certificate arrive in 3 to 4 weeks.",
            links = listOf(
                VecLink("ARRL VE program", "https://www.arrl.org/volunteer-examiners"),
                VecLink("How to become an ARRL VE", "https://www.arrl.org/become-an-arrl-ve"),
                VecLink("Email ARRL VEC", "mailto:vec@arrl.org"),
            ),
        ),
        VecInfo(
            name = "W5YI VEC",
            keys = listOf("w5yi"),
            about = "W5YI-VEC (W5YI Licensing Services Inc.) is one of the largest VECs " +
                "in the US and calls itself the full service VEC. It coordinates " +
                "amateur radio exams and also handles license renewals, address " +
                "changes, club calls and special event calls. Its VE program is built " +
                "on teams: each new VE joins and trains with a VE team.",
            contact = listOf(
                "W5YI-VEC, P.O. Box 260916, Plano, TX 75025-0916",
                "Phone: 972-412-5221",
                "Email: vec@w5yi-vec.org",
            ),
            becomeVe = "You must hold a General, Advanced or Extra class license; Extra " +
                "class is preferred so the team can test all classes. Read the W5YI VE " +
                "Manual and FCC Part 97 Subpart F first. A team must sponsor you: talk " +
                "to a W5YI team leader (Contact VE, CVE) near you. If the team sponsors " +
                "you, they give you the VE application; the CVE signs it and sends it " +
                "to W5YI. There is no test for new W5YI VEs.",
            links = listOf(
                VecLink("W5YI-VEC website", "https://w5yi-vec.org"),
                VecLink("How to become a W5YI VE", "https://w5yi.org/index.php/new-ve"),
                VecLink("Email W5YI-VEC", "mailto:vec@w5yi-vec.org"),
            ),
        ),
        VecInfo(
            name = "Laurel VEC",
            keys = listOf("laurel"),
            about = "Laurel VEC is the VEC of the Laurel Amateur Radio Club (LARC), " +
                "based in Tucson, Arizona, and established in 1984. It has more than " +
                "250 VE teams across the US. Laurel VEC exams are free: its teams may " +
                "not charge a fee for any license service.",
            contact = listOf(
                "Laurel VEC, 5287 W Belmont Rd, Tucson, AZ 85743",
                "Chairman: Diane Zimmerman, AA3OF",
                "Phone: 520-664-5070",
                "Email: dzimmerman@behindtheblack.com",
            ),
            becomeVe = "You must be 18 or older, hold a General, Advanced or Extra class " +
                "license, and never have had your license suspended or revoked. Laurel " +
                "VEC does not accredit a person who asks alone: find a Laurel VE team " +
                "near you and ask to join it. The team leader sends the request for " +
                "accreditation. To start a new team or move a team to Laurel VEC, " +
                "contact the Regional Coordinator for your call area. Teams must run at " +
                "least 3 sessions each year and charge no fees.",
            links = listOf(
                VecLink("Laurel VEC website", "https://larc-vec.org"),
                VecLink("How to become a Laurel VE", "https://larc-vec.org/becomeve.php"),
                VecLink("Find a Laurel team", "https://laurelvec.com/?pg=teams"),
                VecLink("Join or start a team", "https://larc-vec.org/join.php"),
            ),
        ),
        VecInfo(
            name = "Greater LA VEC (GLAARG)",
            keys = listOf("glaarg", "greater la", "greater los angeles"),
            about = "The Greater Los Angeles Amateur Radio Group (GLAARG) VEC is a " +
                "nonprofit exam group formed in 1984. It is one of the 14 VECs " +
                "recognized by the FCC and was one of the first to give exams online " +
                "(remote). It is a testing organization, not a radio club. The exam " +
                "fee is $10 for remote and in-person exams. The fee is waived for " +
                "minors, students under 25 with ID, active military, veterans, and " +
                "GLAARG VEs upgrading to Extra.",
            contact = listOf(
                "Email: vec@glaarg.org (VEC Chairperson)",
                "Accreditation: acc@glaarg.org (Bryan Fridlund, W4SCE)",
                "General: info@glaarg.org",
                "Phone: 661-480-5227",
                "1401 21st Street, Suite R, Sacramento, CA 95811",
            ),
            becomeVe = "You must be 18 or older and hold a General, Advanced or Extra " +
                "class license. Read FCC Part 97 Subpart F and the GLAARG VE Manual. " +
                "Apply with the GLAARG VE accreditation form (link below). A sponsor " +
                "or mentor is part of the process: you can name a GLAARG session " +
                "manager or team you plan to work with. GLAARG checks your name, call " +
                "sign and class against the FCC database, then emails your certificate " +
                "and VE number. A verified ExamTools account is needed to work sessions.",
            links = listOf(
                VecLink("GLAARG website", "https://glaarg.org"),
                VecLink("Become a GLAARG VE", "https://glaarg.org/welcome/ve-accreditation-application"),
                VecLink("Contact GLAARG", "https://glaarg.org/about/contact-us"),
                VecLink("Email GLAARG accreditation", "mailto:acc@glaarg.org"),
            ),
        ),
        VecInfo(
            name = "SANDARC VEC",
            keys = listOf("sandarc", "san diego"),
            about = "SANDARC VEC is the Volunteer Examiner Coordinator of the San Diego " +
                "County Amateur Radio Council, Inc., in San Diego, California. It has " +
                "given amateur radio exams since 1958. Exams are free, both online " +
                "(worldwide) and in person in San Diego County.",
            contact = listOf(
                "San Diego County Amateur Radio Council, PO Box 26903, San Diego, CA 92196",
                "Phone: 619-215-1886",
                "Email: vec@sandarc.org",
                "Online exam requests: exams@sandarc.org",
            ),
            becomeVe = "You must hold a General, Advanced or Extra class license. SANDARC " +
                "accredits VEs through a team, not a person alone: join an existing " +
                "SANDARC VE team, or start a team. The team leader sends the request " +
                "for accreditation. Read the SANDARC VE manual first (link below).",
            links = listOf(
                VecLink("SANDARC website", "https://sandarc.org"),
                VecLink("Become a SANDARC VE", "https://vec.sandarc.org/manual/start-a-team/Accrediting-a-VE/"),
                VecLink("Start a team", "https://vec.sandarc.org/manual/start-a-team/Start-A-New-Team/"),
                VecLink("SANDARC VE manual", "https://vec.sandarc.org/manual/"),
            ),
        ),
    )

    /** Info for a session's VEC tag. Unknown tags get a general entry. */
    fun find(vec: String): VecInfo {
        val tag = vec.trim()
        val lower = tag.lowercase(Locale.US)
        entries.firstOrNull { entry -> entry.keys.any { lower.contains(it) } }?.let { return it }
        return VecInfo(
            name = tag.ifBlank { "VEC" },
            keys = emptyList(),
            about = "A Volunteer Examiner Coordinator (VEC) is an organization approved " +
                "by the FCC to accredit Volunteer Examiners (VEs), coordinate amateur " +
                "radio exam sessions and send exam results to the FCC. The FCC lists " +
                "every VEC. This app has no extra details for this VEC; use the links " +
                "below to find it.",
            contact = listOf("See the FCC list of VECs for the contact details of this VEC."),
            becomeVe = "To become a VE you must be 18 or older, hold a General, Advanced " +
                "or Extra class license, and never have had your license suspended or " +
                "revoked. Contact a VEC or a local VE team to ask about accreditation.",
            links = listOf(
                VecLink("FCC list of VECs", FCC_LIST),
                VecLink(
                    "List a session under another VEC",
                    SessionFinder.NON_ARRL_REGISTER_URL,
                ),
            ),
        )
    }

    /** Names of the VECs that have their own entry. */
    fun knownNames(): List<String> = entries.map { it.name }
}

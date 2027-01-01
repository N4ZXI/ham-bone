# Ham Bone

**Bone up on your ham radio exam.**

Ham Bone is an Android app that makes amateur radio practice examinations from
the current NCVEC question pools, exactly the way a real exam is built:

- Technician 2026–2030 (Element 2, 35 questions, 26 to pass)
- General 2023–2027 (Element 3, 35 questions, 26 to pass)
- Amateur Extra 2024–2028 (Element 4, 50 questions, 37 to pass)

## Download

Download the signed APK: [HamBone-1.7.6.apk](https://github.com/N4ZXI/ham-bone/releases/download/v1.7.6/HamBone-1.7.6.apk)
(8.4 MB). It is also in this repository at `dist/HamBone-1.7.6.apk`, and on the
[v1.7.6 release page](https://github.com/N4ZXI/ham-bone/releases/tag/v1.7.6).
Older versions are on their own releases: [1.7.5](https://github.com/N4ZXI/ham-bone/releases/tag/v1.7.5),
[1.7.4](https://github.com/N4ZXI/ham-bone/releases/tag/v1.7.4),
[1.7.3](https://github.com/N4ZXI/ham-bone/releases/tag/v1.7.3),
[1.7.2](https://github.com/N4ZXI/ham-bone/releases/tag/v1.7.2),
[1.7.1](https://github.com/N4ZXI/ham-bone/releases/tag/v1.7.1),
[1.7.0](https://github.com/N4ZXI/ham-bone/releases/tag/v1.7.0),
[1.6.7](https://github.com/N4ZXI/ham-bone/releases/tag/v1.6.7),
[1.6.6](https://github.com/N4ZXI/ham-bone/releases/tag/v1.6.6),
[1.6.5](https://github.com/N4ZXI/ham-bone/releases/tag/v1.6.5),
[1.6.4](https://github.com/N4ZXI/ham-bone/releases/tag/v1.6.4),
[1.6.3](https://github.com/N4ZXI/ham-bone/releases/tag/v1.6.3),
[1.6.2](https://github.com/N4ZXI/ham-bone/releases/tag/v1.6.2),
[1.6.1](https://github.com/N4ZXI/ham-bone/releases/tag/v1.6.1),
[1.6.0](https://github.com/N4ZXI/ham-bone/releases/tag/v1.6.0),
[1.5.0](https://github.com/N4ZXI/ham-bone/releases/tag/v1.5.0),
[1.4.0](https://github.com/N4ZXI/ham-bone/releases/tag/v1.4.0),
[1.3.0](https://github.com/N4ZXI/ham-bone/releases/tag/v1.3.0),
[1.2.0](https://github.com/N4ZXI/ham-bone/releases/tag/v1.2.0),
[1.1.0](https://github.com/N4ZXI/ham-bone/releases/tag/v1.1.0),
[1.0.0](https://github.com/N4ZXI/ham-bone/releases/tag/v1.0.0).

Android 8.0 (API 26) or later. The app works offline after the first start,
because a starter copy of every pool and figure is inside the APK.

## Updates

The start screen shows the version number under the logo. When it opens, the
app quietly checks GitHub for a newer release. If there is one, a slow blue
glow pulses around the logo and a blue line says which version is available.
Tap the logo to download it. The app downloads the APK and opens the Android
installer. Android asks once for permission to install unknown apps for Ham
Bone; allow it, then tap Install. If the release is not newer than the
installed version, the app says so and downloads nothing.

## What the app does

- **Welcome and setup.** Enter your name and call sign. "Look up" reads
  the FCC licence database and shows the licence holder, class, location,
  status, expiry and any GMRS call sign held under the same FRN. The app shows
  the operator as `Ann G Orand - KD4LDX/T`: the name, then the call sign with
  its licence class after the slash (N, T, G, A or AE).
- **Question pools.** Each pool carries the NCVEC release date and its valid
  from / valid until dates. The app shows the days left, warns before a pool
  expires, and downloads a new pool and its figures from
  [N4ZXI/ham-bone-pools](https://github.com/N4ZXI/ham-bone-pools) when the
  NCVEC publishes one. Pools and figures are stored on the phone.
- **Seeded tests.** A seed of 1 to 999999 builds the test. The same seed and
  the same pool give the same questions, in the same order, on every device.
  The number of questions per subelement is taken from the NCVEC syllabus, so
  a Technician or General test has 35 questions and an Extra test has 50.
- **Practice.** An endless drill that keeps a running hit / miss score and
  shows the correct answer after each question.
- **Mock exam.** The same test the app would print, with no feedback and no
  scoring until you finish. Then it gives a pass / fail result and a review.
- **Exam clock.** Choose 30, 60 or 90 minutes (or no clock) for the mock exam.
  The test shows the time left on every question. At zero the test closes
  itself, and questions with no answer count as wrong. The result shows the
  time it took.
- **History.** Every finished mock exam and every practice drill is saved for
  that operator, with the date, test, seed, score and time. A summary shows
  tests taken, passes, best and average score, and practice accuracy. Switch
  operator (call sign or name) and you get that operator's own history. The
  history is stored on the phone only, and you can clear it.
- **Test sessions.** Pick a radius (25, 50 or 100 miles), enter a ZIP code,
  or tap "GPS Find Zip" to fill the ZIP code from the device position, all on
  one line. The GPS button does not start a search; tap "Find test sessions"
  when the ZIP code is ready. While the list loads, a progress bar shows
  the current step and the total (for example 19 / 24). The total is the real
  number of sessions found; the app loads every session it finds. The list comes from the ARRL exam session
  finder (arrl.org), which includes ARRL/VEC, W5YI VEC and other volunteer
  examiners, with date, time, sponsor, place and contact name, phone and email.
  In-person sessions appear as pins on a map; tap a pin or a session to see the
  contact details, and "Directions in Google Maps" opens standard driving
  directions to that place. Online sessions are marked and have no pin. The app
  asks for location permission only when you tap the current-location button.
  The map uses OpenStreetMap tiles (no Google account or key is needed) and the
  Photon / Nominatim geocoders turn street addresses into map points. Tap the
  VEC tag on a session (for example `ARRL/VEC`, `W5YI VEC`, `LAUREL VEC`) to see
  what that Volunteer Examiner Coordinator is, its contact details, how to
  become a VE with it, and links to its website and VE application page. Entries
  exist for ARRL, W5YI, Laurel, Greater LA (GLAARG) and SANDARC; other VEC tags
  get a general entry with the FCC list of VECs.

  **Where the list comes from, and how to list a test center.** The app reads
  the public ARRL exam session search at
  <https://www.arrl.org/find-an-amateur-radio-license-exam-session>. A VE team
  that wants its own session on that list registers it with ARRL VEC at
  <https://www.arrl.org/register-an-amateur-radio-license-exam-session>, or,
  under another VEC (W5YI, Laurel, GLAARG and others), at
  <https://www.arrl.org/non-arrl-exam-session-registration>. New sessions usually
  appear on the list in 7 to 10 business days. The same text and links are on
  the Test sessions screen in the app.
- **Print.** Two separate print jobs, each page with a header that shows the
  date, seed, test and operator name / call:
  - the test booklet, with answer boxes (and marked answers for a completed
    test);
  - the instructor answer key, with the correct letter, the full answer text,
    and the candidate's answer when the test is finished.

  A test prints with a cover sheet first, laid out as a form: the applicant's
  full name (from the FCC record when the typed name is short), the call sign
  with its class and date (a licence that expired less than two years ago is
  marked as still renewable), the date, the test and pool, the seed, the pass
  mark, the time allowed, and the rules for the   candidate (including "do not start until the Volunteer Examiner tells you"). The foot of the cover
  has the candidate signature and start and finish times, and the bottom left
  has three Volunteer Examiner signature lines, each with a VE ID line. One blank sheet for scratch
  work follows the cover, then the booklet.

  A blank test prints as one job: the cover, the blank sheet, the booklet, then
  a page that says "This page intentionally left blank", then the instructor
  answer key. The key pages have their own header and footer, so they are never
  mistaken for test pages.

  The key is laid out in two columns and always fits on one page, up to the 50
  answers of an Extra test. The type size shrinks to make it fit.

  Each question stays whole: the question, its figure and its four answers are
  never split over two pages. If the block does not fit in the space left, the
  next page starts first. If a question is taller than a page, its figure is
  made smaller so the question and the answers still share one page.
- **Figures.** Diagrams come from the NCVEC pool files and are shown in the
  app and in the printed pages.

## Exam clock and history

The FCC sets no time limit for the written elements (47 CFR 97.503). The
Volunteer Examiner team runs the session at its own pace, and most teams give
about 30 minutes for each element. Ham Bone keeps a clock for the mock exam so
you can practise under a limit. The default is 60 minutes. Practice drills have
no clock.

History is one list per operator, keyed by call sign, or by name when there is
no call sign. It is stored on the phone in the app's private storage, capped at
200 records per operator.

## Seed and reproducibility

The generator uses `java.util.Random`, whose sequence is fixed by the Java
specification. It shuffles each subelement in question-ID order and takes the
syllabus count. Given the same pool release and the same seed, the test is
identical. A different pool release gives a different test, which is why the
pool name and release date are printed in the header.

## Lookup sources

`gmrs.app` runs its licence database inside the browser (SQLite/WASM), so it
has no server API. Ham Bone uses the same FCC ULS records through two small
public JSON services:

1. `opencallbook.com/api/v1/licenses/{call}` — includes the GMRS licences held
   under the same FRN, like gmrs.app.
2. `callook.info/{call}/json` — fallback.

No account or key is needed. If the lookup fails, you can type your details by
hand.

## Build

Requirements: JDK 17 or 21, Android SDK platform 35.

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # needs keystore.properties, see below
./gradlew testDebugUnitTest    # pool shape, seed determinism, figures
```

Release signing:

```properties
# keystore.properties (not committed)
storeFile=keystore/ham-bone.jks
storePassword=...
keyAlias=ham-bone
keyPassword=...
```

## Question pool data

The pool repository is [N4ZXI/ham-bone-pools](https://github.com/N4ZXI/ham-bone-pools).
It holds the JSON pools, the NCVEC figures, and `tools/build_pools.py`, which
rebuilds everything from the official NCVEC `.docx` files. Questions are
public domain, released by the NCVEC Question Pool Committee.

The `question-pools/` folder in this workspace is that repository. It is not
part of this git repository.

## Notes and limits

- Printing goes through the Android print service (a printer, or "Save as
  PDF"). Page headers repeat on every page.
- The app is a study aid. It does not replace an FCC examination session, and
  it does not connect to the FCC to file anything.
- Only the operator profile, history and pool copies are stored, both on the
  phone. Nothing is sent anywhere except the call-sign lookup, the pool
  download, the ARRL session search (with street addresses sent to the Photon
  or Nominatim geocoder), the ZIP lookup of the device position (sent to the same
  geocoders when you use the current-location button) and OpenStreetMap map
  tiles.

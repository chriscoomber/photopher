# Where these images come from

Both files were **made by the Photopher project** with the fixture maker
(`.\gradlew :media:makeFixtures`, source in `media/src/fixtureMaker/`), the same way as the test
fixtures in `media/src/test/resources/fixtures/` (see the `SOURCES.md` there). They show a drawn
scene (sky, ground and a sun disc at the top-left; no person, place or private date). Licence: MIT,
the project's own. They are listed in `licences/bundled-parts.json`.

Both are stored a quarter turn from upright and say so, each by its own format's rule, so the skeleton
window proves both rules: the sun must appear top-left when they are shown.

| File | Content | Recorded details |
|---|---|---|
| `sample-jpeg.jpg` | scene stored for EXIF orientation 6 (rotated a quarter turn anticlockwise), Exif orientation 6 | date 2024:05:18 10:30:00, make "Photopher", model "Sample JPEG" |
| `sample-heic.heic` | scene stored for orientation 6, container rotation 6, Exif orientation 6 given, no thumbnail | date 2023:08:02 16:45:00, make "Photopher", model "Sample HEIC" |

Both are removed with the skeleton, by the first feature that shows a real screen.

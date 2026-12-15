# Where these images come from

Every file in this folder was **made by the Photopher project** with the fixture maker
(`.\gradlew :media:makeFixtures`, source in `media/src/fixtureMaker/`). The maker draws known
pictures itself with Skia (shapes only: no person, no place, no private date), writes JPEG, PNG and
WebP with Skia's encoders and a hand-written Exif block, and writes HEIC through libheif's encoding
API with the kvazaar HEVC encoder (a development-only build, never shipped). Licence: MIT, the
project's own, like the rest of the repository. The output is deterministic: running the maker
again gives the same bytes.

Two drawn pictures are used:

- **Quadrant pattern**, upright 512 x 256: top-left red, top-right green, bottom-left blue,
  bottom-right yellow. Every colour is different, so any wrong rotation or mirroring changes what a
  quadrant shows.
- **Scene**, upright 1600 x 1200: sky above y = 720, ground below, and a yellow sun disc at the
  top-left (centre 400, 300), so a mirrored or turned picture is obvious.

"Stored for orientation n" means the stored pixels are the upright picture drawn through the inverse
of that EXIF orientation, so a reader that applies the orientation shows the upright picture.

| File | Content | Recorded details |
|---|---|---|
| `formats/pattern-lower.jpg`, `formats/pattern-upper.JPG` | quadrant pattern, orientation 1 | date 2021:06:15 14:30:00, make "Photopher", model "Fixture One" |
| `formats/pattern-lower.png`, `formats/pattern-upper.PNG` | quadrant pattern | none |
| `formats/pattern-lower.webp`, `formats/pattern-upper.WEBP` | quadrant pattern | none |
| `formats/pattern-lower.heic`, `formats/pattern-upper.HEIC` | quadrant pattern, orientation 1, no thumbnail | as the JPEG |
| `formats/png-named-as.jpg` | the PNG's bytes under a `.jpg` name | none |
| `orientation/orientation-1.jpg` ... `orientation-8.jpg` | quadrant pattern stored for EXIF orientation n | orientation n; date 2021:06:15 14:30:00; make "Photopher", model "Fixture One" |
| `orientation/heic-container-rotation.heic` | quadrant pattern stored for orientation 6, container rotation 6, Exif orientation 6 given | as the JPEG, orientation 6 |
| `heic/with-thumbnail.heic` | scene, orientation 1, 320-box thumbnail (320 x 240) | date 2022:03:01 09:00:00, make "Photopher", model "Fixture Two" |
| `heic/rotated-with-thumbnail.heic` | scene stored for orientation 6, container rotation 6 on the image and its 320-box thumbnail, Exif orientation 6 given | as `with-thumbnail.heic`, orientation 6 |
| `problems/truncated.jpg` | first 60% of `formats/pattern-lower.jpg` | whole header |
| `problems/empty.jpg` | 0 bytes | none |
| `problems/random-bytes.jpg` | 4096 seeded random bytes (seed 20261215), first byte forced to 0x00 | none |
| `problems/broken.heic` | first 50% of `formats/pattern-lower.heic` | none |
| `details/no-date.jpg` | quadrant pattern | make "Photopher", model "Fixture One", no date |
| `details/make-without-model.jpg` | quadrant pattern | date 2021:06:15 14:30:00, make "Photopher", no model |

libheif may rewrite the Exif orientation it stores for a HEIC; the tests do not depend on it.

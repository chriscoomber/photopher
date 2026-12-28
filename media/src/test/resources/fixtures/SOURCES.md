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

**`filter/`** holds the images the photo filter is tested on. They are drawn too (a yellow disc on blue, or on
nothing where "see-through"; stripes where "palette"), and are named, sized and marked the way real devices and
programs do it. `camera/` must be photos, `clear/` must be left out, and `doubt/` is what the filter can't be sure of.

| File | Content | Recorded details |
|---|---|---|
| `filter/camera/small.jpg`, `small.png`, `small.webp` | 48 x 48 (the PNG see-through) | date 2024:01:02 10:15:30, make "Photopher", model "Fixture One" |
| `filter/camera/aperture-only.jpg` | 48 x 48 | aperture f/2.8 only |
| `filter/clear/favicon.png`, `toolbar-icon.png`, `icon-128.png` | 32, 48 and 128 square, see-through but for the first | none |
| `filter/clear/icon-few-colours.png` | 192 x 192, palette | none |
| `filter/clear/button.webp`, `divider.jpg` | 88 x 31, 900 x 4 | none |
| `filter/clear/STK-20240102-WA0003.webp` | 512 x 512 see-through, named as a messaging app's sticker | none |
| `filter/clear/IMG_0042.PNG` | 1170 x 2532, as an iPhone's screenshot | date, and the Exif comment "Screenshot" |
| `filter/clear/plan of the garden.png` | 1440 x 900, as a Mac's screenshot, renamed | the XMP comment "Screenshot" |
| `filter/clear/Screenshot (12).png`, `Screenshot_20240102-101530.jpg` | 1920 x 1080 and 1080 x 2340, named as Windows and Android do | none |
| `filter/doubt/IMG-20240102-WA0001.jpg`, `signal-2024-01-02-101530.jpeg` | 1600 x 1200 and 1536 x 2048, named as messaging apps do | none |
| `filter/doubt/scan0001.jpg`, `scan0002.png` | 1240 x 1754, the PNG with a palette | none |
| `filter/doubt/holiday-edited.png`, `holiday-cropped.jpg` | 1600 x 1200 see-through, 700 x 700 | none |
| `filter/doubt/IMG_0043.PNG`, `Bildschirmfoto 2024-01-02 101530.png` | screenshots with no clear sign | none |
| `filter/doubt/logo.png`, `banner.jpg` | web graphics, 800 x 600 see-through and 728 x 90 | none |
| `filter/doubt/round-portrait.png`, `cut-out.png` | 200 and 500 square, see-through, as pictures cut out of photos | none |
| `filter/doubt/icon-512.png` | 512 square, see-through, as an app's icon | none |
| `filter/doubt/holiday-square.png`, `holiday-small.png`, `holiday-thumbnail.png` | 400 x 400, 250 x 180 and 200 x 200, solid, saved with a transparency channel as some programs always do | none |

libheif may rewrite the Exif orientation it stores for a HEIC; the tests do not depend on it.

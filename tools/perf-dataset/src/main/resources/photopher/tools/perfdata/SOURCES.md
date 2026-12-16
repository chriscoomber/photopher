# HEIC template

`heic-template.heic` is the file the performance test library copies, with its date, make and model
rewritten in place. It was made by the project with the fixture maker (`:media:makeHeicTemplate`),
from a picture drawn by the project's own texture code, so no one else's picture is in it. Licence: MIT,
like the rest of the project.

- Made on 2026-12-16.
- Picture: 4032 x 3024, stored as a grid of 512 x 512 tiles (as phones store large photos).
- Encoded at quality 50: the texture is noisy, and quality 85 gave 7.8 MB, far more than a phone photo.
- Embedded thumbnail: bounding box 320 (short side 240).
- Exif: DateTimeOriginal 2024-01-01 12:00:00, Make "Photopher Template Camera Maker", Model "Photopher Template Phone Model."; no orientation, no XMP.

Making it again changes the file, so it also needs a new generator version.

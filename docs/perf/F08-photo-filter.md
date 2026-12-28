# F08 photo filter: measured timings

The owner's `perfReport` runs for F08, both editions, copied unchanged from each run's
`report.txt`. From F08 on, the first scan judges every image, and left-out images get no preview.
This is the owner check for acceptance criterion 19 (CHG-02).

| | |
|---|---|
| Date | 2026-12-28 |
| Code | `feature/F08-leave-out-non-photos` before merge |
| Machine | The development machine: AMD Ryzen 5 7600X, Windows 11, limited to 2 cores (mask `3C`) |
| Library | Generated, 10,000 files, seed 1, generator version 1, 12 MP photos |
| Command | `.\gradlew :app-standard:perfReport -PperfTarget=<folder>` (and `:app-ai:perfReport`) |
| Antivirus | Reported as unknown: the run has no administrator rights to read the exclusion list |

## Read these with care

- **Criterion 19 passes.** Compared with the F05 runs, on the same library:

  | | Standard, F05 | Standard, F08 | AI, F05 | AI, F08 |
  |---|---|---|---|---|
  | First scan, per file | 7.5 ms | 6.9 ms | 20.0 ms | 16.9 ms |
  | Rescan with no changes, scaled to 50,000 | 4.5 s | 4.0 s | 5.2 s | 4.1 s |
  | Rescan after changes, scaled to 50,000 | 6.5 s | 7.2 s | 10.1 s | 8.6 s |

  The standard edition's rescan after changes is 0.7 s slower, against a limit of 300 s. It is one
  run of each, so it is taken as ordinary variation.
- **Part of the first scan's gain is less work, not faster work**: 220 left-out images get no
  preview, and still count as files read.
- **Left-out images are not opened again.** The rescan with no changes reads 8 files, the damaged
  ones, as before F08.
- **309 of 529 non-photos shown as photos is expected here.** Every generated screenshot is named as
  one and is left out. The generated icons (256 px, on solid white) and web graphics carry none of
  the filter's signs. Most real icons have see-through parts, so this is not a measure of real use.
- **0 photos left out by mistake is weak evidence.** Generated photos are large, so they can't meet
  the size signs. The filter's own fixtures and the owner's check with real pictures test this.

## Standard edition

```text
Run conditions
Edition: standard
Logical processors seen: 4
Logical processors in this process's affinity: 4
Launcher mask: 3C
CPU workers: 3
IO workers: 8
Heap limit: 1024 MB
Java version: 25.0.2
Processor: AMD Ryzen 5 7600X 6-Core Processor
Library seed: 1
File count: 10000
Generator version: 1
Scaled JPEG decoding: offered and used
Library folder indexed: no
Antivirus real-time scanning of the target: unknown (reading the exclusion list needs administrator rights)

Measurements
Walk alone, 9957 files listed: 523 ms
Walk alone, total scaled to 50,000: 2.6 s
First scan: 9957 files found, 9957 read, 9729 new photos, 8 skipped
Photo filter: 0 of 9420 photos left out by mistake, 309 of 529 non-photos shown as photos
First scan, wall time per file: 6.9 ms | target 144 ms; estimate 60 to 100 ms | within target; as estimated
First scan, process CPU per file: 22.0 ms | estimate 139 to 231 ms | as estimated
First scan, total scaled to 50,000: 346 s | target 7,200 s | within target (worked out from 10,000 files, not
    measured)
Peak heap: 414 MB | target 1,024 MB | within target
Peak committed memory: 692 MB
JPEG processors alone, CPU per photo: 23.8 ms | estimate 113 to 188 ms | as estimated
JPEG processors alone, wall time per photo: 7.5 ms
JPEG routes: JPEG_SCALED 500
HEIC processors alone, CPU per photo: 7.8 ms | estimate 375 to 625 ms | as estimated
HEIC processors alone, wall time per photo: 2.3 ms
HEIC routes: HEIC_THUMBNAIL 500
Average stored preview: 18,410 bytes | target 19,000 bytes | within target, little margin
Previews screenful, cold (100 previews): 141.3 ms | target 5,000 ms; estimate under 100 ms | within target;
    slower than estimated (1.4 times)
Previews screenful, warm: 204.6 ms | target 5,000 ms; estimate under 100 ms | within target; slower than
    estimated (2.0 times)
Start-up check plus compact copy: 133.7 ms | estimate under 1,000 ms | as estimated
Compact copy size: 1.5 MB
Rescan with no changes, total scaled to 50,000: 4.0 s | target 300 s; estimate 15 to 45 s | within target; as
    estimated (worked out from 10,000 files, not measured)
Rescan with no changes: 9957 files found, 8 read again
Changed for the next rescan: 50 changed, 25 replaced, 25 deleted, 0 put back
Rescan after changes, total scaled to 50,000: 7.2 s | target 300 s; estimate 57 to 87 s | within target; as
    estimated (worked out from 10,000 files, not measured)
Rescan after changes: 9933 files found, 83 read again, 25 new photos, 25 replaced, 24 marked missing
Photo open JPEG, cold: 50.2 ms | target 10,000 ms; estimate under 500 ms | within target; as estimated
Photo open JPEG, median of the next five: 42.2 ms
Photo open HEIC, cold: 300.0 ms | target 10,000 ms; estimate under 1,500 ms | within target; as estimated
Photo open HEIC, median of the next five: 296.9 ms

Preview quality
Quality 70: 9,753 bytes on average
Quality 71: 9,974 bytes on average
Quality 72: 10,150 bytes on average
Quality 73: 10,399 bytes on average
Quality 74: 10,759 bytes on average
Quality 75: 10,837 bytes on average
Quality 76: 11,139 bytes on average
Quality 77: 11,568 bytes on average
Quality 78: 11,908 bytes on average
Quality 79: 12,179 bytes on average
Quality 80: 12,596 bytes on average
Quality 81: 13,077 bytes on average
Quality 82: 13,511 bytes on average
Quality 83: 14,085 bytes on average
Quality 84: 14,591 bytes on average
Quality 85: 15,165 bytes on average
Quality 86: 15,988 bytes on average
Quality 87: 16,585 bytes on average
Quality 88: 17,594 bytes on average
Quality 89: 18,422 bytes on average
Quality 90: 19,708 bytes on average
Quality 91: 20,855 bytes on average
Quality 92: 22,107 bytes on average
Quality 93: 23,965 bytes on average
Quality 94: 26,347 bytes on average
Quality 95: 28,952 bytes on average
Preview quality in use: 89.
Highest quality with an average of at most 19 KB: 89.

JPEG decoding route
Scaled JPEG decoding offered by Skiko: yes.
12 MP to a preview: full 68.9 ms, scaled 16.7 ms
48 MP to a preview: full 304.4 ms, scaled 68.5 ms
Scaled decoding in use: yes.
First scan if every photo were 48 MP: 29 ms per file | target 144 ms | within target

What this run leaves out
Deleting the previews of photos found missing or replaced is not timed: the app does it after each rescan's
    writes, outside the scan.
Damaged files are read again at every rescan, because nothing records them yet.
"Cold" previews: Photopher's own caches were empty; the operating system's file cache may still hold the
    file.

End
The folder C:\Users\chris\Documents\Photopher perf tests takes 26.4 GB. It is yours to delete when you are
    finished; nothing deletes it automatically.
For steadier timings, exclude C:\Users\chris\Documents\Photopher perf tests from antivirus real-time scanning
    and from search indexing.
```

## AI edition

```text
Run conditions
Edition: ai
Logical processors seen: 4
Logical processors in this process's affinity: 4
Launcher mask: 3C
CPU workers: 3
IO workers: 8
Heap limit: 2048 MB
Java version: 25.0.2
Processor: AMD Ryzen 5 7600X 6-Core Processor
Library seed: 1
File count: 10000
Generator version: 1
Scaled JPEG decoding: offered and used
Library folder indexed: no
Antivirus real-time scanning of the target: unknown (reading the exclusion list needs administrator rights)

Measurements
Walk alone, 9957 files listed: 571 ms
Walk alone, total scaled to 50,000: 2.9 s
First scan: 9957 files found, 9957 read, 9729 new photos, 8 skipped
Photo filter: 0 of 9420 photos left out by mistake, 309 of 529 non-photos shown as photos
First scan, wall time per file: 16.9 ms | target 288 ms; estimate 115 to 135 ms | within target; as estimated
First scan, process CPU per file: 53.0 ms | estimate 265 to 310 ms | as estimated
First scan, total scaled to 50,000: 840 s | target 14,400 s | within target (worked out from 10,000 files,
    not measured)
Peak heap: 363 MB | target 2,048 MB | within target
Peak committed memory: 915 MB
JPEG processors alone, CPU per photo: 54.7 ms | estimate 230 to 275 ms | as estimated
JPEG processors alone, wall time per photo: 17.1 ms
JPEG routes: JPEG_SCALED 500
HEIC processors alone, CPU per photo: 41.5 ms | estimate 580 to 625 ms | as estimated
HEIC processors alone, wall time per photo: 18.4 ms
HEIC routes: HEIC_THUMBNAIL 500
Average stored preview: 18,410 bytes | target 19,000 bytes | within target, little margin
Previews screenful, cold (100 previews): 153.1 ms | target 5,000 ms; estimate under 100 ms | within target;
    slower than estimated (1.5 times)
Previews screenful, warm: 153.0 ms | target 5,000 ms; estimate under 100 ms | within target; slower than
    estimated (1.5 times)
Start-up check plus compact copy: 17.2 ms | estimate under 1,000 ms | as estimated
Compact copy size: 1.5 MB
Rescan with no changes, total scaled to 50,000: 4.1 s | target 300 s; estimate 15 to 45 s | within target; as
    estimated (worked out from 10,000 files, not measured)
Rescan with no changes: 9957 files found, 8 read again
Changed for the next rescan: 50 changed, 25 replaced, 25 deleted, 0 put back
Rescan after changes, total scaled to 50,000: 8.6 s | target 300 s; estimate 57 to 87 s | within target; as
    estimated (worked out from 10,000 files, not measured)
Rescan after changes: 9933 files found, 83 read again, 25 new photos, 25 replaced, 24 marked missing
Photo open JPEG, cold: 44.3 ms | target 10,000 ms; estimate under 500 ms | within target; as estimated
Photo open JPEG, median of the next five: 43.4 ms
Photo open HEIC, cold: 298.7 ms | target 10,000 ms; estimate under 1,500 ms | within target; as estimated
Photo open HEIC, median of the next five: 301.6 ms

Preview quality
Quality 70: 9,753 bytes on average
Quality 71: 9,974 bytes on average
Quality 72: 10,150 bytes on average
Quality 73: 10,399 bytes on average
Quality 74: 10,759 bytes on average
Quality 75: 10,837 bytes on average
Quality 76: 11,139 bytes on average
Quality 77: 11,568 bytes on average
Quality 78: 11,908 bytes on average
Quality 79: 12,179 bytes on average
Quality 80: 12,596 bytes on average
Quality 81: 13,077 bytes on average
Quality 82: 13,511 bytes on average
Quality 83: 14,085 bytes on average
Quality 84: 14,591 bytes on average
Quality 85: 15,165 bytes on average
Quality 86: 15,988 bytes on average
Quality 87: 16,585 bytes on average
Quality 88: 17,594 bytes on average
Quality 89: 18,422 bytes on average
Quality 90: 19,708 bytes on average
Quality 91: 20,855 bytes on average
Quality 92: 22,107 bytes on average
Quality 93: 23,965 bytes on average
Quality 94: 26,347 bytes on average
Quality 95: 28,952 bytes on average
Preview quality in use: 89.
Highest quality with an average of at most 19 KB: 89.

JPEG decoding route
Scaled JPEG decoding offered by Skiko: yes.
12 MP to a preview: full 66.6 ms, scaled 16.7 ms
48 MP to a preview: full 268.5 ms, scaled 68.2 ms
Scaled decoding in use: yes.
First scan if every photo were 48 MP: 69 ms per file | target 288 ms | within target

What this run leaves out
Deleting the previews of photos found missing or replaced is not timed: the app does it after each rescan's
    writes, outside the scan.
Damaged files are read again at every rescan, because nothing records them yet.
"Cold" previews: Photopher's own caches were empty; the operating system's file cache may still hold the
    file.

End
The folder C:\Users\chris\Documents\Photopher perf tests takes 26.5 GB. It is yours to delete when you are
    finished; nothing deletes it automatically.
For steadier timings, exclude C:\Users\chris\Documents\Photopher perf tests from antivirus real-time scanning
    and from search indexing.
```

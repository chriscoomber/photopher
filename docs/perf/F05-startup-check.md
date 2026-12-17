# F05 startup check: measured timings

The owner's `perfReport` runs for F05, both editions, copied unchanged from each run's
`report.txt`. From F05 on, the rescan after `--mutate` marks missing photos and replaces changed
ones. This is the owner check for acceptance criterion 13 (CHG-02).

| | |
|---|---|
| Date | 2026-12-17 |
| Code | `feature/F05-startup-check` before merge |
| Machine | The development machine: AMD Ryzen 5 7600X, Windows 11, limited to 2 cores (mask `3C`) |
| Library | Generated, 10,000 files, seed 1, generator version 1, 12 MP photos |
| Command | `.\gradlew :app-standard:perfReport -PperfTarget=<folder>` (and `:app-ai:perfReport`) |
| Antivirus | Reported as unknown: the run has no administrator rights to read the exclusion list |

## Read these with care

- **Criterion 13 passes.** Against the 5-minute limit for a startup rescan with few changes,
  scaled to 50,000 photos: rescan with no changes 4.5 s (standard) and 5.2 s (AI); rescan after
  changes 6.5 s (standard) and 10.1 s (AI). These are worked out from 10,000 files, not measured.
- **24 marked missing, not 25.** The mutation picks its 25 deleted files from every generated
  photo, including the 43 in hidden `.thumbnails` folders, which the scan skips. The counts show one deleted
  file was in such a folder, so it had no row to mark, and 9,933 files are found
  (9,957 − 24).
- Preview deletion for missing and replaced photos happens after each rescan's writes and is not
  timed.
- "As estimated" means at or under the top of the estimate, so it also covers results many times
  faster than estimated.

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
Walk alone, 9957 files listed: 1,299 ms
Walk alone, total scaled to 50,000: 6.5 s
First scan: 9957 files found, 9957 read, 9949 new photos, 8 skipped
First scan, wall time per file: 7.5 ms | target 144 ms; estimate 60 to 100 ms | within target; as estimated
First scan, process CPU per file: 23.1 ms | estimate 139 to 231 ms | as estimated
First scan, total scaled to 50,000: 375 s | target 7,200 s | within target (worked out from 10,000 files, not
    measured)
Peak heap: 367 MB | target 1,024 MB | within target
Peak committed memory: 707 MB
JPEG processors alone, CPU per photo: 24.2 ms | estimate 113 to 188 ms | as estimated
JPEG processors alone, wall time per photo: 7.8 ms
JPEG routes: JPEG_SCALED 500
HEIC processors alone, CPU per photo: 8.3 ms | estimate 375 to 625 ms | as estimated
HEIC processors alone, wall time per photo: 2.5 ms
HEIC routes: HEIC_THUMBNAIL 500
Average stored preview: 18,410 bytes | target 19,000 bytes | within target, little margin
Previews screenful, cold (100 previews): 163.9 ms | target 5,000 ms; estimate under 100 ms | within target;
    slower than estimated (1.6 times)
Previews screenful, warm: 194.4 ms | target 5,000 ms; estimate under 100 ms | within target; slower than
    estimated (1.9 times)
Start-up check plus compact copy: 85.6 ms | estimate under 1,000 ms | as estimated
Compact copy size: 1.5 MB
Rescan with no changes, total scaled to 50,000: 4.5 s | target 300 s; estimate 15 to 45 s | within target; as
    estimated (worked out from 10,000 files, not measured)
Rescan with no changes: 9957 files found, 8 read again
Changed for the next rescan: 50 changed, 25 replaced, 25 deleted, 0 put back
Rescan after changes, total scaled to 50,000: 6.5 s | target 300 s; estimate 57 to 87 s | within target; as
    estimated (worked out from 10,000 files, not measured)
Rescan after changes: 9933 files found, 83 read again, 25 new photos, 25 replaced, 24 marked missing
Photo open JPEG, cold: 44.8 ms | target 10,000 ms; estimate under 500 ms | within target; as estimated
Photo open JPEG, median of the next five: 45.9 ms
Photo open HEIC, cold: 310.3 ms | target 10,000 ms; estimate under 1,500 ms | within target; as estimated
Photo open HEIC, median of the next five: 321.5 ms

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
12 MP to a preview: full 68.4 ms, scaled 17.1 ms
48 MP to a preview: full 279.5 ms, scaled 70.2 ms
Scaled decoding in use: yes.
First scan if every photo were 48 MP: 31 ms per file | target 144 ms | within target

What this run leaves out
Deleting the previews of photos found missing or replaced is not timed: the app does it after each rescan's
    writes, outside the scan.
Non-photo images got previews too, because nothing sorts them out yet.
Damaged files are read again at every rescan, because nothing records them yet.
"Cold" previews: Photopher's own caches were empty; the operating system's file cache may still hold the
    file.

End
The folder C:\Users\chris\Documents\Photopher perf tests takes 26.0 GB. It is yours to delete when you are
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
Walk alone, 9957 files listed: 595 ms
Walk alone, total scaled to 50,000: 3.0 s
First scan: 9957 files found, 9957 read, 9949 new photos, 8 skipped
First scan, wall time per file: 20.0 ms | target 288 ms; estimate 115 to 135 ms | within target; as estimated
First scan, process CPU per file: 56.2 ms | estimate 265 to 310 ms | as estimated
First scan, total scaled to 50,000: 995 s | target 14,400 s | within target (worked out from 10,000 files,
    not measured)
Peak heap: 363 MB | target 2,048 MB | within target
Peak committed memory: 910 MB
JPEG processors alone, CPU per photo: 56.9 ms | estimate 230 to 275 ms | as estimated
JPEG processors alone, wall time per photo: 19.2 ms
JPEG routes: JPEG_SCALED 500
HEIC processors alone, CPU per photo: 40.9 ms | estimate 580 to 625 ms | as estimated
HEIC processors alone, wall time per photo: 19.8 ms
HEIC routes: HEIC_THUMBNAIL 500
Average stored preview: 18,410 bytes | target 19,000 bytes | within target, little margin
Previews screenful, cold (100 previews): 194.2 ms | target 5,000 ms; estimate under 100 ms | within target;
    slower than estimated (1.9 times)
Previews screenful, warm: 210.0 ms | target 5,000 ms; estimate under 100 ms | within target; slower than
    estimated (2.1 times)
Start-up check plus compact copy: 25.8 ms | estimate under 1,000 ms | as estimated
Compact copy size: 1.5 MB
Rescan with no changes, total scaled to 50,000: 5.2 s | target 300 s; estimate 15 to 45 s | within target; as
    estimated (worked out from 10,000 files, not measured)
Rescan with no changes: 9957 files found, 8 read again
Changed for the next rescan: 50 changed, 25 replaced, 25 deleted, 0 put back
Rescan after changes, total scaled to 50,000: 10.1 s | target 300 s; estimate 57 to 87 s | within target; as
    estimated (worked out from 10,000 files, not measured)
Rescan after changes: 9933 files found, 83 read again, 25 new photos, 25 replaced, 24 marked missing
Photo open JPEG, cold: 57.0 ms | target 10,000 ms; estimate under 500 ms | within target; as estimated
Photo open JPEG, median of the next five: 55.3 ms
Photo open HEIC, cold: 392.8 ms | target 10,000 ms; estimate under 1,500 ms | within target; as estimated
Photo open HEIC, median of the next five: 392.3 ms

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
12 MP to a preview: full 75.4 ms, scaled 18.5 ms
48 MP to a preview: full 324.5 ms, scaled 75.1 ms
Scaled decoding in use: yes.
First scan if every photo were 48 MP: 81 ms per file | target 288 ms | within target

What this run leaves out
Deleting the previews of photos found missing or replaced is not timed: the app does it after each rescan's
    writes, outside the scan.
Non-photo images got previews too, because nothing sorts them out yet.
Damaged files are read again at every rescan, because nothing records them yet.
"Cold" previews: Photopher's own caches were empty; the operating system's file cache may still hold the
    file.

End
The folder C:\Users\chris\Documents\Photopher perf tests takes 26.2 GB. It is yours to delete when you are
    finished; nothing deletes it automatically.
For steadier timings, exclude C:\Users\chris\Documents\Photopher perf tests from antivirus real-time scanning
    and from search indexing.
```

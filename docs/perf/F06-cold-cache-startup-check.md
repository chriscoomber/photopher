# F06 startup check with a cold file cache: measured time

The owner's check for F06 acceptance criterion 19 (REQ-NFR-PERF-03). This is the first
cold-cache measurement of the startup check. It was timed with a stopwatch, as the owner decided
at the Step 4 review; no `perfReport` or logging is involved.

| | |
|---|---|
| Date | 2026-12-28 |
| Code | `main` after the F06 merge (`2c028c6`) |
| Machine | The development machine, limited to 2 cores (CHG-02), on a temp app-data copy |
| Library | The generated 10,000-photo library, added with **+ Add a folder** |
| Cold cache | Computer restarted (Restart, not shut down and start); the library not opened or read before Photopher |
| Antivirus | Library excluded from real-time scanning |
| Indexing | Library excluded from Windows indexing |
| Timed | From starting Photopher until the startup check's panel went away |

## Result

**About 10 s. Criterion 19 passes** (limit: under 5 minutes).

## Read this with care

- A stopwatch reading, to about a second. It includes starting the app, not only the check.
- Measured at 10,000 photos, not 50,000. HLD 6.5 estimates 15 to 45 s at 50,000. Scaling this
  run in a straight line would give about 50 s, a little above that range, but the app's start-up
  time doesn't grow with the library, so a straight-line figure overstates it. The 5-minute limit
  holds with a wide margin either way.
- Excluding the library from antivirus scanning and indexing makes the time shorter than on a
  typical user's computer, where neither is excluded.

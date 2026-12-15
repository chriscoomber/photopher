# ADR 0005: App data location, catalog storage, settings file, copies folder place

- **Status:** Accepted
- **Date:** 2026-12-12

## Context
Photopher must keep everything it stores outside the tracked folders (REQ-NFR-DISK-02). It must
remember, between uses (REQ-SETTINGS-02, REQ-ALBUM-06):
- the tracked folders, with their friendly names (REQ-SCAN-33) and drives (REQ-SCAN-23);
- albums;
- photo choices;
- missing photos (REQ-SCAN-32);
- settings.

It must back them up (REQ-NFR-REL-02) and handle 50,000 photos. The stack names SQLite via
SQLDelight, and `@Serializable` for settings. The copies folder (Stretch) must be "a fixed place
that the app chooses" (REQ-SHARE-03).

## Decision
- **App data folder:** Windows `%LOCALAPPDATA%\Photopher\` (local, not roaming: previews are large
  and machine-specific). On macOS and Linux it would be `~/Library/Application Support/Photopher/`
  and `$XDG_DATA_HOME/photopher/`. Both editions share it.
- **Catalog:** one SQLite file, `catalog.db`, through **SQLDelight** with the **sqlite-jdbc**
  driver (Apache-2.0; SQLite itself is public domain). WAL mode, foreign keys on, forward-only
  SQLDelight migrations. One writer coroutine does all writes and emits change sets.
- **What the catalog keys on** (HLD 3.2):
  - **Drives:** a `drive` table holds each drive's identity (ADR 0008).
  - **Tracked folders:**
    - each is unique by drive plus path key;
    - each has its **friendly name**, as typed but with the spaces at the start and end dropped;
    - each has a **name key** (the name upper-cased, as the album name key is), with a unique
      index, so two tracked folders can't share a name.
    - The copies folder's row has no name of its own; its fixed name comes from the app's strings.
  - **Photos:** every image row has a surrogate ID. Albums, choices, previews and embeddings are
    keyed by that ID (ADR 0007).
- **Backup** of the catalog and settings in `backup\` inside app data (ADR 0019).
- **Previews** in their own SQLite file (ADR 0006); **AI embeddings** in their own SQLite file,
  owned by the `ai` module, so the standard edition never creates it. Both use SQLDelight.
- **Settings:** `settings.json`, one `@Serializable` data class, **kotlinx.serialization**
  (Apache-2.0). Written to a temporary file in app data and moved over the old one atomically. A
  missing file gives the defaults; a file that exists but doesn't parse is damaged app data and is
  repaired from the backup (ADR 0019).
- **Copies folder (Stretch):** `Photopher copies` inside the user's own Pictures folder (OS
  known-folders API). The copies are the user's photos: they stay findable in the user's file
  browser and survive uninstalling.

## Alternatives considered
- **Settings in a SQLite table:** one storage technology fewer, but harder to inspect; CLAUDE.md
  points to `@Serializable` for settings.
- **Roaming app data:** would copy hundreds of MB of previews between computers.
- **One database for everything:** previews would bloat the catalog and its backup, and a damaged
  preview store would count as damaged user data.
- **Copies folder inside app data:** hidden from the user, lost when app data is cleared.
- **Separate data per edition:** switching edition would lose albums and choices.
- **Friendly names in `settings.json`:** they belong to tracked folders, are forgotten with them,
  and need a uniqueness rule. The catalog gives both in one transaction.

## Consequences
- Uninstalling leaves app data in place (normal for per-user Windows installers); reinstalling
  keeps the user's albums.
- When the copies folder is inside a tracked Pictures folder, REQ-GROUP-12 and REQ-SHARE-05 apply;
  the design handles that case (it is the common one).
- Both editions writing the same files must not run together: ADR 0016's single-instance rule.

## Amended (2026-12-15)
Forward-only migrations apply from the first release. Before it, schemas are edited in place and
a store with a different development generation is replaced by an empty one (ADR 0020).

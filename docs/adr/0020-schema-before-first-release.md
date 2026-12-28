# ADR 0020: Schemas edited in place until the first release, then migrated

- **Status:** Accepted (owner, F00 gate, 2026-12-15)
- **Date:** 2026-12-15
- **Amended:** 2026-12-28 (owner, Step 4 review of the left-out images feature): the generation may also
  be raised when stored judgements must be made again

## Context
ADR 0005 uses forward-only SQLDelight migrations, and HLD 7.2 tests every migration from every
earlier schema. Every feature from the walking skeleton to the last Must adds tables or columns to
`catalog.db` and `previews.db`. Before the first release the only app data in existence is the
owner's, on the development machine, and it can be made again (photos are tracked where they
are; the catalog and previews are rebuilt by a first scan). Writing and testing a migration for
every intermediate schema would protect no user's data. But the switch to real migrations must be
unmistakable, because after it the catalog holds a user's albums and choices (REQ-NFR-REL-02).

## Decision
- **Before the first release** (the first installer the owner gives anyone to use; the owner
  marks it), schemas are edited in place. There are no migration files.
- **Each store records a development generation** in its file, apart from SQLDelight's own schema
  version. A feature that changes a schema raises that store's generation.
- **It may also be raised with no schema change when stored judgements must be made again**, before
  the first release only: when the photo filter first arrives, or its rules change. Unchanged files
  are never opened again, so the rows an earlier build judged would otherwise keep its verdicts.
- **A file with a different generation is replaced by an empty one** by the component that owns it
  (C-CatalogDb, C-ThumbStore, C-EmbeddingDb), before C-Repair's checks. It is not treated as
  damage: no started-again flag, no message.
- **Stores keyed by photo ID follow the catalog file**, before and after the first release.
  Previews and embeddings are keyed by catalog photo IDs, and a new catalog hands those out again
  from 1, so a reset of the catalog alone would leave them describing the wrong photos.
  - Each `catalog.db` records a random **catalog identity**, made when the file is created (first
    use, a generation change, or an empty catalog after damage with no usable backup). A restore
    from the backup brings back the backed-up identity.
  - `previews.db` and `embeddings.db` record the identity of the catalog they were filled for.
    The composition root opens the catalog first and passes its identity when it opens them.
  - A store whose recorded identity differs is replaced by an empty one, quietly, like a
    generation change; the startup check fills it again. After a restore the identity matches and
    ADR 0019's pruning by location key and fingerprint applies.
- **At the first release** the released schema becomes SQLDelight version 1 for each store, and
  generations are no longer raised. The released build replaces any file that still carries a
  development generation with an empty one, so development data is never taken for a user's.
- **From then on** every schema change is a forward-only migration, and HLD 7.2's test runs every
  migration from every released schema.

## Alternatives considered
- **Migrations from the start:** one migration and its test per feature that touches the schema,
  for data that only exists on the development machine.
- **Delete app data by hand when the schema changes:** easy to forget, and a stale catalog would
  fail in confusing ways.
- **Reset on any schema mismatch, also after release:** would wipe a user's albums and choices.
- **Dependent stores reset by the composition root when the catalog reports a fresh file:** a
  crash between the catalog's reset and the stores' would leave stale previews next to a catalog
  that no longer looks fresh. A recorded identity has no such ordering gap.
- **Rely only on pruning by location key and fingerprint (ADR 0019):** it runs only after a
  restore; catching a reset this way would mean checking every stored entry at every start.

## Consequences
- The owner's own tracked folders, albums and choices made with development builds are lost
  whenever a feature raises the generation. The owner's checks use generated libraries, which are
  scanned again.
- The walking skeleton's sample rows never reach a real first run: the feature that adds it raises
  the generation (HLD 4.14).
- The first-release checklist must include: set each store to version 1, stop raising generations,
  and confirm a development file is replaced.
- Amends how ADR 0005's "forward-only SQLDelight migrations" applies before the first release.
- A catalog reset also empties the previews and (AI) embeddings, which the next startup check
  rebuilds. It also covers ADR 0019's empty catalog after damage with no usable backup.

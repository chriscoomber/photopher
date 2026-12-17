catalog.db and previews.db were written by the build before the first-run feature (commit 8ba526a,
catalog generation 1). A throwaway integration test in a git worktree of that commit ran
CatalogDb.open and ThumbStore.open on an empty folder, put one image row and one preview in them
(putImageAt, put), then ended the JVM with Runtime.halt (no clean close). Binary, do not edit.

# Pocket Knowledge Hub & Offline Field Tracker (Java)

An offline-first Java Android application (`com.example.myapplication`) for creating, categorizing, tagging, searching, reviewing, attaching files to, exporting/importing, and background-syncing structured Knowledge Entries without requiring continuous internet connectivity.

---

## 1. Architecture & Package Structure

The app follows a clean, leak-free MVVM-style separation backed by Room:

- **`data/`** — Local persistence layer (single source of truth):
  - `KnowledgeEntry` (`@Entity`): Stores `id`, `title`, `category`, `tags`, `summary`, `details`, `attachmentPath`, `isPinned`, `reviewCount`, `updatedAt`, and `isSynced`.
  - `KnowledgeDao` (`@Dao`): Compile-time verified SQL queries returning reactive `LiveData<List<KnowledgeEntry>>` sorted by `isPinned DESC, updatedAt DESC`, with live keyword search across title/tags/summary/details and category filtering.
  - `AppDatabase` (`@Database`): Thread-safe singleton initialized with `getApplicationContext()` (preventing `Activity` leaks) and a shared `ExecutorService` (`dbExecutor`) so all writes run off the Main Thread.
- **`ui/` & `MainActivity`** — Responsive `ConstraintLayout` + `RecyclerView` (`ListAdapter` + `DiffUtil`) UI:
  - `KnowledgeViewModel` (`AndroidViewModel`): Holds search query, category filter, loading/error states, and `MediatorLiveData` sources across screen rotations without referencing any `Activity`.
  - `MainActivity` & `EntryFormActivity`: Externalized strings (`strings.xml`), `dp`/`sp` dimensions (`48dp` minimum touch targets), required-field validation, **Mark Reviewed** (`reviewCount++`), **Snackbar "Undo"** on delete, `onSaveInstanceState` edit preservation, and clean `ExecutorService.shutdownNow()` in `onDestroy()`.
- **`util/`** — File System & Scoped Storage:
  - `FileStorageHelper`: Copies picked attachments into private internal storage (`getFilesDir()/attachments/`) via `try-with-resources`, storing **only the path string** in Room (never BLOBs), and opens them via `FileProvider`.
  - `ExportImportHelper`: Reads/writes JSON and RFC-4180 CSV via Storage Access Framework (`CreateDocument` / `OpenDocument`) and `ContentResolver` with `try-with-resources`.
- **`worker/`** — Offline-First Background Sync:
  - `SyncScheduler` & `SyncWorker`: Enqueues a unique `OneTimeWorkRequest` constrained to `NetworkType.CONNECTED`. When connectivity is available, `SyncWorker` reads `isSynced = 0` entries, `POST`s JSON to `https://httpbin.org/post` via `HttpURLConnection`, and marks entries `isSynced = true` upon `HTTP 200`—automatically updating UI badges from **Pending** to **Synced**.

---

## 2. Room vs. Raw SQLite (`SQLiteOpenHelper`) Comparison

| Feature | Raw SQLite (`SQLiteOpenHelper`) | Room Persistence Library (Used Here) |
|---|---|---|
| **Query & Schema Safety** | Raw SQL strings checked only at runtime; column/table typos crash on user devices. | `@Query` SQL and `@Entity` mappings verified at **compile time** via `room-compiler`. |
| **Boilerplate Code** | Manual `CREATE TABLE` SQL, `ContentValues` packing, `Cursor` iteration, and `close()` management. | Declarative `@Entity`, `@Dao` interfaces, and `@Database` singleton generate mapping code automatically. |
| **UI Reactivity** | Manual background queries followed by manual adapter refresh calls. | Returns `LiveData<List<KnowledgeEntry>>` that automatically pushes updates to the UI when data or sync state changes. |
| **Best Fit** | Legacy maintenance or low-level dynamic SQL engines. | Recommended standard for modern offline-first Android apps. |

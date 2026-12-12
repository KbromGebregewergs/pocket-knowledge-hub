# Pocket Knowledge Hub & Offline Field Tracker (Java)

An **offline-first Java Android application** (`com.example.myapplication`) designed for students, technicians, and field researchers to create, categorize, tag, search, review, attach files to, export/import, and synchronize structured **Knowledge Entries**—even without internet connectivity.

---

## Features

- **Full Entry Management (CRUD):** Create, view, edit, and delete entries with Title, Category, Tags, Summary, Detailed Notes, Optional Attachment Path, Pin status, Review Counter (`reviewCount`), and Last Updated timestamp.
- **Live Search, Category Filter & Pinning:** Real-time filtering across title, tags, summary, and detailed notes, dynamic category dropdown filtering, and pinned entries kept at the top.
- **UX & Input Safety:** Required-field validation (`Title`, `Category`, `Summary`), one-tap **Mark Reviewed** (`reviewCount++`), **Snackbar "Undo"** on delete, and clear loading/empty/error UI states.
- **Private Attachments (No DB BLOBs):** Copies attached files into app-private internal storage (`getFilesDir()/attachments/`) using `try-with-resources`, stores only the path string in Room, and opens attachments safely via `FileProvider`.
- **JSON & CSV Backup (Scoped Storage):** Export and import entries as JSON or RFC-4180 CSV via Android's Storage Access Framework (`CreateDocument` / `OpenDocument`) with zero broad storage permissions.
- **Offline-First Background Sync:** Saves changes locally first (`Pending` badge), then uses `WorkManager` (`NetworkType.CONNECTED`) to `POST` unsynced entries to `https://httpbin.org/post` and flip badges to `Synced` upon `HTTP 200`.

---

## Tech Stack

| Component | Technology / Version |
|---|---|
| **Language & JVM** | Java (`JavaVersion.VERSION_11`) |
| **Android SDK** | `minSdk 24`, `compileSdk 37`, `targetSdk 37` |
| **Database** | Room `2.8.5` (`room-runtime`, `room-compiler` via `annotationProcessor`) |
| **Architecture & State** | Lifecycle `2.11.1` (`AndroidViewModel`, `LiveData`, `MediatorLiveData`) |
| **Background Sync** | WorkManager `2.12.0` (`work-runtime`) |
| **UI & Layout** | Material 3 (`1.10.0`), `ConstraintLayout` (`2.1.4`), `RecyclerView` (`1.4.0`), Light & Dark Mode |
| **Testing** | JUnit `4.13.2`, AndroidX Test JUnit `1.1.5`, Espresso `3.5.1` |

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml                  # Permissions (INTERNET, ACCESS_NETWORK_STATE), Activities, FileProvider
├── java/com/example/myapplication/
│   ├── MainActivity.java                # Hub screen, live search/filter, SAF export/import, Snackbar Undo
│   ├── data/
│   │   ├── KnowledgeEntry.java          # @Entity table schema (knowledge_entries)
│   │   ├── KnowledgeDao.java            # @Dao compile-time SQL queries & LiveData streams
│   │   └── AppDatabase.java             # @Database singleton (getApplicationContext) + dbExecutor
│   ├── ui/
│   │   ├── KnowledgeViewModel.java      # Rotation-safe AndroidViewModel + MediatorLiveData filtering
│   │   ├── KnowledgeAdapter.java        # RecyclerView ListAdapter + DiffUtil + ViewHolder
│   │   └── EntryFormActivity.java       # Create/View/Edit form, validation, Mark Reviewed, attachments
│   ├── util/
│   │   ├── FileStorageHelper.java       # Copies attachments to getFilesDir() + FileProvider URIs
│   │   └── ExportImportHelper.java      # SAF JSON & CSV serialization/parsing (try-with-resources)
│   └── worker/
│       ├── SyncScheduler.java           # Enqueues unique WorkManager job (NetworkType.CONNECTED)
│       └── SyncWorker.java              # POSTs unsynced JSON to httpbin.org/post & marks isSynced = true
└── res/
    ├── drawable/                        # Vector icons & rounded Synced/Pending/Category pill shapes
    ├── layout/                          # Flat ConstraintLayouts (activity_main, item_knowledge_entry, activity_entry_form)
    ├── menu/                            # Toolbar menu (Sync Now, Export/Import JSON & CSV)
    ├── values/ & values-night/          # Externalized strings, Light/Dark colors, Material 3 themes, dp/sp dimens
    └── xml/                             # file_paths.xml for FileProvider, backup & data extraction rules
```

---

## Offline-First Architecture & Sync Flow

Local **Room** storage is the **single source of truth** for the UI. User actions never block on network calls:

```mermaid
flowchart LR
    UI["UI (MainActivity / EntryFormActivity)"] -->|"Save / Edit / Review / Import"| DB["Room DB (isSynced = false / Pending)"]
    DB -->|"LiveData auto-update"| UI
    UI -->|"Enqueue"| WM["SyncScheduler (NetworkType.CONNECTED)"]
    WM -->|"When online"| Worker["SyncWorker (POST https://httpbin.org/post)"]
    Worker -->|"HTTP 200 OK"| Mark["dao.markSynced() -> isSynced = true (Synced)"]
    Mark -->|"LiveData refreshes badge"| UI
```

---

## Room vs. Raw SQLite (`SQLiteOpenHelper`)

| Feature | Raw SQLite (`SQLiteOpenHelper`) | Room Persistence Library (Used Here) |
|---|---|---|
| **Query & Schema Safety** | SQL strings checked only at runtime; typos crash on user devices. | `@Query` SQL and `@Entity` mappings verified at **compile time** via `room-compiler`. |
| **Boilerplate Code** | Manual `CREATE TABLE` SQL, `ContentValues`, `Cursor` iteration, and manual closing. | Declarative `@Entity`, `@Dao` interfaces, and `@Database` singleton generate mapping code. |
| **UI Reactivity** | Manual background queries and manual adapter refresh calls. | Returns `LiveData<List<KnowledgeEntry>>` that automatically updates the UI when data or sync state changes. |
| **Best Fit** | Legacy maintenance or low-level custom SQL control. | Recommended standard for modern offline-first Android apps. |

---

## Engineering & Lifecycle Safeguards

- **No Main-Thread Blocking:** Room writes, attachment copying, and JSON/CSV I/O run on `AppDatabase.dbExecutor` or activity-owned `ExecutorService` instances (shut down cleanly in `onDestroy()`).
- **Zero Context Leaks:** `AppDatabase`, `KnowledgeViewModel`, `SyncScheduler`, and helpers use `getApplicationContext()` / `Application`—no `Activity` references are held in singletons or workers.
- **Rotation Survival:** `KnowledgeViewModel` retains search/filter/list state across configuration changes; `EntryFormActivity` preserves unsaved edits via `onSaveInstanceState`.
- **Golden Rule for Files:** Attachments live in `getFilesDir()/attachments/` on disk; Room stores only the file path string (zero SQLite BLOBs).

---

## Build, Run & Verification

1. **Open in Android Studio** and let Gradle sync dependencies.
2. **Run Unit Tests:**
   ```powershell
   .\gradlew.bat testDebugUnitTest
   ```
   *(Includes `ExampleUnitTest` and `KnowledgeHubUnitTest` for RFC-4180 CSV parsing and attachment filename helpers.)*
3. **Run on Emulator or Physical Device (`Run ▶`):**
   - **Offline-First Sync Check:** Enable **Airplane Mode** → create/edit an entry (shows **Pending** badge) → disable **Airplane Mode** → watch `WorkManager` sync to `https://httpbin.org/post` and update the badge to **Synced** (logged under `SyncWorker` in Logcat).
   - **Rotation Check:** Rotate the device on both screens to verify filters, list items, and unsaved form edits persist cleanly.

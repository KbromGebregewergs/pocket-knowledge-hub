# agent Prompt, Rules & Phase Plan — Pocket Knowledge Hub & Offline Field Tracker (Java)

> **Project Workspace:** `C:\Users\Owner\Desktop\MyApplication` (`com.example.myapplication`)  
> **Assignment:** Mobile Application Development — Group Assignment 1  
> **Deadlines:** First Draft Evaluation: **Dec 13, 2026** | Final Due Date: **Dec 16, 2026**  
> **Grading:** 25 Points total (5 areas × 5 pts) — *Individual performance will be evaluated.*

---

## 1. Master Prompt (Mission)
Build a complete, clean, offline-first **Java Android** application (**Pocket Knowledge Hub & Offline Field Tracker**) inside the existing Android Studio project structure, strictly fulfilling every functional requirement, theory guideline, and rubric item in the course specification—accompanied by a concise 1-page `README.md` (including a Room vs. SQLite comparison).

---

## 2. Non-Negotiable Rules

### Workflow & Control Rules
1. **Strict Phase-by-Phase Execution:** Work on **one phase at a time**. When a phase is complete, **STOP**, summarize what was built (using simple Flutter/Web analogies where helpful), list what the user should verify in Android Studio, and **explicitly ask permission before starting the next phase**.
2. **Never Download Automatically:** If any library, Gradle dependency, SDK component, or tool needs to be downloaded or synced over the network, **do NOT run the download command**. Tell the user what needs to be downloaded/synced so they can run it manually in the terminal or Android Studio.
3. **Compact, Efficient Code — Zero Missing Features:** Write concise, idiomatic, minimal-line Java and XML without bloated boilerplate or over-engineering—**but never skip, drop, or dilute any required feature, edge case, or rubric item** just to keep code short.
4. **Pure Java App Code:** All app source and test classes must be written in **Java** (matching `MainActivity.java` and `JavaVersion.VERSION_11`). Keep Gradle files in existing Kotlin DSL (`.kts`) and version catalog (`gradle/libs.versions.toml`).
5. **Respect Existing Project Structure:** Build cleanly inside `app/` (`com.example.myapplication`) without breaking existing Gradle wrapper or SDK configuration (`minSdk 24`, `compileSdk 37`, `targetSdk 37`).

### Architecture & Android Engineering Rules (From Assignment Part 1, 2 & Rubric)
6. **Offline-First Single Source of Truth:** Local **Room** database is the single source of truth for the UI. All user creates/edits/deletes save locally first for instant feedback (`isSynced = false` on create/edit); background sync runs later via `WorkManager`.
7. **Room Over Raw SQLite:** Use `@Entity`, `@Dao`, and `@Database` singleton in Java with compile-time query verification and `LiveData` observation.
8. **No Main-Thread Blocking & Clean Thread Shutdown:** Run all Room writes/file I/O/network calls off the Main Thread (e.g., via `ExecutorService`), and cleanly shut down activity-owned `ExecutorService` instances in `onDestroy()`.
9. **Zero Context Leaks:** Never store an `Activity` reference in static fields, singletons, `ViewModel`, or background tasks. Always use `getApplicationContext()` for `AppDatabase` and application-scoped components.
10. **UI Layout, Units & Accessibility:**
    - Use flat `ConstraintLayout` (avoid deeply nested `LinearLayout`s) and `RecyclerView` (`Adapter` + `ViewHolder`) for lists.
    - Use `dp` for spacing/margins/sizes (minimum `48dp` touch targets) and `sp` for text sizes.
    - Keep **all** UI text in `res/values/strings.xml` (zero hardcoded UI text in Java or XML layouts).
    - Include `contentDescription` on icon buttons/images and support clear empty, loading, and error states.
11. **Lifecycle & Rotation Survival:** Preserve UI state across screen rotation and process restarts via `ViewModel`, `LiveData`, Room persistence, and `onSaveInstanceState` where appropriate.
12. **File System Golden Rule (No DB BLOBs):** Never store large files/attachments as BLOBs in SQLite/Room. Copy attached files into app-specific internal storage (`getFilesDir()`) and store **only the file path or URI string** in Room. Use `try-with-resources` for all stream I/O.
13. **Scoped Storage & Safe Export/Import:** Use Storage Access Framework (`ActivityResultContracts.CreateDocument` and `OpenDocument`) for JSON/CSV export and import—requiring zero broad storage permissions.
14. **UX Safety & Validation:** Validate required fields before saving; provide a **Mark Reviewed** action incrementing `reviewCount`; show a **Snackbar with "Undo"** when deleting an entry.

---

## 3. Core App Requirements Checklist (25-Point Rubric Mapping)

| Rubric Area (5 pts each) | Must-Have Implementation Details |
|---|---|
| **1. Project Anatomy, Manifest, Resources & Gradle** | Clean package organization (`data/`, `ui/`, `worker/`, `util/`), declared `<uses-permission>` (`INTERNET`, `ACCESS_NETWORK_STATE`) & activities in `AndroidManifest.xml`, all text in `strings.xml`, `dp`/`sp` units, clean Gradle build. |
| **2. UI Design, `RecyclerView` & Lifecycle Safety** | Responsive `ConstraintLayout`, `RecyclerView` showing **Synced** vs. **Pending** badges, pinned entries sorted at top, live keyword search (title, tags, summary, details) + category filter, state preserved on screen rotation. |
| **3. Room Database & SQLite Comparison** | Working `@Entity` (`title`, `category`, `tags`, `summary`, `details`, `attachmentPath`, `isPinned`, `reviewCount`, `updatedAt`, `isSynced`), `@Dao`, and `@Database` singleton off Main Thread + clear Room vs. SQLite comparison in `README.md`. |
| **4. File System & Scoped Storage** | Copy attachments into `getFilesDir()` + export/import entries as JSON & CSV via SAF (`CreateDocument` / `OpenDocument`) using `try-with-resources` and storing only paths/URIs in Room. |
| **5. Error Handling, Code Quality & Documentation** | Input validation, **Mark Reviewed** (`reviewCount++`), Snackbar **Undo** on delete, clear empty/loading/error states, no `Activity` context leaks, `ExecutorService` shutdown in `onDestroy()`, concise 1-page `README.md`. |

---

## 4. Phase-by-Phase Build Plan

### Phase 1 — Dependencies, Manifest, Package Structure & Base Resources
- **Scope:**
  - Add Room (`room-runtime`, `room-compiler` annotationProcessor), Lifecycle (`lifecycle-viewmodel`, `lifecycle-livedata`), WorkManager (`work-runtime`), and `recyclerview` to `gradle/libs.versions.toml` and `app/build.gradle.kts` (no Kotlin stdlib bloat; Java-friendly artifacts).
  - Declare `INTERNET` and `ACCESS_NETWORK_STATE` permissions and activities in `AndroidManifest.xml`.
  - Define clean package layout (`data`, `ui`, `worker`, `util`) and populate `res/values/strings.xml`, `colors.xml`, and `themes.xml`.
- **Gate:** Ask user to run Gradle Sync / download dependencies manually in Android Studio or terminal, verify clean sync, and get approval before Phase 2.

### Phase 2 — Offline-First Room Data Layer
- **Scope:**
  - Create `KnowledgeEntry` `@Entity` (with all required fields: `id`, `title`, `category`, `tags`, `summary`, `details`, `attachmentPath`, `isPinned`, `reviewCount`, `updatedAt`, `isSynced`).
  - Create `KnowledgeDao` `@Dao` (`LiveData` queries sorted by `isPinned DESC, updatedAt DESC`, live search/category filter queries, `insert`, `update`, `delete`, `getUnsyncedEntries`, `markSynced`).
  - Create `AppDatabase` `@Database` singleton using `getApplicationContext()` and a shared background `ExecutorService` (plus helper methods).
- **Gate:** Explain Room components in Flutter/Web terms and ask user approval before Phase 3.

### Phase 3 — UI, `ViewModel`, `RecyclerView`, Live Search/Filter & UX Safety
- **Scope:**
  - Create `KnowledgeViewModel` (`AndroidViewModel` using `getApplication()`—no `Activity` leak) exposing `LiveData` for filtered/pinned entries, search query, and category selection so state survives screen rotation.
  - Build main screen (`activity_main.xml` + `MainActivity.java`) using flat `ConstraintLayout`, search bar, category filter, empty/loading/error states, and `RecyclerView` (`KnowledgeAdapter` + item layout) with **Synced** / **Pending** badges, pin indicator, review count, and `48dp` touch targets.
  - Build create/edit/detail flow (separate `AddEditEntryActivity` or clean dialog/detail screen) with required-field validation, **Pin** toggle, **Mark Reviewed** action (`reviewCount++`), and **Snackbar "Undo"** on delete.
  - Shut down any activity-local `ExecutorService` cleanly in `onDestroy()`.
- **Gate:** Ask user to run/test CRUD, search, filter, pinning, validation, Mark Reviewed, Snackbar Undo, and screen rotation in Emulator, then request approval before Phase 4.

### Phase 4 — File Attachments (`getFilesDir()`) & JSON/CSV Export-Import (SAF)
- **Scope:**
  - Add file attachment picker using `ActivityResultContracts.OpenDocument` (or `GetContent`), copying the selected file safely into `getFilesDir()` using `try-with-resources` and saving only the internal path in `attachmentPath` (plus option to view/remove attachment).
  - Implement **Export** (`ActivityResultContracts.CreateDocument`) and **Import** (`ActivityResultContracts.OpenDocument`) supporting **JSON** and **CSV** formats via `ContentResolver` + `try-with-resources` off the Main Thread, with error feedback on malformed files.
- **Gate:** Ask user to test attaching a file and exporting/importing JSON & CSV on Emulator, then request approval before Phase 5.

### Phase 5 — Offline-First Background Sync (`WorkManager`)
- **Scope:**
  - Ensure every new/edited entry saves locally with `isSynced = false` and automatically enqueues a `OneTimeWorkRequest` (`SyncWorker`) constrained to `NetworkType.CONNECTED` (using `ExistingWorkPolicy.REPLACE` or `APPEND_OR_REPLACE` to avoid duplicate sync storms).
  - Implement `SyncWorker` (`Worker`) using `getApplicationContext()` to read unsynced entries from Room, `POST` JSON payload to `https://httpbin.org/post` via `HttpURLConnection`, and on HTTP `200`, mark those entries `isSynced = true` in Room (automatically updating UI badges from **Pending** to **Synced**).
- **Gate:** Ask user to run the **Airplane Mode test** (create offline → see **Pending** → restore internet → watch auto-sync to **Synced** + check Logcat), then request approval before Phase 6.

### Phase 6 — Code Quality Audit, Unit Tests & 1-Page `README.md`
- **Scope:**
  - Audit all files against the 25-point rubric: zero hardcoded UI strings, `dp`/`sp` units, `48dp` touch targets, no `Activity` context leaks, proper `ExecutorService` shutdown, clean Logcat.
  - Update/add focused Java unit tests (e.g., validation / JSON-CSV serialization / model logic) and verify local build/test commands (without triggering unapproved downloads).
  - Write a concise 1-page `README.md` covering app architecture, offline-first + `WorkManager` sync flow, file storage design, and a clear **Room vs. SQLite** comparison table.
- **Gate:** Present final verification summary and complete emulator checklist (Airplane Mode, rotation, Logcat, Layout Inspector) for the user's Dec 13 draft & Dec 16 submission.

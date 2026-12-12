package com.example.myapplication.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.myapplication.R;
import com.example.myapplication.data.AppDatabase;
import com.example.myapplication.data.KnowledgeDao;
import com.example.myapplication.data.KnowledgeEntry;
import com.example.myapplication.util.FileStorageHelper;
import com.example.myapplication.worker.SyncScheduler;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Create / View / Edit screen for a KnowledgeEntry with input validation, Mark Reviewed, and rotation survival.
 */
public class EntryFormActivity extends AppCompatActivity {

    public static final String EXTRA_ENTRY_ID = "extra_entry_id";
    public static final int RESULT_DELETED = 101;

    private static final String STATE_LOADED = "state_loaded";
    private static final String STATE_REVIEW_COUNT = "state_review_count";
    private static final String STATE_UPDATED_AT = "state_updated_at";
    private static final String STATE_IS_SYNCED = "state_is_synced";
    private static final String STATE_ATTACHMENT = "state_attachment";

    private static final String EXTRA_DEL_ID = "del_id";
    private static final String EXTRA_DEL_TITLE = "del_title";
    private static final String EXTRA_DEL_CAT = "del_cat";
    private static final String EXTRA_DEL_TAGS = "del_tags";
    private static final String EXTRA_DEL_SUMMARY = "del_summary";
    private static final String EXTRA_DEL_DETAILS = "del_details";
    private static final String EXTRA_DEL_ATTACH = "del_attach";
    private static final String EXTRA_DEL_PINNED = "del_pinned";
    private static final String EXTRA_DEL_REVIEWS = "del_reviews";
    private static final String EXTRA_DEL_UPDATED = "del_updated";
    private static final String EXTRA_DEL_SYNCED = "del_synced";

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM d, HH:mm", Locale.getDefault());

    private KnowledgeDao dao;
    private long entryId = -1L;
    private boolean loadedFromDb;
    private int reviewCount;
    private long updatedAt;
    private boolean isSynced;
    private String attachmentPath;

    private TextInputLayout tilTitle;
    private TextInputLayout tilCategory;
    private TextInputLayout tilSummary;
    private TextInputEditText etTitle;
    private TextInputEditText etCategory;
    private TextInputEditText etTags;
    private TextInputEditText etSummary;
    private TextInputEditText etDetails;
    private MaterialSwitch switchPinned;
    private TextView tvEntryMeta;
    private TextView tvAttachmentStatus;
    private MaterialButton btnViewAttachment;
    private MaterialButton btnRemoveAttachment;
    private MaterialButton btnMarkReviewed;
    private MaterialButton btnDelete;

    private final ActivityResultLauncher<String[]> attachLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    copyAttachmentToInternal(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_entry_form);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.formRoot), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        dao = AppDatabase.getInstance(getApplicationContext()).knowledgeDao();
        entryId = getIntent().getLongExtra(EXTRA_ENTRY_ID, -1L);

        MaterialToolbar toolbar = findViewById(R.id.toolbarForm);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(entryId > 0 ? R.string.edit_entry : R.string.add_entry);

        tilTitle = findViewById(R.id.tilTitle);
        tilCategory = findViewById(R.id.tilCategory);
        tilSummary = findViewById(R.id.tilSummary);
        etTitle = findViewById(R.id.etTitle);
        etCategory = findViewById(R.id.etCategory);
        etTags = findViewById(R.id.etTags);
        etSummary = findViewById(R.id.etSummary);
        etDetails = findViewById(R.id.etDetails);
        switchPinned = findViewById(R.id.switchPinned);
        tvEntryMeta = findViewById(R.id.tvEntryMeta);
        tvAttachmentStatus = findViewById(R.id.tvAttachmentStatus);
        MaterialButton btnAttachFile = findViewById(R.id.btnAttachFile);
        btnViewAttachment = findViewById(R.id.btnViewAttachment);
        btnRemoveAttachment = findViewById(R.id.btnRemoveAttachment);
        btnMarkReviewed = findViewById(R.id.btnMarkReviewed);
        btnDelete = findViewById(R.id.btnDelete);
        MaterialButton btnSave = findViewById(R.id.btnSave);

        if (savedInstanceState != null) {
            loadedFromDb = savedInstanceState.getBoolean(STATE_LOADED, false);
            reviewCount = savedInstanceState.getInt(STATE_REVIEW_COUNT, 0);
            updatedAt = savedInstanceState.getLong(STATE_UPDATED_AT, 0L);
            isSynced = savedInstanceState.getBoolean(STATE_IS_SYNCED, false);
            attachmentPath = savedInstanceState.getString(STATE_ATTACHMENT);
        }

        if (entryId > 0) {
            btnMarkReviewed.setVisibility(View.VISIBLE);
            btnDelete.setVisibility(View.VISIBLE);
            tvEntryMeta.setVisibility(View.VISIBLE);
            if (!loadedFromDb) {
                loadEntry(entryId);
            } else {
                refreshMetaUi();
            }
        } else {
            refreshMetaUi();
        }

        btnAttachFile.setOnClickListener(v -> attachLauncher.launch(new String[]{"*/*"}));
        btnViewAttachment.setOnClickListener(v -> openAttachment());
        btnRemoveAttachment.setOnClickListener(v -> removeAttachment());
        btnSave.setOnClickListener(v -> saveEntry());
        btnMarkReviewed.setOnClickListener(v -> incrementReview());
        btnDelete.setOnClickListener(v -> deleteCurrentEntry());
    }

    private void loadEntry(long id) {
        ioExecutor.execute(() -> {
            KnowledgeEntry entry = dao.getEntryByIdSync(id);
            if (entry == null || isFinishing() || isDestroyed()) {
                return;
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                loadedFromDb = true;
                etTitle.setText(entry.title);
                etCategory.setText(entry.category);
                etTags.setText(entry.tags);
                etSummary.setText(entry.summary);
                etDetails.setText(entry.details);
                switchPinned.setChecked(entry.isPinned);
                reviewCount = entry.reviewCount;
                updatedAt = entry.updatedAt;
                isSynced = entry.isSynced;
                attachmentPath = entry.attachmentPath;
                refreshMetaUi();
            });
        });
    }

    private void refreshMetaUi() {
        String status = getString(isSynced ? R.string.status_synced : R.string.status_pending);
        String reviews = getString(R.string.reviews_count_format, reviewCount);
        String updated = updatedAt > 0
                ? getString(R.string.updated_at_format, dateFormat.format(new Date(updatedAt)))
                : "";
        tvEntryMeta.setText(status + " • " + reviews + (updated.isEmpty() ? "" : " • " + updated));

        if (attachmentPath != null && !attachmentPath.isEmpty()) {
            tvAttachmentStatus.setText(getString(R.string.attachment_format,
                    FileStorageHelper.getDisplayName(attachmentPath)));
            btnViewAttachment.setVisibility(View.VISIBLE);
            btnRemoveAttachment.setVisibility(View.VISIBLE);
        } else {
            tvAttachmentStatus.setText(R.string.no_attachment);
            btnViewAttachment.setVisibility(View.GONE);
            btnRemoveAttachment.setVisibility(View.GONE);
        }
    }

    private void copyAttachmentToInternal(@NonNull Uri uri) {
        String previousPath = attachmentPath;
        ioExecutor.execute(() -> {
            try {
                String savedPath = FileStorageHelper.copyUriToInternalStorage(getApplicationContext(), uri);
                if (previousPath != null && !previousPath.equals(savedPath)) {
                    FileStorageHelper.deleteInternalFile(previousPath);
                }
                if (!isFinishing() && !isDestroyed()) {
                    runOnUiThread(() -> {
                        attachmentPath = savedPath;
                        refreshMetaUi();
                        Snackbar.make(tvAttachmentStatus, R.string.attachment_saved, Snackbar.LENGTH_SHORT).show();
                    });
                }
            } catch (IOException e) {
                if (!isFinishing() && !isDestroyed()) {
                    runOnUiThread(() ->
                            Snackbar.make(tvAttachmentStatus, R.string.attachment_error, Snackbar.LENGTH_LONG).show());
                }
            }
        });
    }

    private void openAttachment() {
        if (attachmentPath == null || attachmentPath.isEmpty()) {
            return;
        }
        File file = new File(attachmentPath);
        if (!file.exists()) {
            Snackbar.make(tvAttachmentStatus, R.string.attachment_error, Snackbar.LENGTH_SHORT).show();
            return;
        }
        Uri shareUri = FileStorageHelper.getShareableUri(getApplicationContext(), file);
        String mime = getContentResolver().getType(shareUri);
        Intent viewIntent = new Intent(Intent.ACTION_VIEW);
        viewIntent.setDataAndType(shareUri, mime != null ? mime : "*/*");
        viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(viewIntent);
        } catch (ActivityNotFoundException e) {
            Snackbar.make(tvAttachmentStatus, R.string.no_viewer_app, Snackbar.LENGTH_SHORT).show();
        }
    }

    private void removeAttachment() {
        FileStorageHelper.deleteInternalFile(attachmentPath);
        attachmentPath = null;
        refreshMetaUi();
    }

    private void saveEntry() {
        tilTitle.setError(null);
        tilCategory.setError(null);
        tilSummary.setError(null);

        String title = textOf(etTitle);
        String category = textOf(etCategory);
        String tags = textOf(etTags);
        String summary = textOf(etSummary);
        String details = textOf(etDetails);

        if (title.isEmpty()) {
            tilTitle.setError(getString(R.string.error_title_required));
            etTitle.requestFocus();
            return;
        }
        if (category.isEmpty()) {
            tilCategory.setError(getString(R.string.error_category_required));
            etCategory.requestFocus();
            return;
        }
        if (summary.isEmpty()) {
            tilSummary.setError(getString(R.string.error_summary_required));
            etSummary.requestFocus();
            return;
        }

        KnowledgeEntry entry = new KnowledgeEntry(
                title,
                category,
                tags,
                summary,
                details,
                attachmentPath,
                switchPinned.isChecked(),
                reviewCount,
                System.currentTimeMillis(),
                false
        );

        ioExecutor.execute(() -> {
            if (entryId > 0) {
                entry.id = entryId;
                dao.update(entry);
            } else {
                dao.insert(entry);
            }
            SyncScheduler.enqueueSync(getApplicationContext());
            if (!isFinishing() && !isDestroyed()) {
                runOnUiThread(() -> {
                    setResult(RESULT_OK);
                    finish();
                });
            }
        });
    }

    private void incrementReview() {
        if (entryId <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        ioExecutor.execute(() -> {
            dao.incrementReviewCount(entryId, now);
            SyncScheduler.enqueueSync(getApplicationContext());
            if (!isFinishing() && !isDestroyed()) {
                runOnUiThread(() -> {
                    reviewCount++;
                    updatedAt = now;
                    isSynced = false;
                    refreshMetaUi();
                    Snackbar.make(btnMarkReviewed, R.string.confirm_review_incremented, Snackbar.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void deleteCurrentEntry() {
        if (entryId <= 0) {
            return;
        }
        KnowledgeEntry snapshot = new KnowledgeEntry(
                textOf(etTitle),
                textOf(etCategory),
                textOf(etTags),
                textOf(etSummary),
                textOf(etDetails),
                attachmentPath,
                switchPinned.isChecked(),
                reviewCount,
                updatedAt,
                isSynced
        );
        snapshot.id = entryId;

        ioExecutor.execute(() -> {
            dao.delete(snapshot);
            if (!isFinishing() && !isDestroyed()) {
                runOnUiThread(() -> {
                    Intent data = new Intent();
                    data.putExtra(EXTRA_DEL_ID, snapshot.id);
                    data.putExtra(EXTRA_DEL_TITLE, snapshot.title);
                    data.putExtra(EXTRA_DEL_CAT, snapshot.category);
                    data.putExtra(EXTRA_DEL_TAGS, snapshot.tags);
                    data.putExtra(EXTRA_DEL_SUMMARY, snapshot.summary);
                    data.putExtra(EXTRA_DEL_DETAILS, snapshot.details);
                    data.putExtra(EXTRA_DEL_ATTACH, snapshot.attachmentPath);
                    data.putExtra(EXTRA_DEL_PINNED, snapshot.isPinned);
                    data.putExtra(EXTRA_DEL_REVIEWS, snapshot.reviewCount);
                    data.putExtra(EXTRA_DEL_UPDATED, snapshot.updatedAt);
                    data.putExtra(EXTRA_DEL_SYNCED, snapshot.isSynced);
                    setResult(RESULT_DELETED, data);
                    finish();
                });
            }
        });
    }

    public static KnowledgeEntry extractEntryFromIntent(@NonNull Intent data) {
        long id = data.getLongExtra(EXTRA_DEL_ID, -1L);
        if (id <= 0) {
            return null;
        }
        String title = data.getStringExtra(EXTRA_DEL_TITLE);
        String cat = data.getStringExtra(EXTRA_DEL_CAT);
        String tags = data.getStringExtra(EXTRA_DEL_TAGS);
        String summary = data.getStringExtra(EXTRA_DEL_SUMMARY);
        String details = data.getStringExtra(EXTRA_DEL_DETAILS);
        KnowledgeEntry entry = new KnowledgeEntry(
                title != null ? title : "",
                cat != null ? cat : "",
                tags != null ? tags : "",
                summary != null ? summary : "",
                details != null ? details : "",
                data.getStringExtra(EXTRA_DEL_ATTACH),
                data.getBooleanExtra(EXTRA_DEL_PINNED, false),
                data.getIntExtra(EXTRA_DEL_REVIEWS, 0),
                data.getLongExtra(EXTRA_DEL_UPDATED, System.currentTimeMillis()),
                data.getBooleanExtra(EXTRA_DEL_SYNCED, false)
        );
        entry.id = id;
        return entry;
    }

    @NonNull
    private static String textOf(TextInputEditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_LOADED, loadedFromDb);
        outState.putInt(STATE_REVIEW_COUNT, reviewCount);
        outState.putLong(STATE_UPDATED_AT, updatedAt);
        outState.putBoolean(STATE_IS_SYNCED, isSynced);
        outState.putString(STATE_ATTACHMENT, attachmentPath);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdownNow();
    }
}

package com.example.myapplication;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.data.AppDatabase;
import com.example.myapplication.data.KnowledgeDao;
import com.example.myapplication.data.KnowledgeEntry;
import com.example.myapplication.ui.EntryFormActivity;
import com.example.myapplication.ui.KnowledgeAdapter;
import com.example.myapplication.ui.KnowledgeViewModel;
import com.example.myapplication.util.ExportImportHelper;
import com.example.myapplication.worker.SyncScheduler;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Main hub screen displaying pinned-first Knowledge Entries with live search, category filter, and Undo delete.
 */
public class MainActivity extends AppCompatActivity {

    private KnowledgeViewModel viewModel;
    private KnowledgeAdapter adapter;
    private RecyclerView rvEntries;
    private ProgressBar progressLoading;
    private TextView tvStateMessage;
    private TextView tvStatTotalValue;
    private TextView tvStatPinnedValue;
    private TextView tvStatPendingValue;
    private AutoCompleteTextView actCategoryFilter;

    private final ExecutorService uiBackgroundExecutor = Executors.newSingleThreadExecutor();
    private boolean updatingSearchText;

    private final ActivityResultLauncher<Intent> formLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == EntryFormActivity.RESULT_DELETED && result.getData() != null) {
                    KnowledgeEntry deleted = EntryFormActivity.extractEntryFromIntent(result.getData());
                    if (deleted != null) {
                        showUndoSnackbar(deleted);
                    }
                }
            }
    );

    private final ActivityResultLauncher<String> exportJsonLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"),
            uri -> {
                if (uri != null) exportEntries(uri, true);
            }
    );

    private final ActivityResultLauncher<String> exportCsvLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"),
            uri -> {
                if (uri != null) exportEntries(uri, false);
            }
    );

    private final ActivityResultLauncher<String[]> importJsonLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) importEntries(uri, true);
            }
    );

    private final ActivityResultLauncher<String[]> importCsvLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) importEntries(uri, false);
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        rvEntries = findViewById(R.id.rvEntries);
        progressLoading = findViewById(R.id.progressLoading);
        tvStateMessage = findViewById(R.id.tvStateMessage);
        tvStatTotalValue = findViewById(R.id.tvStatTotalValue);
        tvStatPinnedValue = findViewById(R.id.tvStatPinnedValue);
        tvStatPendingValue = findViewById(R.id.tvStatPendingValue);
        actCategoryFilter = findViewById(R.id.actCategoryFilter);
        TextInputEditText etSearch = findViewById(R.id.etSearch);
        ExtendedFloatingActionButton fabAdd = findViewById(R.id.fabAdd);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.inflateMenu(R.menu.menu_main);
        toolbar.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.action_sync_now) {
                SyncScheduler.enqueueSync(getApplicationContext());
                Snackbar.make(rvEntries, R.string.sync_queued, Snackbar.LENGTH_SHORT).show();
                return true;
            } else if (itemId == R.id.action_export_json) {
                exportJsonLauncher.launch("knowledge_entries.json");
                return true;
            } else if (itemId == R.id.action_export_csv) {
                exportCsvLauncher.launch("knowledge_entries.csv");
                return true;
            } else if (itemId == R.id.action_import_json) {
                importJsonLauncher.launch(new String[]{"application/json", "text/plain", "*/*"});
                return true;
            } else if (itemId == R.id.action_import_csv) {
                importCsvLauncher.launch(new String[]{"text/csv", "text/comma-separated-values", "text/plain", "*/*"});
                return true;
            }
            return false;
        });

        viewModel = new ViewModelProvider(this).get(KnowledgeViewModel.class);

        adapter = new KnowledgeAdapter(new KnowledgeAdapter.Listener() {
            @Override
            public void onOpen(KnowledgeEntry entry) {
                Intent intent = new Intent(MainActivity.this, EntryFormActivity.class);
                intent.putExtra(EntryFormActivity.EXTRA_ENTRY_ID, entry.id);
                formLauncher.launch(intent);
            }

            @Override
            public void onReview(KnowledgeEntry entry) {
                viewModel.markReviewed(entry);
            }

            @Override
            public void onTogglePin(KnowledgeEntry entry) {
                viewModel.togglePinned(entry);
            }

            @Override
            public void onDelete(KnowledgeEntry entry) {
                viewModel.deleteEntry(entry);
                showUndoSnackbar(entry);
            }
        });

        rvEntries.setLayoutManager(new LinearLayoutManager(this));
        rvEntries.setAdapter(adapter);

        fabAdd.setOnClickListener(v ->
                formLauncher.launch(new Intent(MainActivity.this, EntryFormActivity.class)));

        if (!viewModel.getSearchQueryValue().isEmpty()) {
            updatingSearchText = true;
            etSearch.setText(viewModel.getSearchQueryValue());
            updatingSearchText = false;
        }

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!updatingSearchText) {
                    viewModel.setSearchQuery(s != null ? s.toString() : "");
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        setupCategoryDropdown();
        observeViewModel();
        if (savedInstanceState == null) {
            SyncScheduler.enqueueSync(getApplicationContext());
        }
    }

    private void setupCategoryDropdown() {
        String allLabel = getString(R.string.filter_all_categories);
        viewModel.getAllCategories().observe(this, categories -> {
            List<String> items = new ArrayList<>();
            items.add(allLabel);
            if (categories != null) {
                items.addAll(categories);
            }
            ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                    this, android.R.layout.simple_list_item_1, items);
            actCategoryFilter.setAdapter(catAdapter);

            String current = viewModel.getSelectedCategoryValue();
            if (current.isEmpty() || !items.contains(current)) {
                actCategoryFilter.setText(allLabel, false);
                if (!current.isEmpty()) {
                    viewModel.setSelectedCategory("");
                }
            } else {
                actCategoryFilter.setText(current, false);
            }
        });

        actCategoryFilter.setOnItemClickListener((parent, view, position, id) -> {
            String selected = (String) parent.getItemAtPosition(position);
            viewModel.setSelectedCategory(allLabel.equals(selected) ? "" : selected);
        });
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, loading ->
                progressLoading.setVisibility(Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE));

        viewModel.getErrorMessage().observe(this, err -> {
            if (err != null && !err.isEmpty()) {
                tvStateMessage.setText(err);
                tvStateMessage.setVisibility(View.VISIBLE);
                rvEntries.setVisibility(View.GONE);
            }
        });

        viewModel.getAllEntries().observe(this, allList -> {
            int total = allList != null ? allList.size() : 0;
            int pinned = 0;
            int pending = 0;
            if (allList != null) {
                for (KnowledgeEntry item : allList) {
                    if (item.isPinned) pinned++;
                    if (!item.isSynced) pending++;
                }
            }
            tvStatTotalValue.setText(String.valueOf(total));
            tvStatPinnedValue.setText(String.valueOf(pinned));
            tvStatPendingValue.setText(String.valueOf(pending));
            tvStatPendingValue.setTextColor(ContextCompat.getColor(
                    this, pending > 0 ? R.color.pending_text : R.color.synced_text));
        });

        viewModel.getEntries().observe(this, list -> {
            adapter.submitList(list);
            boolean isEmpty = list == null || list.isEmpty();
            if (isEmpty) {
                boolean hasFilter = !viewModel.getSearchQueryValue().trim().isEmpty()
                        || !viewModel.getSelectedCategoryValue().trim().isEmpty();
                tvStateMessage.setText(hasFilter ? R.string.empty_search : R.string.empty_entries);
                tvStateMessage.setVisibility(View.VISIBLE);
                rvEntries.setVisibility(View.GONE);
            } else {
                tvStateMessage.setVisibility(View.GONE);
                rvEntries.setVisibility(View.VISIBLE);
            }
        });
    }

    private void showUndoSnackbar(KnowledgeEntry deleted) {
        Snackbar.make(rvEntries, R.string.entry_deleted, Snackbar.LENGTH_LONG)
                .setAction(R.string.action_undo, v -> viewModel.restoreEntry(deleted))
                .show();
    }

    private void exportEntries(@NonNull Uri uri, boolean asJson) {
        uiBackgroundExecutor.execute(() -> {
            try {
                KnowledgeDao dao = AppDatabase.getInstance(getApplicationContext()).knowledgeDao();
                List<KnowledgeEntry> all = dao.getAllSync();
                if (all.isEmpty()) {
                    showUiSnackbar(getString(R.string.nothing_to_export));
                    return;
                }
                if (asJson) {
                    ExportImportHelper.writeJsonToUri(getApplicationContext(), uri, all);
                } else {
                    ExportImportHelper.writeCsvToUri(getApplicationContext(), uri, all);
                }
                showUiSnackbar(getString(R.string.export_success, all.size()));
            } catch (Exception e) {
                showUiSnackbar(getString(R.string.export_error));
            }
        });
    }

    private void importEntries(@NonNull Uri uri, boolean asJson) {
        uiBackgroundExecutor.execute(() -> {
            try {
                List<KnowledgeEntry> imported = asJson
                        ? ExportImportHelper.readJsonFromUri(getApplicationContext(), uri)
                        : ExportImportHelper.readCsvFromUri(getApplicationContext(), uri);
                if (!imported.isEmpty()) {
                    AppDatabase.getInstance(getApplicationContext()).knowledgeDao().insertAll(imported);
                    SyncScheduler.enqueueSync(getApplicationContext());
                }
                showUiSnackbar(getString(R.string.import_success, imported.size()));
            } catch (Exception e) {
                showUiSnackbar(getString(R.string.import_error));
            }
        });
    }

    private void showUiSnackbar(String message) {
        if (!isFinishing() && !isDestroyed()) {
            runOnUiThread(() -> Snackbar.make(rvEntries, message, Snackbar.LENGTH_LONG).show());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiBackgroundExecutor.shutdownNow();
    }
}

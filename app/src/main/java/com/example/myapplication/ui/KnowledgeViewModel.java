package com.example.myapplication.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.data.AppDatabase;
import com.example.myapplication.data.KnowledgeDao;
import com.example.myapplication.data.KnowledgeEntry;
import com.example.myapplication.worker.SyncScheduler;

import java.util.List;

/**
 * Survives configuration changes (screen rotation) without holding any Activity reference.
 */
public class KnowledgeViewModel extends AndroidViewModel {

    private final KnowledgeDao dao;
    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> selectedCategory = new MutableLiveData<>("");
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(true);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>(null);
    private final MediatorLiveData<List<KnowledgeEntry>> entries = new MediatorLiveData<>();

    private LiveData<List<KnowledgeEntry>> currentSource;

    public KnowledgeViewModel(@NonNull Application application) {
        super(application);
        dao = AppDatabase.getInstance(application).knowledgeDao();
        reloadSource();
    }

    private void reloadSource() {
        String query = searchQuery.getValue() != null ? searchQuery.getValue().trim() : "";
        String category = selectedCategory.getValue() != null ? selectedCategory.getValue().trim() : "";

        if (currentSource != null) {
            entries.removeSource(currentSource);
        }
        isLoading.setValue(true);
        currentSource = dao.getFilteredEntries(query, category);
        entries.addSource(currentSource, list -> {
            isLoading.setValue(false);
            errorMessage.setValue(null);
            entries.setValue(list);
        });
    }

    public LiveData<List<KnowledgeEntry>> getEntries() {
        return entries;
    }

    public LiveData<List<KnowledgeEntry>> getAllEntries() {
        return dao.getFilteredEntries("", "");
    }

    public LiveData<List<String>> getAllCategories() {
        return dao.getAllCategories();
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public String getSearchQueryValue() {
        return searchQuery.getValue() != null ? searchQuery.getValue() : "";
    }

    public String getSelectedCategoryValue() {
        return selectedCategory.getValue() != null ? selectedCategory.getValue() : "";
    }

    public void setSearchQuery(@NonNull String query) {
        if (!query.equals(getSearchQueryValue())) {
            searchQuery.setValue(query);
            reloadSource();
        }
    }

    public void setSelectedCategory(@NonNull String category) {
        if (!category.equals(getSelectedCategoryValue())) {
            selectedCategory.setValue(category);
            reloadSource();
        }
    }

    public void togglePinned(@NonNull KnowledgeEntry entry) {
        AppDatabase.dbExecutor.execute(() -> {
            dao.updatePinned(entry.id, !entry.isPinned, System.currentTimeMillis());
            SyncScheduler.enqueueSync(getApplication());
        });
    }

    public void markReviewed(@NonNull KnowledgeEntry entry) {
        AppDatabase.dbExecutor.execute(() -> {
            dao.incrementReviewCount(entry.id, System.currentTimeMillis());
            SyncScheduler.enqueueSync(getApplication());
        });
    }

    public void deleteEntry(@NonNull KnowledgeEntry entry) {
        AppDatabase.dbExecutor.execute(() -> dao.delete(entry));
    }

    public void restoreEntry(@NonNull KnowledgeEntry entry) {
        AppDatabase.dbExecutor.execute(() -> {
            dao.insert(entry);
            if (!entry.isSynced) {
                SyncScheduler.enqueueSync(getApplication());
            }
        });
    }
}

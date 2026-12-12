package com.example.myapplication.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

/**
 * Data Access Object for KnowledgeEntry with compile-time verified SQL queries.
 */
@Dao
public interface KnowledgeDao {

    @Query("SELECT * FROM knowledge_entries " +
           "WHERE (:category = '' OR category = :category) " +
           "AND (:query = '' " +
           "OR title LIKE '%' || :query || '%' " +
           "OR tags LIKE '%' || :query || '%' " +
           "OR summary LIKE '%' || :query || '%' " +
           "OR details LIKE '%' || :query || '%') " +
           "ORDER BY isPinned DESC, updatedAt DESC")
    LiveData<List<KnowledgeEntry>> getFilteredEntries(String query, String category);

    @Query("SELECT DISTINCT category FROM knowledge_entries WHERE category != '' ORDER BY category ASC")
    LiveData<List<String>> getAllCategories();

    @Query("SELECT * FROM knowledge_entries WHERE id = :id LIMIT 1")
    LiveData<KnowledgeEntry> getEntryById(long id);

    @Query("SELECT * FROM knowledge_entries WHERE id = :id LIMIT 1")
    KnowledgeEntry getEntryByIdSync(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(KnowledgeEntry entry);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<KnowledgeEntry> entries);

    @Update
    int update(KnowledgeEntry entry);

    @Delete
    int delete(KnowledgeEntry entry);

    @Query("UPDATE knowledge_entries SET reviewCount = reviewCount + 1, updatedAt = :updatedAt, isSynced = 0 WHERE id = :id")
    int incrementReviewCount(long id, long updatedAt);

    @Query("UPDATE knowledge_entries SET isPinned = :pinned, updatedAt = :updatedAt, isSynced = 0 WHERE id = :id")
    int updatePinned(long id, boolean pinned, long updatedAt);

    @Query("SELECT * FROM knowledge_entries ORDER BY isPinned DESC, updatedAt DESC")
    List<KnowledgeEntry> getAllSync();

    @Query("SELECT * FROM knowledge_entries WHERE isSynced = 0")
    List<KnowledgeEntry> getUnsyncedEntries();

    @Query("UPDATE knowledge_entries SET isSynced = 1 WHERE id IN (:ids)")
    int markSynced(List<Long> ids);
}

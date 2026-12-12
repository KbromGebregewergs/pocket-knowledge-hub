package com.example.myapplication.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

/**
 * Room entity representing a single offline-first knowledge entry.
 * Large attachments are stored on disk; only the path/URI string is persisted here.
 */
@Entity(tableName = "knowledge_entries")
public class KnowledgeEntry {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String title = "";

    @NonNull
    public String category = "";

    @NonNull
    public String tags = "";

    @NonNull
    public String summary = "";

    @NonNull
    public String details = "";

    @Nullable
    public String attachmentPath;

    public boolean isPinned;
    public int reviewCount;
    public long updatedAt;
    public boolean isSynced;

    public KnowledgeEntry() {
    }

    @Ignore
    public KnowledgeEntry(
            @NonNull String title,
            @NonNull String category,
            @NonNull String tags,
            @Nullable String summary,
            @NonNull String details,
            @Nullable String attachmentPath,
            boolean isPinned,
            int reviewCount,
            long updatedAt,
            boolean isSynced
    ) {
        this.title = title;
        this.category = category;
        this.tags = tags;
        this.summary = summary;
        this.details = details;
        this.attachmentPath = attachmentPath;
        this.isPinned = isPinned;
        this.reviewCount = reviewCount;
        this.updatedAt = updatedAt;
        this.isSynced = isSynced;
    }
}

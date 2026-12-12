package com.example.myapplication.worker;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.myapplication.data.AppDatabase;
import com.example.myapplication.data.KnowledgeDao;
import com.example.myapplication.data.KnowledgeEntry;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Background worker that POSTs unsynced local Room entries to https://httpbin.org/post
 * when network connectivity is available, marking them isSynced = true on HTTP 200.
 */
public class SyncWorker extends Worker {

    private static final String TAG = "SyncWorker";
    private static final String SYNC_ENDPOINT = "https://httpbin.org/post";

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        KnowledgeDao dao = AppDatabase.getInstance(getApplicationContext()).knowledgeDao();
        List<KnowledgeEntry> unsynced = dao.getUnsyncedEntries();
        if (unsynced == null || unsynced.isEmpty()) {
            return Result.success();
        }

        HttpURLConnection conn = null;
        try {
            byte[] payload = buildJsonPayload(unsynced).getBytes(StandardCharsets.UTF_8);
            URL url = new URL(SYNC_ENDPOINT);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setFixedLengthStreamingMode(payload.length);

            try (OutputStream out = conn.getOutputStream()) {
                out.write(payload);
                out.flush();
            }

            int status = conn.getResponseCode();
            if (status == HttpURLConnection.HTTP_OK) {
                List<Long> syncedIds = new ArrayList<>(unsynced.size());
                for (KnowledgeEntry entry : unsynced) {
                    syncedIds.add(entry.id);
                }
                dao.markSynced(syncedIds);
                Log.i(TAG, "Synced " + syncedIds.size() + " entries (HTTP 200)");
                return Result.success();
            }

            Log.w(TAG, "Sync endpoint returned HTTP " + status);
            return status >= 500 ? Result.retry() : Result.failure();
        } catch (IOException e) {
            Log.w(TAG, "Network error during sync, will retry", e);
            return Result.retry();
        } catch (JSONException e) {
            Log.e(TAG, "Failed to serialize sync payload", e);
            return Result.failure();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    @NonNull
    private static String buildJsonPayload(@NonNull List<KnowledgeEntry> entries) throws JSONException {
        JSONArray array = new JSONArray();
        for (KnowledgeEntry e : entries) {
            JSONObject item = new JSONObject();
            item.put("id", e.id);
            item.put("title", e.title);
            item.put("category", e.category);
            item.put("tags", e.tags);
            item.put("summary", e.summary);
            item.put("details", e.details);
            item.put("attachmentPath", e.attachmentPath != null ? e.attachmentPath : "");
            item.put("isPinned", e.isPinned);
            item.put("reviewCount", e.reviewCount);
            item.put("updatedAt", e.updatedAt);
            array.put(item);
        }
        JSONObject root = new JSONObject();
        root.put("entries", array);
        return root.toString();
    }
}

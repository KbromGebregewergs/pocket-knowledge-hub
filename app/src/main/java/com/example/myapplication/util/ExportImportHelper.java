package com.example.myapplication.util;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;

import com.example.myapplication.data.KnowledgeEntry;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * JSON and CSV export/import helpers using Storage Access Framework URIs and try-with-resources.
 */
public final class ExportImportHelper {

    private static final String CSV_HEADER = "title,category,tags,summary,details,attachmentPath,isPinned,reviewCount,updatedAt";

    private ExportImportHelper() {
    }

    public static void writeJsonToUri(@NonNull Context context, @NonNull Uri uri, @NonNull List<KnowledgeEntry> entries)
            throws IOException, JSONException {
        JSONArray array = new JSONArray();
        for (KnowledgeEntry e : entries) {
            JSONObject obj = new JSONObject();
            obj.put("title", e.title);
            obj.put("category", e.category);
            obj.put("tags", e.tags);
            obj.put("summary", e.summary);
            obj.put("details", e.details);
            obj.put("attachmentPath", e.attachmentPath != null ? e.attachmentPath : "");
            obj.put("isPinned", e.isPinned);
            obj.put("reviewCount", e.reviewCount);
            obj.put("updatedAt", e.updatedAt);
            array.put(obj);
        }
        writeTextToUri(context, uri, array.toString(2));
    }

    public static void writeCsvToUri(@NonNull Context context, @NonNull Uri uri, @NonNull List<KnowledgeEntry> entries)
            throws IOException {
        StringBuilder sb = new StringBuilder(CSV_HEADER).append('\n');
        for (KnowledgeEntry e : entries) {
            sb.append(csvCell(e.title)).append(',')
              .append(csvCell(e.category)).append(',')
              .append(csvCell(e.tags)).append(',')
              .append(csvCell(e.summary)).append(',')
              .append(csvCell(e.details)).append(',')
              .append(csvCell(e.attachmentPath != null ? e.attachmentPath : "")).append(',')
              .append(e.isPinned).append(',')
              .append(e.reviewCount).append(',')
              .append(e.updatedAt).append('\n');
        }
        writeTextToUri(context, uri, sb.toString());
    }

    @NonNull
    public static List<KnowledgeEntry> readJsonFromUri(@NonNull Context context, @NonNull Uri uri)
            throws IOException, JSONException {
        String content = readTextFromUri(context, uri);
        JSONArray array = new JSONArray(content);
        List<KnowledgeEntry> result = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject obj = array.getJSONObject(i);
            String title = obj.optString("title", "").trim();
            String category = obj.optString("category", "").trim();
            String summary = obj.optString("summary", "").trim();
            if (title.isEmpty() || category.isEmpty() || summary.isEmpty()) {
                throw new JSONException("Missing required fields at index " + i);
            }
            String attach = obj.optString("attachmentPath", "");
            result.add(new KnowledgeEntry(
                    title,
                    category,
                    obj.optString("tags", ""),
                    summary,
                    obj.optString("details", ""),
                    attach.isEmpty() ? null : attach,
                    obj.optBoolean("isPinned", false),
                    Math.max(0, obj.optInt("reviewCount", 0)),
                    obj.optLong("updatedAt", System.currentTimeMillis()),
                    false
            ));
        }
        return result;
    }

    @NonNull
    public static List<KnowledgeEntry> readCsvFromUri(@NonNull Context context, @NonNull Uri uri)
            throws IOException {
        String content = readTextFromUri(context, uri);
        List<List<String>> rows = parseCsv(content);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Empty CSV file");
        }
        List<String> header = rows.get(0);
        if (header.size() < 5 || !"title".equalsIgnoreCase(header.get(0).trim())) {
            throw new IllegalArgumentException("Invalid CSV header");
        }
        List<KnowledgeEntry> result = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.size() == 1 && row.get(0).trim().isEmpty()) {
                continue;
            }
            if (row.size() < 9) {
                throw new IllegalArgumentException("Invalid column count at row " + (i + 1));
            }
            String title = row.get(0).trim();
            String category = row.get(1).trim();
            String summary = row.get(3).trim();
            if (title.isEmpty() || category.isEmpty() || summary.isEmpty()) {
                throw new IllegalArgumentException("Missing required fields at row " + (i + 1));
            }
            String attach = row.get(5).trim();
            result.add(new KnowledgeEntry(
                    title,
                    category,
                    row.get(2),
                    summary,
                    row.get(4),
                    attach.isEmpty() ? null : attach,
                    Boolean.parseBoolean(row.get(6).trim()),
                    parseIntSafe(row.get(7), 0),
                    parseLongSafe(row.get(8), System.currentTimeMillis()),
                    false
            ));
        }
        return result;
    }

    private static void writeTextToUri(@NonNull Context context, @NonNull Uri uri, @NonNull String text)
            throws IOException {
        try (OutputStream out = context.getApplicationContext().getContentResolver().openOutputStream(uri);
             OutputStreamWriter writer = out != null ? new OutputStreamWriter(out, StandardCharsets.UTF_8) : null) {
            if (writer == null) {
                throw new IOException("Unable to open output stream");
            }
            writer.write(text);
            writer.flush();
        }
    }

    @NonNull
    private static String readTextFromUri(@NonNull Context context, @NonNull Uri uri) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = context.getApplicationContext().getContentResolver().openInputStream(uri);
             BufferedReader reader = in != null
                     ? new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                     : null) {
            if (reader == null) {
                throw new IOException("Unable to open input stream");
            }
            char[] buf = new char[4096];
            int n;
            while ((n = reader.read(buf)) != -1) {
                sb.append(buf, 0, n);
            }
        }
        return sb.toString();
    }

    @NonNull
    private static String csvCell(@NonNull String value) {
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    @NonNull
    static List<List<String>> parseCsv(@NonNull String csv) {
        List<List<String>> rows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < csv.length(); i++) {
            char c = csv.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < csv.length() && csv.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cell.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    currentRow.add(cell.toString());
                    cell.setLength(0);
                } else if (c == '\r') {
                    if (i + 1 < csv.length() && csv.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentRow.add(cell.toString());
                    rows.add(currentRow);
                    currentRow = new ArrayList<>();
                    cell.setLength(0);
                } else if (c == '\n') {
                    currentRow.add(cell.toString());
                    rows.add(currentRow);
                    currentRow = new ArrayList<>();
                    cell.setLength(0);
                } else {
                    cell.append(c);
                }
            }
        }
        if (cell.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(cell.toString());
            rows.add(currentRow);
        }
        return rows;
    }

    private static int parseIntSafe(String raw, int fallback) {
        try {
            return Math.max(0, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static long parseLongSafe(String raw, long fallback) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}

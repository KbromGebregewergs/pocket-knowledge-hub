package com.example.myapplication.util;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Copies picked files into app-private internal storage (getFilesDir()) using try-with-resources.
 * Only the resulting path String is stored in Room (no BLOBs).
 */
public final class FileStorageHelper {

    private static final String ATTACHMENTS_DIR = "attachments";

    private FileStorageHelper() {
    }

    @NonNull
    public static String copyUriToInternalStorage(@NonNull Context context, @NonNull Uri sourceUri) throws IOException {
        Context appCtx = context.getApplicationContext();
        String originalName = queryDisplayName(appCtx, sourceUri);
        String safeName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");

        File dir = new File(appCtx.getFilesDir(), ATTACHMENTS_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Unable to create attachments directory");
        }

        File destFile = new File(dir, System.currentTimeMillis() + "_" + safeName);
        try (InputStream in = appCtx.getContentResolver().openInputStream(sourceUri);
             OutputStream out = new FileOutputStream(destFile)) {
            if (in == null) {
                throw new IOException("Unable to open selected file");
            }
            byte[] buffer = new byte[8192];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
            out.flush();
        }
        return destFile.getAbsolutePath();
    }

    public static void deleteInternalFile(@Nullable String path) {
        if (path == null || path.isEmpty()) {
            return;
        }
        File file = new File(path);
        if (file.exists()) {
            // Best-effort cleanup of internal app attachment
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    @NonNull
    public static String getDisplayName(@Nullable String path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
        String name = new File(path).getName();
        int underscore = name.indexOf('_');
        if (underscore > 0 && underscore < name.length() - 1) {
            return name.substring(underscore + 1);
        }
        return name;
    }

    @NonNull
    public static Uri getShareableUri(@NonNull Context context, @NonNull File file) {
        Context appCtx = context.getApplicationContext();
        return FileProvider.getUriForFile(appCtx, appCtx.getPackageName() + ".fileprovider", file);
    }

    @NonNull
    private static String queryDisplayName(@NonNull Context context, @NonNull Uri uri) {
        try (Cursor cursor = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = cursor.getString(idx);
                    if (name != null && !name.trim().isEmpty()) {
                        return name.trim();
                    }
                }
            }
        }
        return "attachment.bin";
    }
}

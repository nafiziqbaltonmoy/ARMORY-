package com.armory.downloadmanager;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.webkit.MimeTypeMap;

import com.armory.downloadmanager.core.FatalException;

import java.io.File;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Locale;

/** Moves a finished file into the public Download/Armory folder. */
final class Publisher {
    private Publisher() {}

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** The type used to open a saved file. */
    static String openType(String name, String serverType) {
        String ext = extension(name);
        if (ext.equals("ts")) return "video/mp2t";
        if (ext.equals("mkv")) return "video/x-matroska";
        String known = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        if (known != null) return known;
        return serverType == null || serverType.isEmpty() ? "*/*" : serverType;
    }

    static String publish(Context context, File file, String name) throws FatalException {
        ContentResolver resolver = context.getContentResolver();
        String type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(name));
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        // A type that matches the extension stops Android renaming the file.
        values.put(MediaStore.MediaColumns.MIME_TYPE, type != null ? type : "application/octet-stream");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Armory");
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IllegalStateException("storage refused the file");
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("storage is not available");
                Files.copy(file.toPath(), out);
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            resolver.update(uri, done, null, null);
            return uri.toString();
        } catch (Exception e) {
            if (uri != null) resolver.delete(uri, null, null);
            throw new FatalException("Could not save to Downloads. Check free storage. " + e.getMessage());
        }
    }
}

// Copyright (c) 2026 VantoPlus
// SPDX-License-Identifier: MIT
package io.github.vantoplus.chargexplorer;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Generated diagnostic reports, read-only through an Android URI grant. */
public final class ReportProvider extends ContentProvider {
    private static final String AUTHORITY = AppInfo.ID + ".reports";

    static Uri report(String name){return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(name).build();}
    static boolean valid(String name){
        return ReportName.valid(name);
    }
    private File file(Uri uri) {
        String name=uri.getLastPathSegment();
        if("ChargeXplorer-update.apk".equals(name) && report(name).equals(uri))return new File(getContext().getCacheDir(),name);
        if(valid(name) && report(name).equals(uri))
            return new File(new File(getContext().getCacheDir(),"reports"),name);
        throw new IllegalArgumentException("invalid report URI");
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return file(uri).getName().endsWith(".apk")?"application/vnd.android.package-archive":"text/plain"; }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("read only");
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        File f = file(uri);
        String[] columns = projection == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : projection;
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] values = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[i])) values[i] = f.getName();
            if (OpenableColumns.SIZE.equals(columns[i])) values[i] = f.length();
        }
        cursor.addRow(values);
        return cursor;
    }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
}

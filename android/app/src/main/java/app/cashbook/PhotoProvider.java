package app.cashbook;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Lets the camera app write a full-size bill photo into this app's cache, and the page read it back.
 * Not exported: the camera gets access only through the one-off permission on the capture intent.
 */
public class PhotoProvider extends ContentProvider {
    static final String AUTHORITY = "app.cashbook.photos";

    private static File dir(Context c) {
        File d = new File(c.getCacheDir(), "camera");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static Uri newUri(Context c) {
        File[] old = dir(c).listFiles();
        if (old != null) for (File f : old) if (System.currentTimeMillis() - f.lastModified() > 86_400_000L) f.delete();
        return Uri.parse("content://" + AUTHORITY + "/bill-" + System.currentTimeMillis() + ".jpg");
    }

    static boolean hasPhoto(Context c, Uri u) {
        String name = u.getLastPathSegment();
        if (name == null || !name.matches("bill-\\d+\\.jpg")) return false;
        File f = new File(dir(c), name);
        return f.exists() && f.length() > 0;
    }

    private File file(Uri u) throws FileNotFoundException {
        String name = u.getLastPathSegment();
        if (name == null || !name.matches("bill-\\d+\\.jpg")) throw new FileNotFoundException();
        return new File(dir(getContext()), name);
    }

    @Override public boolean onCreate() { return true; }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.parseMode(mode));
    }

    @Override public String getType(Uri uri) { return "image/jpeg"; }

    @Override
    public Cursor query(Uri uri, String[] projection, String sel, String[] args, String sort) {
        File f;
        try { f = file(uri); } catch (FileNotFoundException e) { return null; }
        String[] cols = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
        }
        MatrixCursor c = new MatrixCursor(cols);
        c.addRow(row);
        return c;
    }

    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}

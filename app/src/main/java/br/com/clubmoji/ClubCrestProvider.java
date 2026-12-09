package br.com.clubmoji;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.graphics.Bitmap;
import android.graphics.Canvas;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;

public class ClubCrestProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public String getType(Uri uri) { return "image/png"; }

    private File getDemoImage() throws FileNotFoundException {
        if (getContext() == null) throw new FileNotFoundException("Provider indisponível");
        File file = new File(getContext().getCacheDir(), "clubmoji-spfc-demo-art.png");
        if (!file.exists() || file.length() == 0) {
            Bitmap bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
            try {
                Canvas canvas = new Canvas(bitmap);
                SpfcCrestArt.draw(canvas, 512, 512);
                try (FileOutputStream out = new FileOutputStream(file)) {
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw new IOException("Não foi possível gerar o PNG");
                    }
                    out.flush();
                }
            } catch (IOException e) {
                // A partial file must never be returned as a valid image.
                //noinspection ResultOfMethodCallIgnored
                file.delete();
                throw new FileNotFoundException(e.getMessage());
            } finally {
                bitmap.recycle();
            }
        }
        return file;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sortOrder) {
        MatrixCursor cursor = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        long size = 0;
        try { size = getDemoImage().length(); } catch (FileNotFoundException ignored) { }
        cursor.addRow(new Object[]{"clubmoji-spfc-demo-art.png", size});
        return cursor;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("Somente leitura");
        return ParcelFileDescriptor.open(getDemoImage(), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
}

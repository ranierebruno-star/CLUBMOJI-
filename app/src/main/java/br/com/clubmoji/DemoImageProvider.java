package br.com.clubmoji;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

public class DemoImageProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public String getType(Uri uri) { return uri != null && "demo".equals(uri.getLastPathSegment()) ? "image/png" : null; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (uri == null || uri.getPathSegments().size() != 1 || !"demo".equals(uri.getPathSegments().get(0))) throw new FileNotFoundException("Imagem nao encontrada");
        if (mode == null || !mode.startsWith("r")) throw new FileNotFoundException("Apenas leitura e permitida");
        try {
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            new Thread(() -> {
                try (FileOutputStream out = new FileOutputStream(pipe[1].getFileDescriptor())) {
                    createDemoCrest().compress(Bitmap.CompressFormat.PNG, 100, out);
                    out.flush();
                } catch (IOException ignored) { }
                finally {
                    try { pipe[1].close(); } catch (IOException ignored) { }
                }
            }, "clubmoji-image").start();
            return pipe[0];
        } catch (IOException e) {
            throw new FileNotFoundException(e.getMessage());
        }
    }

    private Bitmap createDemoCrest() {
        Bitmap bitmap = Bitmap.createBitmap(256, 320, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.TRANSPARENT);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.rgb(22, 34, 58));
        Path shield = new Path();
        shield.moveTo(30, 20); shield.lineTo(226, 20); shield.lineTo(218, 210);
        shield.quadTo(128, 300, 38, 210); shield.close();
        canvas.drawPath(shield, p);
        p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(8);
        canvas.drawPath(shield, p);
        p.setStyle(Paint.Style.FILL); p.setColor(Color.rgb(245, 190, 45));
        canvas.drawCircle(128, 120, 55, p);
        p.setColor(Color.rgb(22, 34, 58));
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD));
        p.setTextSize(28); canvas.drawText("CM", 128, 130, p);
        p.setColor(Color.WHITE); p.setTextSize(24); canvas.drawText("DEMO", 128, 190, p);
        return bitmap;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sortOrder) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}

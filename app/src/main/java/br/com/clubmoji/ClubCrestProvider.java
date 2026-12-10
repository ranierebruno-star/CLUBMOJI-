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

import com.caverock.androidsvg.SVG;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

public class ClubCrestProvider extends ContentProvider {
    private static final int IMAGE_SIZE = 512;
    private static final int MAX_SVG_BYTES = 1024 * 1024;

    private String clubId(Uri uri) throws FileNotFoundException {
        String name = uri == null ? null : uri.getLastPathSegment();
        if (name != null && name.endsWith(".png")) name = name.substring(0, name.length() - 4);
        if ("spfc".equals(name) || "flamengo".equals(name) || "palmeiras".equals(name) || "brasil".equals(name)) return name;
        throw new FileNotFoundException("Escudo não cadastrado");
    }

    private String sourceUrl(String id) {
        if ("spfc".equals(id)) {
            return "https://upload.wikimedia.org/wikipedia/commons/f/f4/S%C3%A3o_Paulo_Futebol_Clube_logo_%282022%29.svg";
        }
        if ("flamengo".equals(id)) {
            return "https://upload.wikimedia.org/wikipedia/commons/9/96/Clube_de_Regatas_do_Flamengo_logo.svg";
        }
        if ("palmeiras".equals(id)) {
            return "https://commons.wikimedia.org/wiki/Special:FilePath/Sociedade%20Esportiva%20Palmeiras%20logo%20%281%20red%20star%29.svg";
        }
        return "https://commons.wikimedia.org/wiki/Special:FilePath/Brazilian%20Football%20Confederation%20logo.svg";
    }

    private byte[] downloadSvg(String id) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(sourceUrl(id)).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(9000);
        connection.setReadTimeout(12000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "CLUBMOJI/0.6.0 (Android keyboard; Wikimedia Commons asset)");
        connection.setRequestProperty("Accept", "image/svg+xml");
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IOException("Servidor de imagens respondeu " + status);
            try (InputStream in = connection.getInputStream();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int read, total = 0;
                while ((read = in.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_SVG_BYTES) throw new IOException("Arquivo de escudo excede o limite permitido");
                    out.write(buffer, 0, read);
                }
                return out.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    private boolean isValidPng(File file) {
        if (file == null || !file.isFile() || file.length() < 8) return false;
        byte[] signature = new byte[8];
        try (FileInputStream in = new FileInputStream(file)) {
            if (in.read(signature) != 8) return false;
            return signature[0] == (byte) 0x89 && signature[1] == 0x50
                    && signature[2] == 0x4E && signature[3] == 0x47
                    && signature[4] == 0x0D && signature[5] == 0x0A
                    && signature[6] == 0x1A && signature[7] == 0x0A;
        } catch (IOException ignored) { return false; }
    }

    private synchronized File getClubImage(String id) throws FileNotFoundException {
        if (getContext() == null) throw new FileNotFoundException("Provedor indisponível");
        File file = new File(getContext().getCacheDir(), "clubmoji-" + id + ".png");
        File temporary = new File(getContext().getCacheDir(), "clubmoji-" + id + ".png.tmp");
        if (isValidPng(file)) return file;
        // Discard an incomplete/corrupt cache entry before rebuilding it.
        //noinspection ResultOfMethodCallIgnored
        file.delete();
        Bitmap bitmap = null;
        try {
            byte[] svgBytes = downloadSvg(id);
            SVG svg = SVG.getFromInputStream(new ByteArrayInputStream(svgBytes));
            svg.setDocumentWidth(IMAGE_SIZE);
            svg.setDocumentHeight(IMAGE_SIZE);
            bitmap = Bitmap.createBitmap(IMAGE_SIZE, IMAGE_SIZE, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            svg.renderToCanvas(canvas);
            // Write to a temporary file and publish it atomically. A receiving
            // app must never observe a half-written PNG if two requests overlap.
            try (FileOutputStream out = new FileOutputStream(temporary)) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw new IOException("Não foi possível gerar o PNG do escudo");
                }
                out.flush();
                out.getFD().sync();
            }
            // renameTo maps to a same-filesystem rename here; do not delete the
            // previous cache first, so readers keep seeing the old complete PNG
            // until the replacement is ready.
            if (!temporary.renameTo(file)) {
                throw new IOException("Não foi possível publicar o cache do escudo");
            }
            return file;
        } catch (Exception e) {
            // Never silently replace an official crest with invented artwork.
            // The keyboard will show an unavailable state and keep the user informed.
            //noinspection ResultOfMethodCallIgnored
            temporary.delete();
            throw new FileNotFoundException("Não foi possível carregar o escudo oficial: " + e.getMessage());
        } finally {
            if (bitmap != null) bitmap.recycle();
        }
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "image/png"; }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sortOrder) {
        MatrixCursor cursor = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        String id;
        try { id = clubId(uri); } catch (FileNotFoundException e) { return cursor; }
        // Metadata lookup must never trigger a network download. Some receiving
        // apps call query() on their UI thread before opening the content URI.
        File cached = getContext() == null ? null
                : new File(getContext().getCacheDir(), "clubmoji-" + id + ".png");
        long size = cached != null && cached.isFile() ? cached.length() : 0L;
        String displayName;
        switch (id) {
            case "spfc": displayName = "Sao-Paulo-FC.png"; break;
            case "flamengo": displayName = "Flamengo.png"; break;
            case "palmeiras": displayName = "Palmeiras.png"; break;
            default: displayName = "Selecao-Brasileira-CBF.png"; break;
        }
        cursor.addRow(new Object[]{displayName, size});
        return cursor;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("Somente leitura");
        return ParcelFileDescriptor.open(getClubImage(clubId(uri)), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
}

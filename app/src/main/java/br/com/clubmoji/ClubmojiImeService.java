package br.com.clubmoji;

import android.inputmethodservice.InputMethodService;
import android.content.ClipDescription;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.inputmethod.EditorInfoCompat;
import androidx.core.view.inputmethod.InputContentInfoCompat;
import androidx.core.view.inputmethod.InputConnectionCompat;

public class ClubmojiImeService extends InputMethodService {
    private LinearLayout root;
    private boolean shifted = false;
    private boolean symbols = false;

    @Override public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        EditorInfoCompat.setContentMimeTypes(attribute, new String[]{"image/png"});
    }

    @Override public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(4, 5, 4, 5);
        root.setBackgroundColor(Color.rgb(32, 35, 41));
        showLetters();
        return root;
    }

    private void showLetters() {
        root.removeAllViews();
        TextView brand = new TextView(this);
        brand.setText("CLUBMOJI   •   teclado + escudos");
        brand.setTextColor(Color.WHITE);
        brand.setGravity(Gravity.CENTER);
        brand.setTextSize(14);
        root.addView(brand, new LinearLayout.LayoutParams(-1, 34));
        addRow(symbols ? "1234567890" : "qwertyuiop");
        addRow(symbols ? "@#$%&-+()" : "asdfghjkl");
        addRow(symbols ? "*/:;!?'"" : "⇧zxcvbnm⌫");
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        addAction(actions, symbols ? "ABC" : "?123", 0.9f, () -> { symbols = !symbols; showLetters(); });
        addAction(actions, ",", 0.55f, () -> commit(","));
        addAction(actions, "🌐", 0.65f, () -> ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        addAction(actions, "Espaço", 2.8f, () -> commit(" "));
        addAction(actions, ".", 0.55f, () -> commit("."));
        addAction(actions, "↵", 0.8f, () -> commit("\n"));
        root.addView(actions, new LinearLayout.LayoutParams(-1, 52));
        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        addAction(tools, "⚽ Escudo de teste", 2.2f, this::sendDemoImage);
        addAction(tools, "Ocultar", 0.9f, this::requestHideSelf);
        root.addView(tools, new LinearLayout.LayoutParams(-1, 48));
    }

    private void addRow(String keys) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < keys.length(); i++) {
            final String key = String.valueOf(keys.charAt(i));
            Button b = keyButton(key.equals("⇧") ? "↑" : key);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 46, 1f);
            lp.setMargins(2, 2, 2, 2);
            row.addView(b, lp);
            b.setOnClickListener(v -> pressKey(key));
        }
        root.addView(row, new LinearLayout.LayoutParams(-1, 50));
    }

    private Button keyButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(16);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.setMinHeight(0); b.setMinimumHeight(0);
        return b;
    }

    private void addAction(LinearLayout row, String label, float weight, Runnable action) {
        Button b = keyButton(label);
        b.setTextSize(13);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 44, weight);
        lp.setMargins(2, 2, 2, 2);
        row.addView(b, lp);
        b.setOnClickListener(v -> action.run());
    }

    private void pressKey(String key) {
        if ("⇧".equals(key)) { shifted = !shifted; return; }
        if ("⌫".equals(key)) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.deleteSurroundingText(1, 0);
            return;
        }
        commit(shifted ? key.toUpperCase() : key);
        shifted = false;
    }

    private void commit(String value) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(value, 1);
    }

    private void sendDemoImage() {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo info = getCurrentInputEditorInfo();
        if (ic == null || info == null) return;
        String[] accepted = EditorInfoCompat.getContentMimeTypes(info);
        boolean supportsPng = false;
        if (accepted != null) for (String type : accepted) {
            if ("image/png".equals(type) || "image/*".equals(type)) supportsPng = true;
        }
        if (!supportsPng) {
            commit("[O app não aceita imagem inline neste campo] ");
            return;
        }
        Uri uri = Uri.parse("content://br.com.clubmoji.images/demo/crest.png");
        ClipDescription description = new ClipDescription("CLUBMOJI escudo demonstrativo", new String[]{"image/png"});
        InputContentInfoCompat content = new InputContentInfoCompat(uri, description, null);
        int flags = InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION;
        boolean sent = InputConnectionCompat.commitContent(ic, info, content, flags, new Bundle());
        if (!sent) commit("[Não foi possível inserir imagem aqui] ");
    }
}

package br.com.clubmoji;

import android.inputmethodservice.InputMethodService;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputConnection;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class ClubmojiImeService extends InputMethodService {
    private LinearLayout root;
    private boolean shifted = false;

    @Override public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(4, 6, 4, 6);
        root.setBackgroundColor(Color.rgb(35, 38, 44));

        TextView brand = new TextView(this);
        brand.setText("CLUBMOJI  •  teclado inicial");
        brand.setTextColor(Color.WHITE);
        brand.setGravity(Gravity.CENTER);
        brand.setTextSize(14);
        brand.setPadding(4, 4, 4, 8);
        root.addView(brand, new LinearLayout.LayoutParams(-1, 38));

        addRow("qwertyuiop");
        addRow("asdfghjkl");
        addRow("⇧zxcvbnm⌫");
        addActionRow();
        return root;
    }

    private void addRow(String keys) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < keys.length(); i++) {
            final String key = String.valueOf(keys.charAt(i));
            Button b = new Button(this);
            b.setText(key.equals("⇧") ? "↑" : key);
            b.setTextSize(17);
            b.setAllCaps(false);
            b.setPadding(0, 0, 0, 0);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 48, 1f);
            lp.setMargins(2, 2, 2, 2);
            row.addView(b, lp);
            b.setOnClickListener(v -> pressKey(key));
        }
        root.addView(row, new LinearLayout.LayoutParams(-1, 52));
    }

    private void addActionRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        addAction(row, "?123", 1f, () -> commit("123"));
        addAction(row, ",", 0.6f, () -> commit(","));
        addAction(row, "🌐", 0.7f, () -> ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        addAction(row, "Espaço", 3f, () -> commit(" "));
        addAction(row, ".", 0.6f, () -> commit("."));
        addAction(row, "↵", 1f, () -> commit("\n"));
        root.addView(row, new LinearLayout.LayoutParams(-1, 54));
    }

    private void addAction(LinearLayout row, String label, float weight, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 50, weight);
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
}

package br.com.clubmoji;

import android.inputmethodservice.InputMethodService;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class ClubmojiImeService extends InputMethodService {
    private LinearLayout root;
    private boolean symbols = false;
    private boolean football = false;
    private boolean upper = true;
    private String category = "Clubes BR";

    @Override public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(5, 5, 5, 5);
        root.setBackgroundColor(Color.rgb(10, 10, 12));
        render();
        return root;
    }

    @Override public void onStartInputView(android.view.inputmethod.EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        football = false;
        render();
    }

    private void render() {
        if (root == null) return;
        root.removeAllViews();
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        addButton(toolbar, "☺", 1, 44, () -> { football = !football; render(); });
        addButton(toolbar, "CLUBMOJI", 2, 44, () -> { football = !football; render(); });
        addButton(toolbar, "⌨", 1, 44, () -> { football = false; symbols = false; render(); });
        addButton(toolbar, "🌐", 1, 44, () -> ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, 46));

        if (football) {
            renderFootball();
            return;
        }
        addKeyRow("1234567890", 48);
        if (!symbols) {
            addKeyRow(upper ? "QWERTYUIOP" : "qwertyuiop", 64);
            addKeyRow(upper ? "ASDFGHJKL" : "asdfghjkl", 64);
            LinearLayout third = new LinearLayout(this);
            third.setGravity(Gravity.CENTER);
            addButton(third, "⇧", 1, 58, () -> { upper = !upper; render(); });
            String row = upper ? "ZXCVBNM" : "zxcvbnm";
            for (int i=0;i<row.length();i++) {
                final String k = row.substring(i,i+1);
                addButton(third, k, 1, 58, () -> commit(k));
            }
            addButton(third, "⌫", 1.25f, 58, this::deleteOne);
            root.addView(third, new LinearLayout.LayoutParams(-1, 64));
        } else {
            addKeyRow("@#$%&-+()", 58);
            addKeyRow("*/:;!?_'", 58);
            LinearLayout third = new LinearLayout(this);
            addButton(third, "ABC", 1, 58, () -> { symbols = false; render(); });
            addButton(third, "⌫", 1, 58, this::deleteOne);
            root.addView(third, new LinearLayout.LayoutParams(-1, 64));
        }
        LinearLayout bottom = new LinearLayout(this);
        addButton(bottom, symbols ? "ABC" : "?123", 1.2f, 54, () -> { symbols = !symbols; render(); });
        addButton(bottom, ",", .7f, 54, () -> commit(","));
        addButton(bottom, "Espaço", 4, 54, () -> commit(" "));
        addButton(bottom, ".", .7f, 54, () -> commit("."));
        addButton(bottom, "↵", 1.1f, 54, this::enter);
        root.addView(bottom, new LinearLayout.LayoutParams(-1, 58));
    }

    private void renderFootball() {
        TextView heading = new TextView(this);
        heading.setText("FUTEBOL  •  ESCUDOS E SELEÇÕES");
        heading.setTextColor(Color.WHITE);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.CENTER);
        root.addView(heading, new LinearLayout.LayoutParams(-1, 34));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        String[] categories = {"Clubes BR", "Mundo", "Seleções", "Competições"};
        for (String c : categories) addButton(tabs, c, 1, 42, () -> { category = c; render(); });
        root.addView(tabs, new LinearLayout.LayoutParams(-1, 48));

        TextView info = new TextView(this);
        info.setText("Categoria: " + category + "\nO catálogo oficial de escudos será exibido aqui. Não usamos escudos inventados.");
        info.setTextColor(Color.LTGRAY);
        info.setGravity(Gravity.CENTER);
        info.setTextSize(15);
        root.addView(info, new LinearLayout.LayoutParams(-1, 100));
        LinearLayout back = new LinearLayout(this);
        addButton(back, "ABC  Voltar ao teclado", 1, 52, () -> { football = false; render(); });
        root.addView(back, new LinearLayout.LayoutParams(-1, 56));
    }

    private void addKeyRow(String keys, int height) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        for (int i=0;i<keys.length();i++) {
            final String k = keys.substring(i,i+1);
            addButton(row, k, 1, height-4, () -> commit(k));
        }
        root.addView(row, new LinearLayout.LayoutParams(-1, height));
    }

    private void addButton(LinearLayout row, String label, float weight, int height, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(label.length() > 5 ? 11 : 17);
        b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(43, 43, 47)));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(1, 0, 1, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, height, weight);
        lp.setMargins(2, 3, 2, 3);
        row.addView(b, lp);
        b.setOnClickListener(v -> action.run());
    }

    private void commit(String value) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(value, 1);
    }
    private void deleteOne() {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.deleteSurroundingText(1, 0);
    }
    private void enter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            int action = getCurrentInputEditorInfo() == null ? 0 : getCurrentInputEditorInfo().imeOptions & 0xff;
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_GO ||
                action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH ||
                action == android.view.inputmethod.EditorInfo.IME_ACTION_SEND ||
                action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                ic.performEditorAction(action);
            } else {
                ic.commitText("\n", 1);
            }
        }
    }
}
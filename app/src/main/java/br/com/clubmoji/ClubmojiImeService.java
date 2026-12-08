package br.com.clubmoji;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class ClubmojiImeService extends InputMethodService {
    private LinearLayout root;
    private boolean symbols = false, football = false, clipboard = false, upper = true;
    private String category = "Clubes BR";
    private int accent = Color.rgb(0, 170, 220);

    @Override public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(4, 4, 4, 4);
        render();
        return root;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        football = false; clipboard = false;
        loadTheme();
        render();
    }

    private void loadTheme() {
        SharedPreferences p = getSharedPreferences("clubmoji", MODE_PRIVATE);
        accent = p.getInt("accent", Color.rgb(0,170,220));
        root.setBackgroundColor(p.getInt("background", Color.rgb(10,10,12)));
    }

    private void render() {
        if (root == null) return;
        loadTheme();
        root.removeAllViews();
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER);
        addButton(toolbar, "☺ Futebol", 1.3f, 44, () -> { football = !football; clipboard = false; render(); });
        addButton(toolbar, "📋", .7f, 44, () -> { clipboard = !clipboard; football = false; render(); });
        addButton(toolbar, "⌨", .7f, 44, () -> { football = false; clipboard = false; symbols = false; render(); });
        addButton(toolbar, "🌐", .7f, 44, () -> ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, 48));

        if (football) { renderFootball(); return; }
        if (clipboard) { renderClipboard(); return; }

        addKeyRow("1234567890", 48);
        if (!symbols) {
            addKeyRow(upper ? "QWERTYUIOP" : "qwertyuiop", 58);
            addKeyRow(upper ? "ASDFGHJKL" : "asdfghjkl", 58);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            addButton(row, "⇧", 1.15f, 56, () -> { upper = !upper; render(); });
            String letters = upper ? "ZXCVBNM" : "zxcvbnm";
            for (int i=0;i<letters.length();i++) {
                String key = letters.substring(i,i+1);
                addButton(row, key, 1, 56, () -> commit(key));
            }
            addButton(row, "⌫", 1.25f, 56, this::deleteOne);
            root.addView(row, new LinearLayout.LayoutParams(-1, 62));
        } else {
            addKeyRow("@#$%&-+()", 58);
            addKeyRow("*/:;!?_'", 58);
            LinearLayout row = new LinearLayout(this);
            addButton(row, "ABC", 1, 56, () -> { symbols = false; render(); });
            addButton(row, "⌫", 1, 56, this::deleteOne);
            root.addView(row, new LinearLayout.LayoutParams(-1, 62));
        }
        LinearLayout bottom = new LinearLayout(this);
        addButton(bottom, symbols ? "ABC" : "?123", 1.2f, 52, () -> { symbols = !symbols; render(); });
        addButton(bottom, ",", .7f, 52, () -> commit(","));
        addButton(bottom, "Espaço", 4, 52, () -> commit(" "));
        addButton(bottom, ".", .7f, 52, () -> commit("."));
        addButton(bottom, "↵", 1.1f, 52, this::enter);
        root.addView(bottom, new LinearLayout.LayoutParams(-1, 58));
    }

    private void renderClipboard() {
        TextView title = new TextView(this);
        title.setText("ÁREA DE TRANSFERÊNCIA");
        title.setTextColor(Color.WHITE); title.setGravity(Gravity.CENTER);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title, new LinearLayout.LayoutParams(-1, 42));
        ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence value = clip.getItemAt(0).coerceToText(this);
                Button paste = new Button(this);
                paste.setText(value == null ? "Colar último texto" : value);
                paste.setAllCaps(false);
                paste.setMaxLines(3);
                paste.setOnClickListener(v -> { if(value != null) commit(value.toString()); });
                root.addView(paste, new LinearLayout.LayoutParams(-1, 80));
            }
        } else {
            TextView empty = new TextView(this);
            empty.setText("Nenhum texto copiado. Copie um texto em qualquer aplicativo e volte aqui.");
            empty.setTextColor(Color.LTGRAY); empty.setGravity(Gravity.CENTER);
            root.addView(empty, new LinearLayout.LayoutParams(-1, 90));
        }
        LinearLayout actions = new LinearLayout(this);
        addButton(actions, "Voltar ao teclado", 1, 52, () -> { clipboard = false; render(); });
        root.addView(actions);
    }

    private void renderFootball() {
        TextView heading = new TextView(this);
        heading.setText("CLUBMOJI  •  FUTEBOL");
        heading.setTextColor(Color.WHITE); heading.setTypeface(null, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        root.addView(heading, new LinearLayout.LayoutParams(-1, 38));

        LinearLayout tabs = new LinearLayout(this);
        String[] categories = {"Jogo","Títulos","Campo","Torcida"};
        for (String c : categories) {
            addButton(tabs, c, 1, 42, () -> { category = c; render(); });
        }
        root.addView(tabs, new LinearLayout.LayoutParams(-1, 48));

        String[] items;
        switch (category) {
            case "Títulos":
                items = new String[]{"🏆","🥇","🥈","🥉","🏅","🎖️","⚽","🔥"};
                break;
            case "Campo":
                items = new String[]{"🥅","🏟️","🚩","🏁","📣","🟩","🟥","🟨"};
                break;
            case "Torcida":
                items = new String[]{"🙌","👏","💪","🎉","🎊","🥳","❤️","⭐"};
                break;
            default:
                category = "Jogo";
                items = new String[]{"⚽","🏃","👟","🧤","🦵","💥","🎯","📺"};
                break;
        }

        TextView hint = new TextView(this);
        hint.setText("Toque para inserir um símbolo de futebol na conversa");
        hint.setTextColor(Color.LTGRAY); hint.setGravity(Gravity.CENTER);
        root.addView(hint, new LinearLayout.LayoutParams(-1, 34));

        for (int i = 0; i < items.length; i += 4) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            for (int j = i; j < Math.min(i + 4, items.length); j++) {
                final String item = items[j];
                addButton(row, item, 1, 54, () -> commit(item));
            }
            root.addView(row, new LinearLayout.LayoutParams(-1, 58));
        }

        TextView limitation = new TextView(this);
        limitation.setText("Símbolos Unicode de futebol. Os escudos oficiais de clubes e seleções e as figurinhas personalizadas serão adicionados em uma etapa própria, com imagens licenciadas ou autorizadas.");
        limitation.setTextColor(Color.LTGRAY); limitation.setTextSize(11);
        limitation.setGravity(Gravity.CENTER); limitation.setPadding(8, 4, 8, 4);
        root.addView(limitation, new LinearLayout.LayoutParams(-1, 48));

        LinearLayout back = new LinearLayout(this);
        addButton(back, "ABC  Voltar ao teclado", 1, 48, () -> { football = false; render(); });
        root.addView(back);
    }

    private void addKeyRow(String keys, int height) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER);
        for (int i=0;i<keys.length();i++) {
            String key = keys.substring(i,i+1);
            addButton(row, key, 1, height-3, () -> commit(key));
        }
        root.addView(row, new LinearLayout.LayoutParams(-1, height));
    }

    private void addButton(LinearLayout row, String label, float weight, int height, Runnable action) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false);
        b.setTextSize(label.length()>5 ? 11 : 17);
        b.setTextColor(Color.WHITE);
        int bg = (label.equals("☺ Futebol") || label.equals("📋") || label.equals("⌨")) ? accent : Color.rgb(43,43,47);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(bg));
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(1,0,1,0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,height,weight);
        lp.setMargins(2,3,2,3); row.addView(b,lp);
        b.setOnClickListener(v -> action.run());
    }

    private void commit(String s) { InputConnection ic=getCurrentInputConnection(); if(ic!=null) ic.commitText(s,1); }
    private void deleteOne() { InputConnection ic=getCurrentInputConnection(); if(ic!=null) ic.deleteSurroundingText(1,0); }
    private void enter() {
        InputConnection ic=getCurrentInputConnection(); if(ic==null)return;
        EditorInfo info=getCurrentInputEditorInfo();
        int action=info==null?EditorInfo.IME_ACTION_NONE:info.imeOptions & EditorInfo.IME_MASK_ACTION;
        if(action==EditorInfo.IME_ACTION_GO || action==EditorInfo.IME_ACTION_SEARCH || action==EditorInfo.IME_ACTION_SEND || action==EditorInfo.IME_ACTION_DONE) ic.performEditorAction(action);
        else ic.commitText("\n",1);
    }
}
package br.com.clubmoji;

import android.app.AlertDialog;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import java.io.InputStream;
import android.widget.ImageView;
import android.net.Uri;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.MotionEvent;
import android.view.inputmethod.EditorInfo;
import android.text.InputType;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.view.textservice.SpellCheckerSession;
import android.view.textservice.SuggestionsInfo;
import android.view.textservice.TextInfo;
import android.view.textservice.TextServicesManager;
import android.widget.Button;
import android.widget.EditText;
import android.view.inputmethod.InputContentInfo;
import android.content.ClipDescription;
import android.widget.PopupMenu;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.CheckBox;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.text.Normalizer;
import org.json.JSONArray;

public class ClubmojiImeService extends InputMethodService {
    private final Handler suggestionHandler = new Handler(Looper.getMainLooper());
    private boolean backspaceHeld = false;
    private boolean backspaceRepeated = false;
    private final Runnable backspaceRepeat = new Runnable() {
        @Override public void run() {
            if (!backspaceHeld) return;
            backspaceRepeated = true;
            deleteOne();
            suggestionHandler.postDelayed(this, 45);
        }
    };
    private SpellCheckerSession spellCheckerSession;
    private String lastSpellRequest = "";
    private int spellRequestSequence = 0;
    private int pendingBoundarySequence = -1;
    private String pendingBoundaryWord = null;
    private String pendingBoundaryContext = null;
    private Runnable pendingSuggestionRefresh;
    private Runnable pendingSystemSpellRequest;
    private String cachedLearnedRaw = null;
    private final ArrayList<String> cachedLearnedWords = new ArrayList<>();
    private final java.util.HashMap<String, String> normalizedSuggestionCache = new java.util.HashMap<>();
    private final java.util.HashMap<String, String> correctionCache = new java.util.HashMap<>();
    private int lastSelectionStart = -1, lastSelectionEnd = -1;
    private LinearLayout root;
    private LinearLayout suggestionRow;
    private boolean symbols = false, football = false, clipboard = false, emoji = false, upper = true, settingsOpen = false;
    private String category = "Brasil";
    private String language = "pt-BR";
    private int accent = Color.rgb(0, 170, 220), accentSecondary = Color.rgb(20, 143, 168), surfaceBackground = Color.rgb(10, 10, 12);
    private int keyBackground = Color.rgb(29,35,44), keyBorder = Color.rgb(48,58,70);
    private ClipboardManager clipboardManager;
    private boolean voiceReceiverRegistered = false;
    private final BroadcastReceiver voiceReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String spoken = intent.getStringExtra("text");
            if (spoken != null && !spoken.trim().isEmpty()) {
                InputConnection ic = getCurrentInputConnection();
                if (ic != null) ic.commitText(spoken.trim(), 1);
                render();
            }
        }
    };
    private final ClipboardManager.OnPrimaryClipChangedListener clipboardListener = () -> {
        if (isPasswordField()) return;
        if (!getSharedPreferences("clubmoji", MODE_PRIVATE).getBoolean("clipboard_enabled", true)) return;
        if (clipboardManager == null || !clipboardManager.hasPrimaryClip()) return;
        ClipData clip = clipboardManager.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return;
        ClipData.Item item = clip.getItemAt(0);
        CharSequence copied = item.coerceToText(this);
        if (copied != null && copied.length() > 0) {
            saveClipboardItem(copied.toString());
        } else if (item.getUri() != null) {
            getSharedPreferences("clubmoji", MODE_PRIVATE).edit()
                .putString("clipboard_image_uri", item.getUri().toString())
                .putString("clipboard_image_label", clip.getDescription() == null ? "Imagem copiada" : clip.getDescription().getLabel().toString())
                .apply();
        }
        if (clipboard && root != null) render();
    };

    @Override public void onCreate() {
        super.onCreate();
    }

    @Override public void onDestroy() {
        if (clipboardManager != null) clipboardManager.removePrimaryClipChangedListener(clipboardListener);
        if (voiceReceiverRegistered) { unregisterReceiver(voiceReceiver); voiceReceiverRegistered = false; }
        cancelAutomaticWordSeparator();
        if (pendingSuggestionRefresh != null) suggestionHandler.removeCallbacks(pendingSuggestionRefresh);
        if (pendingSystemSpellRequest != null) suggestionHandler.removeCallbacks(pendingSystemSpellRequest);
        if (spellCheckerSession != null) { spellCheckerSession.close(); spellCheckerSession = null; }
        super.onDestroy();
    }

    @Override public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(4, 4, 4, 4);
        render();
        return root;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (!voiceReceiverRegistered) {
            ContextCompat.registerReceiver(this, voiceReceiver, new IntentFilter("br.com.clubmoji.VOICE_TEXT"), ContextCompat.RECEIVER_NOT_EXPORTED);
            voiceReceiverRegistered = true;
        }
        football = false; clipboard = false; emoji = false; symbols = false; upper = true;
        clipboardManager = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboardManager != null) {
            clipboardManager.removePrimaryClipChangedListener(clipboardListener);
            clipboardManager.addPrimaryClipChangedListener(clipboardListener);
        }
        loadTheme();
        openSpellChecker();
        render();
    }

    private void openSpellChecker() {
        if (spellCheckerSession != null) { spellCheckerSession.close(); spellCheckerSession = null; }
        try {
            TextServicesManager manager = (TextServicesManager)getSystemService(Context.TEXT_SERVICES_MANAGER_SERVICE);
            if (manager == null) return;
            java.util.Locale locale = java.util.Locale.forLanguageTag(language);
            spellCheckerSession = manager.newSpellCheckerSession(null, locale, new SpellCheckerSession.SpellCheckerSessionListener() {
                @Override public void onGetSuggestions(SuggestionsInfo[] results) {
                    if (results == null || results.length == 0 || isPasswordField()) return;
                    SuggestionsInfo info = results[0];
                    if (info == null || (info.getSequence() != spellRequestSequence && info.getSequence() != pendingBoundarySequence)) return;
                    // Ao terminar uma palavra, aplicar a primeira sugestão do corretor do Android
                    // somente quando ele sinalizar que a palavra NÃO está no dicionário.
                    // Palavras válidas (ex.: "saiu", "corrigiu") permanecem intactas.
                    boolean isBoundaryCheck = info.getSequence() == pendingBoundarySequence;
                    String boundaryOriginal = isBoundaryCheck ? pendingBoundaryWord : null;
                    String boundaryContext = isBoundaryCheck ? pendingBoundaryContext : null;
                    if (isBoundaryCheck) {
                        pendingBoundarySequence = -1;
                        pendingBoundaryWord = null;
                        pendingBoundaryContext = null;
                        int attributes = info.getSuggestionsAttributes();
                        boolean inDictionary = (attributes & SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY) != 0;
                        boolean looksLikeTypo = (attributes & SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO) != 0;
                        // Só corrige automaticamente quando o corretor identifica um provável erro.
                        if (!inDictionary && looksLikeTypo && info.getSuggestionsCount() > 0) {
                            String candidate = info.getSuggestionAt(0);
                            if (candidate != null && !candidate.trim().isEmpty()
                                    && !candidate.equalsIgnoreCase(boundaryOriginal)) {
                                final String original = boundaryOriginal;
                                final String expectedContext = boundaryContext;
                                suggestionHandler.postDelayed(() -> applyBoundarySpellCorrection(original, candidate, expectedContext), 60);
                            }
                        }
                        return;
                    }
                    ArrayList<String> alternatives = new ArrayList<>();
                    for (int i = 0; i < info.getSuggestionsCount() && alternatives.size() < 3; i++) {
                        String candidate = info.getSuggestionAt(i);
                        if (candidate != null && !candidate.trim().isEmpty() && !candidate.equalsIgnoreCase(lastSpellRequest) && !alternatives.contains(candidate)) alternatives.add(candidate);
                    }
                    if (alternatives.isEmpty()) return;
                    suggestionHandler.post(() -> applySystemSuggestions(alternatives, lastSpellRequest));
                }
                @Override public void onGetSentenceSuggestions(android.view.textservice.SentenceSuggestionsInfo[] results) { }
            }, true);
        } catch (Exception ignored) { spellCheckerSession = null; }
    }

    private void requestBoundarySpellCheck(String word) {
        if (spellCheckerSession == null || word == null || word.length() < 2 || isPasswordField()) return;
        pendingBoundaryWord = word;
        InputConnection current = getCurrentInputConnection();
        CharSequence context = current == null ? null : current.getTextBeforeCursor(96, 0);
        pendingBoundaryContext = context == null ? null : context.toString();
        int sequence = ++spellRequestSequence;
        pendingBoundarySequence = sequence;
        try { spellCheckerSession.getSuggestions(new TextInfo(word, 0, sequence), 5); }
        catch (Exception ignored) { pendingBoundarySequence = -1; pendingBoundaryWord = null; pendingBoundaryContext = null; }
    }

    private void applyBoundarySpellCorrection(String original, String candidate, String expectedContext) {
        if (isPasswordField() || original == null || candidate == null) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence before = ic.getTextBeforeCursor(64, 0);
        if (before == null) return;
        String value = before.toString();
        if (expectedContext == null || !value.endsWith(expectedContext)) return;
        int end = value.length();
        while (end > 0 && Character.isWhitespace(value.charAt(end - 1))) end--;
        int wordEnd = end;
        if (wordEnd > 0 && ",.;:!?".indexOf(value.charAt(wordEnd - 1)) >= 0) wordEnd--;
        int wordStart = wordEnd;
        while (wordStart > 0 && (Character.isLetter(value.charAt(wordStart - 1))
                || Character.getType(value.charAt(wordStart - 1)) == Character.NON_SPACING_MARK)) wordStart--;
        if (!value.substring(wordStart, wordEnd).equalsIgnoreCase(original)) return;
        if (wordStart > 0 && Character.isLetter(value.charAt(wordStart - 1))) return;
        String replacement = candidate;
        if (Character.isUpperCase(value.charAt(wordStart))) replacement = replacement.substring(0,1).toUpperCase(java.util.Locale.forLanguageTag(language)) + replacement.substring(1);
        try {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(wordEnd - wordStart, 0);
            ic.commitText(replacement, 1);
            rememberWord(replacement);
        } finally {
            try { ic.endBatchEdit(); } catch (Exception ignored) { }
        }
    }

    private void requestSystemSuggestions(String word) {
        if (word == null || word.length() < 2 || isPasswordField()) return;
        lastSpellRequest = word;
        final int sequence = ++spellRequestSequence; // invalida respostas antigas imediatamente
        if (pendingSystemSpellRequest != null) suggestionHandler.removeCallbacks(pendingSystemSpellRequest);
        pendingSystemSpellRequest = () -> {
            pendingSystemSpellRequest = null;
            if (sequence != spellRequestSequence || spellCheckerSession == null || isPasswordField()) return;
            try { spellCheckerSession.getSuggestions(new TextInfo(word, 0, sequence), 5); }
            catch (Exception ignored) { }
        };
        suggestionHandler.postDelayed(pendingSystemSpellRequest, 90);
    }

    // Substitui a palavra inteira ao redor do cursor; evita anexar a sugestão e duplicar o erro.
    private boolean replaceCurrentWord(InputConnection ic, String expectedWord, String candidate) {
        if (ic == null || expectedWord == null || expectedWord.isEmpty()
                || candidate == null || candidate.trim().isEmpty() || isPasswordField()) return false;
        CharSequence beforeSeq = ic.getTextBeforeCursor(96, 0);
        CharSequence afterSeq = ic.getTextAfterCursor(96, 0);
        String before = beforeSeq == null ? "" : beforeSeq.toString();
        String after = afterSeq == null ? "" : afterSeq.toString();
        int start = before.length();
        while (start > 0 && (Character.isLetter(before.charAt(start - 1))
                || Character.getType(before.charAt(start - 1)) == Character.NON_SPACING_MARK)) start--;
        int end = 0;
        while (end < after.length() && (Character.isLetter(after.charAt(end))
                || Character.getType(after.charAt(end)) == Character.NON_SPACING_MARK)) end++;
        String actual = before.substring(start) + after.substring(0, end);
        if (!actual.equalsIgnoreCase(expectedWord)) {
            refreshSuggestions();
            return false;
        }
        String replacement = candidate.trim();
        if (!actual.isEmpty() && Character.isUpperCase(actual.codePointAt(0))) {
            int firstLength = Character.charCount(replacement.codePointAt(0));
            replacement = replacement.substring(0, firstLength).toUpperCase(java.util.Locale.forLanguageTag(language))
                    + replacement.substring(firstLength);
        }
        try {
            ic.beginBatchEdit();
            ic.deleteSurroundingText(before.length() - start, end);
            ic.commitText(replacement, 1);
            rememberWord(replacement);
            return true;
        } finally {
            try { ic.endBatchEdit(); } catch (Exception ignored) { }
        }
    }

    private void applySystemSuggestions(ArrayList<String> alternatives, String requestedWord) {
        if (root == null || suggestionRow == null || requestedWord == null || !requestedWord.equals(lastSpellRequest) || isPasswordField()) return;
        InputConnection ic = getCurrentInputConnection();
        CharSequence before = ic == null ? null : ic.getTextBeforeCursor(48, 0);
        String text = before == null ? "" : before.toString();
        int start = text.length();
        while (start > 0 && Character.isLetter(text.charAt(start - 1))) start--;
        if (!text.substring(start).equalsIgnoreCase(requestedWord)) return;
        for (int i = 0; i < suggestionRow.getChildCount(); i++) {
            TextView choice = (TextView)suggestionRow.getChildAt(i);
            choice.setText(" ");
            choice.setTextColor(Color.TRANSPARENT);
            choice.setClickable(false);
            choice.setFocusable(false);
            choice.setOnClickListener(null);
        }
        int index = 0;
        for (String candidate : alternatives) {
            if (index >= suggestionRow.getChildCount()) break;
            TextView choice = (TextView)suggestionRow.getChildAt(index++);
            choice.setText(candidate);
            choice.setTextColor(Color.WHITE);
            choice.setClickable(true);
            choice.setFocusable(true);
            choice.setOnClickListener(v -> {
                InputConnection current = getCurrentInputConnection();
                if (current == null) return;
                replaceCurrentWord(current, requestedWord, candidate);
                refreshSuggestions();
            });
        }
    }

    @Override public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd, int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
        if (newSelStart != newSelEnd || newSelStart < 0 || isPasswordField()) return;
        if (newSelStart == lastSelectionStart && newSelEnd == lastSelectionEnd) return;
        lastSelectionStart = newSelStart;
        lastSelectionEnd = newSelEnd;
        if (pendingSuggestionRefresh != null) suggestionHandler.removeCallbacks(pendingSuggestionRefresh);
        pendingSuggestionRefresh = () -> {
            pendingSuggestionRefresh = null;
            renderSuggestions();
        };
        suggestionHandler.postDelayed(pendingSuggestionRefresh, 55);
    }

    @Override public void onFinishInputView(boolean finishingInput) {
        if (clipboardManager != null) {
            clipboardManager.removePrimaryClipChangedListener(clipboardListener);
        }
        super.onFinishInputView(finishingInput);
    }

    private void loadTheme() {
        SharedPreferences p = getSharedPreferences("clubmoji", MODE_PRIVATE);
        accent = p.getInt("accent", Color.rgb(0,170,220));
        accentSecondary = p.getInt("accent_secondary", accent);
        surfaceBackground = p.getInt("background", Color.rgb(10,10,12));
        keyBackground = p.getInt("key_background", Color.rgb(29,35,44));
        keyBorder = p.getInt("key_border", Color.rgb(48,58,70));
        language = p.getString("keyboard_language", "pt-BR");
        int themeIndex = Math.max(0, Math.min(11, p.getInt("theme_index", 0)));
        String[] themeMarks = {"CM","SPFC","CRF","SEP","BR","ARG","RM","FCB","MC","CM","INT","JUV"};
        root.setBackground(new KeyboardWallpaperDrawable(surfaceBackground, keyBackground, accent, themeMarks[themeIndex]));
        root.setPadding(5, 4, 5, 4);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
    }

    private void render() {
        if (root == null) return;
        loadTheme();
        root.removeAllViews();
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER);
        toolbar.setPadding(2, 2, 2, 2);
        toolbar.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{surfaceBackground, keyBackground}));
        toolbar.setElevation(2f);
        addButton(toolbar, currentThemeMark(), 1, heightPx(54), () -> { football = !football; clipboard = false; emoji = false; render(); });
        addButton(toolbar, "☺", 1, heightPx(54), () -> { emoji = !emoji; football = false; clipboard = false; render(); });
        addButton(toolbar, "▤", 1, heightPx(54), () -> { if (isPasswordField()) { android.widget.Toast.makeText(this, "Área de transferência desativada em campos de senha.", android.widget.Toast.LENGTH_SHORT).show(); return; } clipboard = !clipboard; football = false; emoji = false; render(); });
        addButton(toolbar, "✦", 1, heightPx(54), this::showEditingTools);
        addButton(toolbar, "⚙", 1, heightPx(54), this::showKeyboardSettings);
        addButton(toolbar, "🌐", 1, heightPx(54), this::showLanguageMenu);
        int heightLevel = Math.max(0, Math.min(8, getSharedPreferences("clubmoji", MODE_PRIVATE).getInt("keyboard_height", 3)));
        int toolbarHeight = heightPx(60);
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, toolbarHeight));

        if (settingsOpen) { renderKeyboardSettings(); applyOneHandLayout(); return; }
        if (football) { renderFootball(); applyOneHandLayout(); return; }
        if (emoji) { renderEmojiPanel(); applyOneHandLayout(); return; }
        if (clipboard && !isPasswordField() && getSharedPreferences("clubmoji", MODE_PRIVATE).getBoolean("clipboard_enabled", true)) { renderClipboard(); applyOneHandLayout(); return; }
        if (clipboard) clipboard = false;

        if (isNumericInput()) { renderNumericKeyboard(); applyOneHandLayout(); return; }

        SharedPreferences keyboardPrefs = getSharedPreferences("clubmoji", MODE_PRIVATE);
        if (keyboardPrefs.getBoolean("suggestions", true)) renderSuggestions();
        if (keyboardPrefs.getBoolean("number_row", false)) addKeyRow("1234567890", heightPx(54));
        if (!symbols) {
            int keyHeight = heightPx(46);
            addKeyRow(upper ? "QWERTYUIOP" : "qwertyuiop", keyHeight);
            addKeyRow(upper ? (language.equals("es-ES") ? "ASDFGHJKLÑ" : "ASDFGHJKL") : (language.equals("es-ES") ? "asdfghjklñ" : "asdfghjkl"), keyHeight);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            addButton(row, "⇧", 1.35f, keyHeight, () -> { upper = !upper; render(); });
            String letters = upper ? "ZXCVBNM" : "zxcvbnm";
            for (int i=0;i<letters.length();i++) {
                String key = letters.substring(i,i+1);
                addButton(row, key, 1, keyHeight, () -> commit(key));
            }
            addButton(row, "⌫", 1.55f, keyHeight, this::deleteOne);
            root.addView(row, new LinearLayout.LayoutParams(-1, keyHeight + 4));
        } else {
            addKeyRow("@#$%&-+()", heightPx(46));
            addKeyRow("*/:;!?_'", heightPx(46));
            LinearLayout row = new LinearLayout(this);
            addButton(row, "ABC", 1, heightPx(46), () -> { symbols = false; render(); });
            addButton(row, "⌫", 1, heightPx(46), this::deleteOne);
            root.addView(row, new LinearLayout.LayoutParams(-1, heightPx(50)));
        }
        LinearLayout bottom = new LinearLayout(this);
        addButton(bottom, symbols ? "ABC" : "?123", 1.35f, heightPx(44), () -> { symbols = !symbols; render(); });
        addButton(bottom, ",", .85f, heightPx(44), () -> commit(","));
        addButton(bottom, languageBadge(), 4.2f, heightPx(44), () -> commit(" "));
        addButton(bottom, ".", .85f, heightPx(44), () -> commit("."));
        addButton(bottom, enterLabel(), 1.35f, heightPx(44), this::enter);
        int bottomHeight = heightPx(44);
        for (int i = 0; i < bottom.getChildCount(); i++) {
            View child = bottom.getChildAt(i);
            LinearLayout.LayoutParams oldParams = (LinearLayout.LayoutParams) child.getLayoutParams();
            child.setLayoutParams(new LinearLayout.LayoutParams(0, bottomHeight - 4, oldParams.weight));
        }
        root.addView(bottom, new LinearLayout.LayoutParams(-1, bottomHeight));
        applyKeyboardWidth();
        applyOneHandLayout();
    }

    private void applyKeyboardWidth() {
        if (root == null) return;
        SharedPreferences p = getSharedPreferences("clubmoji", MODE_PRIVATE);
        int percent = Math.max(60, Math.min(100, p.getInt("keyboard_width", 100)));
        int available = getResources().getDisplayMetrics().widthPixels - dp(10);
        int target = Math.max(dp(240), available * percent / 100);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
                lp.width = target;
                child.setLayoutParams(lp);
            }
        }
    }

    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private boolean isNumericInput() {
        EditorInfo info=getCurrentInputEditorInfo();
        if(info==null) return false;
        int inputClass=info.inputType & InputType.TYPE_MASK_CLASS;
        return inputClass==InputType.TYPE_CLASS_NUMBER || inputClass==InputType.TYPE_CLASS_PHONE;
    }

    private void renderNumericKeyboard() {
        EditorInfo info=getCurrentInputEditorInfo();
        int inputClass=info==null?InputType.TYPE_CLASS_NUMBER:info.inputType & InputType.TYPE_MASK_CLASS;
        String[][] rows=inputClass==InputType.TYPE_CLASS_PHONE
            ? new String[][]{{"1","2","3"},{"4","5","6"},{"7","8","9"},{"+*#","0","⌫"}}
            : new String[][]{{"1","2","3"},{"4","5","6"},{"7","8","9"},{"-","0",(info!=null && (info.inputType & InputType.TYPE_NUMBER_FLAG_DECIMAL)!=0)?".":"⌫"}};
        for(String[] keys:rows) {
            LinearLayout row=new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            for(String key:keys) {
                addButton(row,key,1,heightPx(60),()->{
                    if("⌫".equals(key)) deleteOne();
                    else if("+*#".equals(key)) showPhoneSymbols();
                    else commit(key);
                });
            }
            root.addView(row,new LinearLayout.LayoutParams(-1,heightPx(64)));
        }
        LinearLayout bottom=new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        addButton(bottom,"⌫",1,heightPx(44),this::deleteOne);
        addButton(bottom,"🌐",1,heightPx(44),this::showLanguageMenu);
        addButton(bottom,enterLabel(),1.4f,heightPx(44),this::enter);
        root.addView(bottom,new LinearLayout.LayoutParams(-1,heightPx(48)));
    }

    private void showPhoneSymbols() {
        new AlertDialog.Builder(this)
            .setTitle("Símbolos do telefone")
            .setItems(new String[]{"+","*","#","⌫"},(dialog,which)->{
                String[] values={"+","*","#",""};
                if(which==3) deleteOne(); else commit(values[which]);
            }).show();
    }

    private int selectedEmojiCategory = 0;

    private static final String[] EMOJI_CATEGORIES = {
        "😀 😃 😄 😁 😆 😅 😂 🤣 🥲 🥹 ☺️ 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥸 🤩 🥳 🙂‍↕️ 🙂‍↔️ 😏 😒 😞 😔 😟 😕 🙁 ☹️ 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😶‍🌫️ 😱 😨 😰 😥 😓 🤗 🤔 🫣 🤭 🫢 🫡 🤫 🫠 🤥 😶 😐 😑 😬 🫨 🫥 😮 😯 😦 😧 😮‍💨 😲 🥱 😴 🤤 😪 😵 😵‍💫 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤕",
        "👋 🤚 🖐️ ✋ 🖖 🫱 🫲 🫳 🫴 👌 🤌 🤏 ✌️ 🤞 🫰 🤟 🤘 🤙 👈 👉 👆 🖕 👇 ☝️ 🫵 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 🫶 👐 🤲 🤝 🙏 ✍️ 💅 🤳 💪 🦾 🦿 🦵 🦶 👂 🦻 👃 🧠 🫀 🫁 🦷 🦴 👀 👁️ 👅 👄 🫦 👶 🧒 👦 👧 🧑 👨 👩 🧔 👱 🧓 👴 👵 🙍 🙎 🙅 🙆 💁 🙋 🧏 🙇 🤦 🤷 🧑‍⚕️ 🧑‍🎓 🧑‍🏫 🧑‍⚖️ 🧑‍🌾 🧑‍🍳 🧑‍🔧 🧑‍💻 🧑‍🚀 🧑‍🚒 👮 🕵️ 💂 🥷 👷 🤴 👸 👳 🧕 🤵 👰 🤰 🫃 🫄 🤱 👼 🎅 🤶 🧑‍🎄",
        "🐵 🙈 🙉 🙊 🐒 🦍 🦧 🐶 🐕 🦮 🐕‍🦺 🐩 🐺 🦊 🦝 🐱 🐈 🐈‍⬛ 🦁 🐯 🐅 🐆 🐴 🫎 🫏 🐎 🦄 🦓 🦌 🦬 🐮 🐂 🐃 🐄 🐷 🐖 🐗 🐽 🐏 🐑 🐐 🐪 🐫 🦙 🦒 🐘 🦣 🦏 🦛 🐭 🐁 🐀 🐹 🐰 🐇 🐿️ 🦫 🦔 🦇 🐻 🐻‍❄️ 🐨 🐼 🦥 🦦 🦨 🦘 🦡 🐾 🦃 🐔 🐓 🐣 🐤 🐥 🐦 🐧 🕊️ 🦅 🦆 🦢 🦉 🦤 🪶 🦩 🦚 🦜 🪽 🐸 🐊 🐢 🦎 🐍 🐲 🐉 🦕 🦖 🐳 🐋 🐬 🦭 🐟 🐠 🐡 🦈 🐙 🐚 🪸 🪼 🦀 🦞 🦐 🦑 🦪 🪲 🐌 🦋 🐛 🐜 🐝 🪱 🐞 🦗 🕷️ 🕸️ 🦂 🦟 🪰 🪳 🪻",
        "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🫐 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🫒 🥑 🍆 🥔 🥕 🌽 🌶️ 🫑 🥒 🥬 🥦 🧄 🧅 🍄 🥜 🫘 🌰 🍞 🥐 🥖 🫓 🥨 🥯 🥞 🧇 🧀 🍖 🍗 🥩 🥓 🍔 🍟 🍕 🌭 🥪 🌮 🌯 🫔 🥙 🧆 🥚 🍳 🥘 🍲 🫕 🥣 🥗 🍿 🧈 🧂 🥫 🍱 🍘 🍙 🍚 🍛 🍜 🍝 🍠 🍢 🍣 🍤 🍥 🥮 🍡 🥟 🥠 🥡 🦪 🍦 🍧 🍨 🍩 🍪 🎂 🍰 🧁 🥧 🍫 🍬 🍭 🍮 🍯 🍼 🥛 ☕ 🫖 🍵 🍶 🍾 🍷 🍸 🍹 🍺 🍻 🥂 🥃 🫗 🥤 🧋 🧃 🧉",
        "⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🥏 🎱 🪀 🏓 🏸 🏒 🏑 🥍 🏏 🪃 🥅 ⛳ 🪁 🏹 🎣 🤿 🥊 🥋 🎽 🛹 🛼 🛷 ⛸️ 🥌 🎿 ⛷️ 🏂 🏋️ 🤼 🤸 ⛹️ 🤺 🏇 🧘 🏄 🏊 🤽 🚣 🧗 🚵 🚴 🏆 🥇 🥈 🥉 🏅 🎖️ 🏵️ 🎗️ 🎫 🎟️ 🎪 🤹 🎭 🩰 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🪘 🎷 🎺 🪗 🎸 🪕 🎻 🪈 🎲 ♟️ 🎯 🎳 🎮 🎰 🧩",
        "🚗 🚕 🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚐 🛻 🚚 🚛 🚜 🛵 🏍️ 🛺 🚲 🛴 🛹 🛼 🚏 🛣️ 🛤️ 🚦 🚥 🚧 ⚓ 🛟 ⛵ 🚤 🛳️ ⛴️ 🚢 ✈️ 🛩️ 🛫 🛬 🪂 💺 🚁 🚟 🚠 🚡 🛰️ 🚀 🛸 🌍 🌎 🌏 🌐 🗺️ 🧭 🏔️ ⛰️ 🌋 🗻 🏕️ 🏖️ 🏜️ 🏝️ 🏞️ 🏟️ 🏛️ 🏗️ 🧱 🪨 🪵 🛖 🏘️ 🏚️ 🏠 🏡 🏢 🏣 🏤 🏥 🏦 🏨 🏩 🏪 🏫 🏬 🏭 🏯 🏰 💒 🗼 🗽 ⛪ 🕌 🛕 🕍 ⛩️ 🕋 ⛲ ⛺ 🌁 🌃 🏙️ 🌄 🌅 🌆 🌇 🌉 ♨️ 🎠 🛝 🎡 🎢 💈 🎪",
        "⌚ 📱 📲 💻 ⌨️ 🖥️ 🖨️ 🖱️ 🖲️ 💽 💾 💿 📀 🎥 🎞️ 📽️ 📷 📸 📹 📼 🔍 🔎 🕯️ 💡 🔦 🏮 🪔 📔 📕 📖 📗 📘 📙 📚 📓 📒 📃 📜 📄 📰 🗞️ 📑 🔖 🏷️ 💰 🪙 💴 💵 💶 💷 💸 💳 🧾 💹 ✉️ 📧 📨 📩 📤 📥 📦 📫 📪 📬 📭 📮 🗳️ ✏️ ✒️ 🖋️ 🖊️ 🖌️ 🖍️ 📝 💼 📁 📂 🗂️ 📅 📆 🗒️ 🗓️ 📇 📈 📉 📊 📋 📌 📍 📎 🖇️ 📏 📐 ✂️ 🗃️ 🗄️ 🗑️ 🔒 🔓 🔏 🔐 🔑 🗝️ 🔨 🪓 ⛏️ ⚒️ 🛠️ 🗡️ ⚔️ 💣 🪃 🏹 🛡️ 🔧 🔩 ⚙️ 🗜️ ⚖️ 🦯 🔗 ⛓️ 🪝 🧰 🧲 🪜 ⚗️ 🧪 🧫 🧬 🔬 🔭 📡 💉 🩸 💊 🩹 🩺 🩻 🚪 🛗 🪞 🪟 🛏️ 🛋️ 🪑 🚽 🪠 🚿 🛁 🪤 🪒 🧴 🧷 🧹 🧺 🧻 🪣 🧼 🫧 🪥 🧽 🧯 🛒 🚬 ⚰️ 🪦 ⚱️ 🧿 🪬 🪩 🪫 🔋 🔌",
        "❤️ 🧡 💛 💚 💙 🩵 💜 🤎 🖤 🩶 🤍 💔 ❤️‍🔥 ❤️‍🩹 💕 💞 💓 💗 💖 💘 💝 💟 ❣️ 💌 💋 💯 💢 💥 💫 💦 💨 🕳️ 💬 👁️‍🗨️ 🗨️ 🗯️ 💭 💤 ✨ ⭐ 🌟 🌠 ☀️ 🌤️ ⛅ 🌥️ ☁️ 🌦️ 🌧️ ⛈️ 🌩️ 🌨️ ❄️ ☃️ ⛄ 🌬️ 💨 🌪️ 🌫️ 🌈 ☔ ⚡ 🔥 💧 🌊 🎃 🎄 🎆 🎇 🧨 ✨ 🎈 🎉 🎊 🎋 🎍 🎎 🎏 🎐 🎑 🧧 🎀 🎁 🎗️ 🎟️ 🎫 🎖️ 🏆 🏅 🥇 🥈 🥉 ⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 ♠️ ♥️ ♦️ ♣️ 🃏 🀄 🎴",
        "🏳️ 🏴 🏁 🚩 🏳️‍🌈 🏳️‍⚧️ 🏴‍☠️ 🇧🇷 🇦🇷 🇺🇸 🇬🇧 🇫🇷 🇩🇪 🇮🇹 🇪🇸 🇵🇹 🇯🇵 🇰🇷 🇨🇳 🇲🇽 🇨🇦 🇦🇺 🇳🇱 🇧🇪 🇨🇭 🇺🇾 🇨🇱 🇨🇴 🇵🇪 🇵🇾 🇧🇴 🇻🇪 🇪🇨 🇮🇳 🇷🇺 🇺🇦 🇸🇦 🇿🇦 🇪🇬 🇳🇬 🇸🇪 🇳🇴 🇩🇰 🇫🇮 🇵🇱 🇬🇷 🇹🇷 🇮🇱 🇮🇷 🇮🇩 🇹🇭 🇻🇳 🇵🇭 🇳🇿 🇮🇪 🇦🇹 🇨🇿 🇭🇷 🇷🇸 🇲🇦 🇹🇳 🇸🇳 🇨🇲 🇬🇭 🇯🇲 🇨🇺 🇩🇴 🇵🇷 🇭🇳 🇨🇷 🇵🇦 🇬🇹 🇸🇻 🇳🇮 🇮🇸 🇱🇺 🇸🇬 🇲🇾 🇵🇰 🇧🇩 🇳🇵 🇱🇰 🇰🇪 🇪🇹 🇹🇿 🇺🇬 🇦🇴 🇲🇿 🇿🇼 🇿🇲 🇧🇼 🇳🇦 🇫🇯 🇵🇬 🇼🇸 🇹🇴 🇺🇳",
        "🏳️ 🏴 🏁 🚩 🏳️‍🌈 🏳️‍⚧️ 🏴‍☠️"
    };

    private void renderEmojiPanel() {
        TextView heading = new TextView(this);
        heading.setText("EMOJIS DO SISTEMA  •  PADRÃO UNICODE");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(13);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        root.addView(heading, new LinearLayout.LayoutParams(-1, heightPx(34)));
        String[] names = {"Rostos","Pessoas","Animais","Comidas","Esportes","Lugares","Objetos","Símbolos","Bandeiras","CLUBMOJI"};
        LinearLayout tabs = new LinearLayout(this);
        tabs.setGravity(Gravity.CENTER);
        for (int i=0;i<names.length;i++) {
            final int group=i;
            TextView tab = new TextView(this);
            tab.setText(names[i]);
            tab.setTextColor(Color.WHITE);
            tab.setTextSize(9);
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), new GradientDrawable() {{ setColor(group==selectedEmojiCategory?accent:keyBackground); setCornerRadius(dp(8)); }}, null));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0,heightPx(38),1f);
            tp.setMargins(1,1,1,1);
            tabs.addView(tab,tp);
            tab.setOnClickListener(v -> { selectedEmojiCategory=group; renderEmojiGroup(group); });
        }
        root.addView(tabs,new LinearLayout.LayoutParams(-1,heightPx(42)));
        LinearLayout pane = new LinearLayout(this);
        pane.setOrientation(LinearLayout.VERTICAL);
        root.addView(pane,new LinearLayout.LayoutParams(-1,0,1f));
        LinearLayout bottom = new LinearLayout(this);
        addButton(bottom,"ABC  Voltar",1,heightPx(40),()->{emoji=false;render();});
        root.addView(bottom,new LinearLayout.LayoutParams(-1,heightPx(42)));
        renderEmojiGroup(selectedEmojiCategory);
    }

    private void renderClubEmojiGroup() {
        LinearLayout pane = (LinearLayout) root.getChildAt(3);
        pane.removeAllViews();

        TextView heading = new TextView(this);
        heading.setText("ESCUDOS DE CLUBES • CATÁLOGO DEMONSTRATIVO");
        heading.setTextColor(accentSecondary);
        heading.setTextSize(12);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        pane.addView(heading, new LinearLayout.LayoutParams(-1, heightPx(34)));

        TextView instruction = new TextView(this);
        instruction.setText("Toque em um escudo para tentar inserir na conversa");
        instruction.setTextColor(Color.LTGRAY);
        instruction.setTextSize(10);
        instruction.setGravity(Gravity.CENTER);
        pane.addView(instruction, new LinearLayout.LayoutParams(-1, heightPx(24)));

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        LinearLayout firstRow = new LinearLayout(this);
        firstRow.setGravity(Gravity.CENTER);
        firstRow.setPadding(dp(8), dp(5), dp(8), dp(5));
        addClubEmoji(firstRow, "spfc", "SÃO PAULO FC");
        addClubEmoji(firstRow, "flamengo", "FLAMENGO");
        content.addView(firstRow, new LinearLayout.LayoutParams(-1, heightPx(112)));

        LinearLayout secondRow = new LinearLayout(this);
        secondRow.setGravity(Gravity.CENTER);
        secondRow.setPadding(dp(8), dp(5), dp(8), dp(5));
        addClubEmoji(secondRow, "palmeiras", "PALMEIRAS");
        addClubEmoji(secondRow, "brasil", "SELEÇÃO BRASILEIRA");
        content.addView(secondRow, new LinearLayout.LayoutParams(-1, heightPx(112)));

        scroll.addView(content);
        pane.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView compatibility = new TextView(this);
        compatibility.setText("A imagem inline depende do aplicativo de conversa aceitar conteúdo enviado pelo teclado; nem todos exibem o escudo dentro da mensagem.");
        compatibility.setTextColor(Color.LTGRAY);
        compatibility.setTextSize(9);
        compatibility.setGravity(Gravity.CENTER);
        compatibility.setPadding(dp(8), dp(2), dp(8), dp(2));
        pane.addView(compatibility, new LinearLayout.LayoutParams(-1, heightPx(42)));
    }

    private void addClubEmoji(LinearLayout parent, String id, String name) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        GradientDrawable tile = new GradientDrawable();
        tile.setColor(keyBackground); tile.setCornerRadius(dp(10)); tile.setStroke(dp(1),keyBorder);
        item.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF),tile,null));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-1,1f);
        params.setMargins(dp(5),dp(2),dp(5),dp(2)); parent.addView(item,params);
        ImageView image=new ImageView(this); image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setContentDescription("Escudo de "+name);
        item.addView(image,new LinearLayout.LayoutParams(dp(34),dp(34)));
        TextView label=new TextView(this); label.setText(name); label.setTextColor(Color.WHITE);
        label.setTextSize(9); label.setGravity(Gravity.CENTER);
        item.addView(label,new LinearLayout.LayoutParams(-1,heightPx(24)));
        Uri uri=Uri.parse("content://br.com.clubmoji.crestprovider/"+id+".png");
        new Thread(() -> {
            android.graphics.Bitmap bitmap=null;
            try(InputStream stream=getContentResolver().openInputStream(uri)){if(stream!=null)bitmap=BitmapFactory.decodeStream(stream);}
            catch(Exception ignored){}
            final android.graphics.Bitmap result=bitmap;
            image.post(() -> { if(result!=null){image.setImageBitmap(result);item.setOnClickListener(v->insertClubCrest(id,name));}
                else label.setText(name+" • indisponível"); });
        },"clubmoji-emoji-"+id).start();
    }

    private void renderEmojiGroup(int group) {
        if (root == null) return;
        selectedEmojiCategory=group;
        LinearLayout pane = (LinearLayout) root.getChildAt(3);
        pane.removeAllViews();
        if (group == 9) { renderClubEmojiGroup(); return; }
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        String[] items = EMOJI_CATEGORIES[Math.max(0,Math.min(8,group))].split("\\s+");
        for (int i=0;i<items.length;i+=8) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            for (int j=i;j<Math.min(i+8,items.length);j++) {
                final String value=items[j];
                addButton(row,value,1,heightPx(48),()->commit(value));
            }
            content.addView(row,new LinearLayout.LayoutParams(-1,heightPx(52)));
        }
        scroll.addView(content);
        pane.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
    }

    private void showKeyboardSettings() {
        try {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            intent.putExtra("open_keyboard_settings", true);
            startActivity(intent);
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "Não foi possível abrir as configurações do CLUBMOJI.", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void renderKeyboardSettings() {
        SharedPreferences prefs = getSharedPreferences("clubmoji", MODE_PRIVATE);
        TextView title = new TextView(this);
        title.setText("⚙ CONFIGURAÇÕES DO TECLADO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setGravity(Gravity.CENTER);
        title.setPadding(dp(8), dp(10), dp(8), dp(10));
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(44)));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(4), dp(14), dp(4));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(panel);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        CheckBox suggestionsBox = new CheckBox(this);
        suggestionsBox.setText("Mostrar sugestões de palavras");
        suggestionsBox.setTextColor(Color.WHITE);
        suggestionsBox.setChecked(prefs.getBoolean("suggestions", true));
        panel.addView(suggestionsBox);
        CheckBox correctionBox = new CheckBox(this);
        correctionBox.setText("Correção automática");
        correctionBox.setTextColor(Color.WHITE);
        correctionBox.setChecked(prefs.getBoolean("auto_correct", true));
        panel.addView(correctionBox);
        CheckBox autoSpaceBox = new CheckBox(this);
        autoSpaceBox.setText("Inserir espaço automaticamente");
        autoSpaceBox.setTextColor(Color.WHITE);
        autoSpaceBox.setChecked(prefs.getBoolean("auto_space", false));
        panel.addView(autoSpaceBox);
        CheckBox clipboardBox = new CheckBox(this);
        clipboardBox.setText("Ativar área de transferência");
        clipboardBox.setTextColor(Color.WHITE);
        clipboardBox.setChecked(prefs.getBoolean("clipboard_enabled", true));
        panel.addView(clipboardBox);
        TextView heightLabel = new TextView(this);
        heightLabel.setText("Altura do teclado");
        heightLabel.setTextColor(Color.WHITE);
        heightLabel.setTextSize(14);
        heightLabel.setPadding(0, dp(8), 0, 0);
        panel.addView(heightLabel);
        SeekBar heightBar = new SeekBar(this);
        heightBar.setMax(8);
        heightBar.setProgress(Math.max(0, Math.min(8, prefs.getInt("keyboard_height", 3))));
        panel.addView(heightBar, new LinearLayout.LayoutParams(-1, dp(42)));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        addButton(actions, "Cancelar", 1, dp(44), () -> { settingsOpen = false; render(); });
        addButton(actions, "SALVAR", 1, dp(44), () -> {
            prefs.edit()
                .putBoolean("suggestions", suggestionsBox.isChecked())
                .putBoolean("auto_correct", correctionBox.isChecked())
                .putBoolean("auto_space", autoSpaceBox.isChecked())
                .putBoolean("clipboard_enabled", clipboardBox.isChecked())
                .putInt("keyboard_height", heightBar.getProgress())
                .apply();
            settingsOpen = false;
            render();
            android.widget.Toast.makeText(this, "Configurações salvas.", android.widget.Toast.LENGTH_SHORT).show();
        });
        root.addView(actions, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private void showEditingTools() {
        PopupMenu menu = new PopupMenu(this, ((LinearLayout)root.getChildAt(0)).getChildAt(3));
        menu.getMenu().add("Selecionar tudo").setOnMenuItemClickListener(item -> contextAction(android.R.id.selectAll));
        menu.getMenu().add("Copiar").setOnMenuItemClickListener(item -> contextAction(android.R.id.copy));
        menu.getMenu().add("Colar").setOnMenuItemClickListener(item -> contextAction(android.R.id.paste));
        menu.getMenu().add("Recortar").setOnMenuItemClickListener(item -> contextAction(android.R.id.cut));
        menu.getMenu().add("Ditado por voz").setOnMenuItemClickListener(item -> { launchVoiceInput(); return true; });
        menu.getMenu().add("Ocultar teclado").setOnMenuItemClickListener(item -> { requestHideSelf(0); return true; });
        menu.show();
    }

    private void launchVoiceInput() {
        try { Intent intent = new Intent(this, VoiceInputActivity.class); intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(intent); }
        catch (Exception e) { android.widget.Toast.makeText(this, "Ditado por voz indisponível neste aparelho.", android.widget.Toast.LENGTH_LONG).show(); }
    }

    private boolean contextAction(int action) {
        InputConnection ic=getCurrentInputConnection();
        return ic!=null && ic.performContextMenuAction(action);
    }

    private String languageBadge() {
        if (language.equals("en-US")) return "EN • US";
        if (language.equals("es-ES")) return "ES • ES";
        return "PT • BR";
    }

    private void showLanguageMenu() {
        View anchor = ((LinearLayout)root.getChildAt(0)).getChildAt(4);
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Português (Brasil)").setOnMenuItemClickListener(item -> setLanguage("pt-BR"));
        menu.getMenu().add("English (US)").setOnMenuItemClickListener(item -> setLanguage("en-US"));
        menu.getMenu().add("Español").setOnMenuItemClickListener(item -> setLanguage("es-ES"));
        menu.show();
    }

    private boolean setLanguage(String code) {
        language = code;
        getSharedPreferences("clubmoji", MODE_PRIVATE).edit().putString("keyboard_language", code).apply();
        render();
        return true;
    }

    private void applyOneHandLayout() {
        if (root == null) return;
        applyKeyboardWidth();
        boolean enabled = getSharedPreferences("clubmoji", MODE_PRIVATE).getBoolean("one_hand", false);
        if (!enabled) return;
        int width = (int)(getResources().getDisplayMetrics().widthPixels * 0.82f);
        root.setGravity(Gravity.RIGHT);
        for (int i=0;i<root.getChildCount();i++) {
            View child=root.getChildAt(i);
            if (child.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)child.getLayoutParams();
                params.width=width;
                child.setLayoutParams(params);
            }
        }
    }

    private void renderSuggestions() {
        if (isPasswordField()) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence before = ic.getTextBeforeCursor(48, 0);
        String text = before == null ? "" : before.toString();
        int end = text.length(), start = end;
        while (start > 0 && Character.isLetter(text.charAt(start - 1))) start--;
        String prefix = text.substring(start).toLowerCase(java.util.Locale.forLanguageTag(language));
        String normalizedPrefix = normalizeSuggestion(prefix);
        String[] words = {
            "ainda","agora","ajuda","amigo","amor","aplicativo","automaticamente","bola","bom","brasil","campeão","corrigido","correção","correções","sugestão","sugestões","palavras","olá","errada","errado","escrever","escrevo","escrevi","escrevendo","escrito","escrita","escreveu","pessoal","pessoas","pessoa","pessoalmente",
            "campo","casa","clube","clubes","com","como","compartilhar","copa","corinthians",
            "de","dia","digitar","do","dos","e","ela","ele","em","emoji","escudo","está","estou",
            "eu","fazer","futebol","gente","gol","hoje","isso","jogo","jogador","mais","melhor",
            "meu","minha","muito","não","no","nosso","o","obrigado","onde","ou","para","palavra",
            "palmeiras","pelo","pode","por","porque","quero","que","quem","são","se","seleção",
            "sim","sobre","sua","também","teclado","tem","time","torcida","tudo","um","uma","você",
            "vocês","vai","vamos","ver","vitória","atlético","bahia","botafogo","cruzeiro","flamengo",
            "fluminense","fortaleza","grêmio","internacional","santos","paulo","vasco","brasileirão",
            "libertadores","sul-americana","mundial","campeonato","classificação","artilheiro","goleiro",
            "zagueiro","lateral","meia","atacante","escalação","torneio","derby","clássico"
        };
        if (language.equals("en-US")) words = new String[]{"about","after","all","also","and","are","because","best","can","club","football","game","good","hello","here","how","love","match","more","my","not","now","please","team","thanks","the","this","today","what","when","where","with","you"};
        else if (language.equals("es-ES")) words = new String[]{"ahora","amigo","amor","bien","campeón","campo","club","como","con","copa","deporte","día","equipo","está","fútbol","gol","gracias","hola","juego","mejor","mucho","para","porque","puede","quiero","selección","sí","también","tiempo","todo","torcida","vamos"};
        ArrayList<String> matches = new ArrayList<>();
        // Sugestões de frases comuns: aparecem junto das sugestões de palavras.
        String[] phrases = {
            "bom dia", "boa tarde", "boa noite", "bom trabalho", "bom fim de semana",
            "olá, tudo bem?", "olá, pessoal!", "olá, como vai?",
            "pessoal, tudo bem?", "pessoal, como vocês estão?",
            "tudo bem?", "tudo certo?", "como você está?", "como vai você?",
            "muito obrigado!", "muito obrigada!", "por favor", "com licença",
            " até mais!", "tenha um ótimo dia!", "fica com Deus!", "Deus abençoe!",
            "estou bem, obrigado!", "estou bem, e você?", "pode me ajudar?",
            "já estou a caminho", "chego em breve", " bom saber", "boa sorte!"
        };
        if (language.equals("en-US")) phrases = new String[]{"good morning", "good afternoon", "good evening", "hello, how are you?", "thank you very much", "please", "see you later"};
        else if (language.equals("es-ES")) phrases = new String[]{"buenos días", "buenas tardes", "buenas noches", "hola, ¿cómo estás?", "muchas gracias", "por favor", "hasta luego"};
        for (String phrase : phrases) {
            String candidate = phrase.trim();
            String normalizedCandidate = normalizeSuggestion(candidate).toLowerCase(java.util.Locale.forLanguageTag(language));
            boolean phraseMatch = !normalizedPrefix.isEmpty() && (normalizedCandidate.startsWith(normalizedPrefix) || (normalizedPrefix.equals("bom") && (normalizedCandidate.startsWith("boa ") || normalizedCandidate.startsWith("bom "))));
            if (phraseMatch && !candidate.equalsIgnoreCase(prefix) && !matches.contains(candidate)) matches.add(candidate);
            if (matches.size() == 3) break;
        }
        for (String learnedWord : getCachedLearnedWords()) {
            if (matches.size() >= 3) break;
            String candidate = learnedWord.toLowerCase(java.util.Locale.forLanguageTag(language));
            String normalizedCandidate = normalizeSuggestion(candidate);
            if ((prefix.isEmpty() || normalizedCandidate.startsWith(normalizedPrefix))
                    && !candidate.equals(prefix) && !matches.contains(candidate)) matches.add(candidate);
        }
        for (String word : words) {
            String candidate = word.trim();
            String normalizedCandidate = normalizeSuggestion(candidate);
            boolean prefixMatch = normalizedPrefix.isEmpty() || normalizedCandidate.startsWith(normalizedPrefix);
            boolean nearMatch = normalizedPrefix.length() >= 4 && Math.abs(normalizedCandidate.length() - normalizedPrefix.length()) <= 1 && editDistance(normalizedPrefix, normalizedCandidate) <= 1;
            if ((prefixMatch || nearMatch) && !candidate.equalsIgnoreCase(prefix) && !matches.contains(candidate)) matches.add(candidate);
            if (matches.size() == 3) break;
        }
        // Fallback local quando o corretor de texto do Android não está disponível.
        // Só oferece uma correção se houver uma única palavra claramente próxima no dicionário.
        if (matches.isEmpty() && normalizedPrefix.length() >= 4) {
            String fallback;
            if (correctionCache.containsKey(normalizedPrefix)) {
                fallback = correctionCache.get(normalizedPrefix);
            } else {
                fallback = bestDictionaryCorrection(normalizedPrefix);
                if (correctionCache.size() > 256) correctionCache.clear();
                correctionCache.put(normalizedPrefix, fallback);
            }
            if (fallback != null && !fallback.equalsIgnoreCase(prefix)) matches.add(fallback);
        }
        while (matches.size() < 3) matches.add("");
        // Reutiliza a barra e os três TextViews: não recria a hierarquia a cada tecla.
        if (suggestionRow == null || suggestionRow.getParent() != root) {
            suggestionRow = new LinearLayout(this);
            suggestionRow.setGravity(Gravity.CENTER);
            suggestionRow.setPadding(dp(2), 0, dp(2), 0);
            for (int i = 0; i < 3; i++) {
                TextView choice = new TextView(this);
                choice.setTextSize(13);
                choice.setGravity(Gravity.CENTER);
                choice.setSingleLine(true);
                choice.setEllipsize(android.text.TextUtils.TruncateAt.END);
                choice.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF),
                    new GradientDrawable() {{ setColor(keyBackground); setCornerRadius(dp(8)); setStroke(dp(1), keyBorder); }}, null));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, heightPx(38), 1f);
                lp.setMargins(dp(2), dp(2), dp(2), dp(2));
                choice.setOnClickListener(v -> {
                    Object tag = v.getTag();
                    if (!(tag instanceof String[])) return;
                    String[] selection = (String[]) tag;
                    String selectedWord = selection[0];
                    String expectedPrefix = selection[1];
                    if (selectedWord == null || selectedWord.isEmpty()) return;
                    InputConnection current = getCurrentInputConnection();
                    if (current == null) return;
                    if (expectedPrefix.isEmpty()) current.commitText(selectedWord, 1);
                    else replaceCurrentWord(current, expectedPrefix, selectedWord);
                    refreshSuggestions();
                });
                suggestionRow.addView(choice, lp);
            }
            root.addView(suggestionRow, Math.min(1, root.getChildCount()), new LinearLayout.LayoutParams(-1, heightPx(42)));
        }
        for (int i = 0; i < 3; i++) {
            final String chosen = matches.get(i);
            TextView choice = (TextView) suggestionRow.getChildAt(i);
            choice.setTag(chosen.isEmpty() ? null : new String[]{chosen, prefix});
            choice.setText(chosen.isEmpty() ? " " : chosen);
            choice.setTextColor(chosen.isEmpty() ? Color.TRANSPARENT : Color.WHITE);
            choice.setClickable(!chosen.isEmpty());
            choice.setFocusable(!chosen.isEmpty());
        }
        if (!prefix.isEmpty()) requestSystemSuggestions(prefix);
    }

    private void refreshSuggestions() {
        if (root == null || isPasswordField()) return;
        if (!getSharedPreferences("clubmoji", MODE_PRIVATE).getBoolean("suggestions", true)) return;
        if (pendingSuggestionRefresh != null) suggestionHandler.removeCallbacks(pendingSuggestionRefresh);
        pendingSuggestionRefresh = () -> {
            pendingSuggestionRefresh = null;
            renderSuggestions();
        };
        suggestionHandler.postDelayed(pendingSuggestionRefresh, 55);
    }

    private void cancelAutomaticWordSeparator() { /* Espaçamento automático por tempo foi desativado permanentemente. */ }

    private void renderClipboard() {
        TextView title = new TextView(this);
        title.setText("ÁREA DE TRANSFERÊNCIA");
        title.setTextColor(Color.WHITE); title.setGravity(Gravity.CENTER);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title, new LinearLayout.LayoutParams(-1, heightPx(34)));

        LinearLayout actionsTop = new LinearLayout(this);
        addButton(actionsTop, "＋ Escrever e fixar texto", 1, heightPx(42), this::showPinTextDialog);
        root.addView(actionsTop,new LinearLayout.LayoutParams(-1,heightPx(44)));

        TextView pinnedTitle = new TextView(this);
        pinnedTitle.setText("📌 TEXTOS FIXADOS  •  TOQUE PARA COLAR / SEGURE PARA DESFIXAR");
        pinnedTitle.setTextColor(accentSecondary); pinnedTitle.setTextSize(10);
        pinnedTitle.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(pinnedTitle,new LinearLayout.LayoutParams(-1,heightPx(28)));
        ArrayList<String> pinned = readPinnedTexts();
        for (String item : pinned) {
            Button paste = new Button(this);
            paste.setText("📌 " + item);
            paste.setAllCaps(false); paste.setTextSize(12); paste.setMaxLines(2);
            paste.setGravity(Gravity.CENTER_VERTICAL);
            paste.setOnClickListener(v -> commit(item));
            paste.setOnLongClickListener(v -> { showClipboardItemMenu(paste, item, true); return true; });
            root.addView(paste,new LinearLayout.LayoutParams(-1,heightPx(48)));
        }

        TextView historyTitle = new TextView(this);
        historyTitle.setText("ITENS COPIADOS RECENTEMENTE");
        historyTitle.setTextColor(accentSecondary); historyTitle.setTextSize(10);
        historyTitle.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(historyTitle,new LinearLayout.LayoutParams(-1,heightPx(28)));

        ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                ClipData.Item item = clip.getItemAt(0);
                CharSequence value = item.coerceToText(this);
                if (value != null && value.length() > 0) saveClipboardItem(value.toString());
                else if (item.getUri() != null) {
                    getSharedPreferences("clubmoji", MODE_PRIVATE).edit()
                        .putString("clipboard_image_uri", item.getUri().toString())
                        .putString("clipboard_image_label", "Print/imagem copiado").apply();
                }
            }
        }
        String imageUri = getSharedPreferences("clubmoji", MODE_PRIVATE).getString("clipboard_image_uri", "");
        if (!imageUri.isEmpty()) {
            Button imageItem = new Button(this);
            imageItem.setText("🖼️ " + getSharedPreferences("clubmoji", MODE_PRIVATE).getString("clipboard_image_label", "Imagem/print copiado") + " • toque para inserir");
            imageItem.setAllCaps(false); imageItem.setTextSize(11);
            imageItem.setOnClickListener(v -> pasteClipboardImage(imageUri));
            root.addView(imageItem,new LinearLayout.LayoutParams(-1,heightPx(48)));
        }

        ArrayList<String> history = readClipboardHistory();
        if (history.isEmpty() && pinned.isEmpty() && imageUri.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Copie um texto ou uma imagem para vê-los aqui. Você também pode escrever e fixar seus próprios textos.");
            empty.setTextColor(Color.LTGRAY); empty.setGravity(Gravity.CENTER);
            root.addView(empty,new LinearLayout.LayoutParams(-1,heightPx(64)));
        }
        for (String item : history) {
            Button paste = new Button(this);
            paste.setText(item);
            paste.setAllCaps(false); paste.setTextSize(12); paste.setMaxLines(2);
            paste.setGravity(Gravity.CENTER_VERTICAL);
            paste.setOnClickListener(v -> commit(item));
            paste.setOnLongClickListener(v -> { showClipboardItemMenu(paste, item, false); return true; });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,heightPx(48));
            lp.bottomMargin=dp(2); root.addView(paste,lp);
        }

        LinearLayout actions = new LinearLayout(this);
        addButton(actions, "Limpar histórico", 1, heightPx(42), () -> {
            getSharedPreferences("clubmoji", MODE_PRIVATE).edit().remove("clipboard_history").remove("clipboard_image_uri").apply();
            render();
        });
        addButton(actions, "Voltar", 1, heightPx(42), () -> { clipboard = false; render(); });
        root.addView(actions);
    }

    private void showClipboardItemMenu(View anchor, String value, boolean pinned) {
        PopupMenu menu = new PopupMenu(this, anchor);
        if (pinned) menu.getMenu().add("Desafixar texto");
        else menu.getMenu().add("Fixar texto");
        menu.getMenu().add("Copiar novamente");
        menu.getMenu().add("Excluir item");
        menu.setOnMenuItemClickListener(item -> {
            String action = item.getTitle().toString();
            if (action.equals("Fixar texto")) pinText(value);
            else if (action.equals("Desafixar texto")) unpinText(value);
            else if (action.equals("Copiar novamente")) {
                ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("CLUBMOJI", value));
            } else if (action.equals("Excluir item")) {
                if (pinned) unpinText(value);
                else {
                    ArrayList<String> history = readClipboardHistory();
                    history.remove(value);
                    JSONArray json = new JSONArray();
                    for (String entry : history) json.put(entry);
                    getSharedPreferences("clubmoji", MODE_PRIVATE).edit().putString("clipboard_history", json.toString()).apply();
                }
            }
            render();
            return true;
        });
        menu.show();
    }

    private void showPinTextDialog() {
        EditText input = new EditText(this);
        input.setHint("Digite o texto que deseja deixar fixado");
        input.setMinLines(2); input.setMaxLines(5);
        new AlertDialog.Builder(this).setTitle("Escrever texto fixado").setView(input)
            .setNegativeButton("Cancelar", (d,w) -> {})
            .setPositiveButton("Fixar", (d,w) -> {
                String value=input.getText().toString().trim();
                if (!value.isEmpty()) { pinText(value); render(); }
            }).show();
    }

    private ArrayList<String> readPinnedTexts() {
        ArrayList<String> items=new ArrayList<>();
        try {
            JSONArray json=new JSONArray(getSharedPreferences("clubmoji",MODE_PRIVATE).getString("pinned_texts","[]"));
            for(int i=0;i<json.length();i++){String v=json.optString(i,"");if(!v.isEmpty())items.add(v);}
        } catch(Exception ignored) {}
        return items;
    }

    private void pinText(String value) {
        ArrayList<String> items=readPinnedTexts();
        items.remove(value); items.add(0,value);
        while(items.size()>20) items.remove(items.size()-1);
        JSONArray json=new JSONArray(); for(String v:items)json.put(v);
        getSharedPreferences("clubmoji",MODE_PRIVATE).edit().putString("pinned_texts",json.toString()).apply();
    }

    private void unpinText(String value) {
        ArrayList<String> items=readPinnedTexts(); items.remove(value);
        JSONArray json=new JSONArray(); for(String v:items)json.put(v);
        getSharedPreferences("clubmoji",MODE_PRIVATE).edit().putString("pinned_texts",json.toString()).apply();
    }

    private void pasteClipboardImage(String rawUri) {
        try {
            Uri uri=Uri.parse(rawUri);
            InputConnection ic=getCurrentInputConnection();
            if(ic==null) return;
            ClipDescription description=new ClipDescription("Imagem copiada",new String[]{"image/*"});
            InputContentInfo content=new InputContentInfo(uri,description,null);
            boolean accepted=android.os.Build.VERSION.SDK_INT>=25 && ic.commitContent(content,InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,null);
            if(!accepted) android.widget.Toast.makeText(this,"Este aplicativo não aceita imagens coladas pelo teclado. Use Compartilhar no print.",android.widget.Toast.LENGTH_LONG).show();
        } catch(Exception e) {
            android.widget.Toast.makeText(this,"Não foi possível inserir esta imagem neste aplicativo.",android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private ArrayList<String> readClipboardHistory() {
        ArrayList<String> items = new ArrayList<>();
        String raw = getSharedPreferences("clubmoji", MODE_PRIVATE).getString("clipboard_history", "[]");
        try {
            JSONArray json = new JSONArray(raw);
            for (int i = 0; i < json.length(); i++) {
                String value = json.optString(i, "");
                if (!value.isEmpty()) items.add(value);
            }
        } catch (Exception ignored) { }
        return items;
    }

    private void saveClipboardItem(String value) {
        if (isPasswordField() || !getSharedPreferences("clubmoji", MODE_PRIVATE).getBoolean("clipboard_enabled", true)) return;
        if (value == null || value.trim().isEmpty()) return;
        ArrayList<String> items = readClipboardHistory();
        items.remove(value);
        items.add(0, value);
        while (items.size() > 50) items.remove(items.size() - 1);
        JSONArray json = new JSONArray();
        for (String item : items) json.put(item);
        getSharedPreferences("clubmoji", MODE_PRIVATE).edit().putString("clipboard_history", json.toString()).apply();
    }

    private String currentThemeMark() { int i=getSharedPreferences("clubmoji",MODE_PRIVATE).getInt("theme_index",0); String[] marks={"⚽","SPFC","CRF","SEP","🇧🇷","🇦🇷","RM","FCB","MC","◈","IM","J"}; return marks[Math.max(0,Math.min(marks.length-1,i))]; }

    private float keyboardHeightScale() {
        int level=Math.max(0,Math.min(8,getSharedPreferences("clubmoji",MODE_PRIVATE).getInt("keyboard_height",3)));
        return 0.78f + level*0.045f;
    }
    private int heightPx(int base) { return Math.max(dp(24),Math.round(dp(base)*keyboardHeightScale())); }

    private void renderFootball() {
        TextView heading = new TextView(this);
        heading.setText("CLUBMOJI  •  SÍMBOLOS DE FUTEBOL");
        heading.setTextColor(Color.WHITE);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        root.addView(heading, new LinearLayout.LayoutParams(-1, heightPx(38)));
        LinearLayout tabs = new LinearLayout(this);
        addButton(tabs, "CLUBES", 1, heightPx(38), () -> { category = "Brasil"; render(); });
        addButton(tabs, "SELEÇÕES", 1, heightPx(38), () -> { category = "Seleções"; render(); });
        addButton(tabs, "MASCOTES", 1, heightPx(38), () -> { category = "Mascotes"; render(); });
        root.addView(tabs, new LinearLayout.LayoutParams(-1, heightPx(42)));
        TextView sub = new TextView(this);
        sub.setText(category.equals("Brasil") ? "SÍMBOLOS CLUBMOJI • SOMENTE APPS COMPATÍVEIS NO TEXTO"
            : category.equals("Seleções") ? "ESCUDO DA SELEÇÃO • TENTAR INSERÇÃO INLINE" : "MASCOTES CLUBMOJI");
        sub.setTextColor(accent);
        sub.setTextSize(10);
        sub.setTypeface(null, Typeface.BOLD);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub, new LinearLayout.LayoutParams(-1, heightPx(30)));
        if (category.equals("Brasil")) {
            LinearLayout clubs = new LinearLayout(this);
            clubs.setGravity(Gravity.CENTER);
            clubs.setPadding(dp(6), dp(4), dp(6), dp(4));
            addClubCard(clubs, "spfc", "SÃO PAULO FC", "SPFC");
            addClubCard(clubs, "flamengo", "FLAMENGO", "CRF");
            addClubCard(clubs, "palmeiras", "PALMEIRAS", "SEP");
            root.addView(clubs, new LinearLayout.LayoutParams(-1, heightPx(104)));
            TextView hint = new TextView(this);
            hint.setText("ESCUDOS EM PRÉVIA • toque para tentar inserir no texto");
            hint.setTextColor(Color.LTGRAY);
            hint.setTextSize(10);
            hint.setGravity(Gravity.CENTER);
            root.addView(hint, new LinearLayout.LayoutParams(-1, heightPx(32)));
        } else if (category.equals("Seleções")) {
            LinearLayout teams = new LinearLayout(this);
            teams.setGravity(Gravity.CENTER);
            teams.setPadding(dp(18), dp(4), dp(18), dp(4));
            addClubCard(teams, "brasil", "SELEÇÃO BRASILEIRA", "BRASIL");
            root.addView(teams, new LinearLayout.LayoutParams(-1, heightPx(112)));
            TextView hint = new TextView(this);
            hint.setText("ESCUDO EM PRÉVIA • toque para tentar inserir no texto");
            hint.setTextColor(Color.LTGRAY);
            hint.setTextSize(10);
            hint.setGravity(Gravity.CENTER);
            root.addView(hint, new LinearLayout.LayoutParams(-1, heightPx(28)));
        } else {
            TextView info = new TextView(this);
            info.setText("Área reservada aos mascotes originais CLUBMOJI. As artes próprias estão em produção; não vamos apresentar desenhos genéricos como mascotes oficiais.");
            info.setTextColor(Color.LTGRAY);
            info.setTextSize(11);
            info.setGravity(Gravity.CENTER);
            info.setPadding(dp(18), dp(12), dp(18), dp(12));
            root.addView(info, new LinearLayout.LayoutParams(-1, heightPx(100)));
        }
        TextView status = new TextView(this);
        status.setText("CONTEÚDO INLINE • o app de destino precisa aceitar imagens pelo teclado; não é emoji universal");
        status.setTextColor(accentSecondary);
        status.setTextSize(8);
        status.setGravity(Gravity.CENTER);
        root.addView(status, new LinearLayout.LayoutParams(-1, heightPx(24)));
        LinearLayout back = new LinearLayout(this);
        addButton(back, "ABC  Voltar ao teclado", 1, heightPx(42), () -> { football = false; render(); });
        root.addView(back);
        applyKeyboardWidth();
    }

    private String clubmojiText(String id) {
        // Símbolos Unicode de texto: entram na mesma linha da mensagem, sem anexar imagem.
        switch (id) {
            // Private Use Area: um único caractere por clube. A renderização fora do CLUBMOJI
            // depende de o aplicativo receptor possuir uma fonte com estes glifos.
            case "spfc": return "\uE000";
            case "flamengo": return "\uE001";
            case "palmeiras": return "\uE002";
            case "brasil": return "\uE003";
            default: return "⚽";
        }
    }

    private void addClubCard(LinearLayout parent, String id, String name, String shortName) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),
            new GradientDrawable() {{ setColor(keyBackground); setCornerRadius(dp(12)); setStroke(dp(1), keyBorder); }}, null));
        LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(0, -1, 1f);
        itemParams.setMargins(dp(5), dp(2), dp(5), dp(2));
        parent.addView(item, itemParams);

        ImageView symbol = new ImageView(this);
        symbol.setScaleType(ImageView.ScaleType.FIT_CENTER);
        symbol.setContentDescription("Escudo de " + name);
        item.addView(symbol, new LinearLayout.LayoutParams(dp(48), heightPx(52)));
        Uri crestUri = Uri.parse("content://br.com.clubmoji.crestprovider/" + id + ".png");
        new Thread(() -> {
            android.graphics.Bitmap bitmap = null;
            try (InputStream stream = getContentResolver().openInputStream(crestUri)) {
                if (stream != null) bitmap = BitmapFactory.decodeStream(stream);
            } catch (Exception ignored) { }
            final android.graphics.Bitmap crest = bitmap;
            symbol.post(() -> {
                if (crest != null) symbol.setImageBitmap(crest);
                else symbol.setImageResource(android.R.drawable.ic_menu_gallery);
            });
        }, "clubmoji-card-" + id).start();

        TextView title = new TextView(this);
        title.setText(shortName);
        title.setTextColor(Color.WHITE);
        title.setTextSize(9);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        item.addView(title, new LinearLayout.LayoutParams(-1, heightPx(18)));

        TextView state = new TextView(this);
        state.setText("TOQUE PARA INSERIR");
        state.setTextColor(accentSecondary);
        state.setTextSize(7);
        state.setGravity(Gravity.CENTER);
        item.addView(state, new LinearLayout.LayoutParams(-1, heightPx(14)));
        item.setOnClickListener(v -> insertClubCrest(id, name));
        item.setContentDescription("Tentar inserir escudo inline em app compatível: " + name);
    }

    private void insertClubCrest(String id, String name) {
        final InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            android.widget.Toast.makeText(this, "Abra uma conversa para inserir o escudo.", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        // O app de destino precisa declarar suporte a image/png no protocolo oficial de conteúdo inline.
        final String safeId = id == null ? "" : id.toLowerCase(java.util.Locale.ROOT);
        if (!("spfc".equals(safeId) || "flamengo".equals(safeId)
                || "palmeiras".equals(safeId) || "brasil".equals(safeId))) {
            android.widget.Toast.makeText(this, "Escudo ainda não cadastrado.", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        final EditorInfo editor = getCurrentInputEditorInfo();
        boolean acceptsPng = false;
        if (android.os.Build.VERSION.SDK_INT >= 25 && editor != null
                && editor.contentMimeTypes != null) {
            for (String mimeType : editor.contentMimeTypes) {
                if (ClipDescription.compareMimeTypes(mimeType, "image/png")) {
                    acceptsPng = true;
                    break;
                }
            }
        }
        if (!acceptsPng) {
            android.widget.Toast.makeText(this,
                    "Este aplicativo não declarou suporte a escudos inline. Nenhum anexo ou código foi inserido.",
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }

        final Uri uri = Uri.parse("content://br.com.clubmoji.crestprovider/" + safeId + ".png");
        // A primeira conversão SVG->PNG pode exigir rede. Faça o aquecimento fora da
        // thread do teclado para não congelar a digitação; só envie após o cache estar pronto.
        android.widget.Toast.makeText(this, "Preparando escudo…", android.widget.Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try (android.os.ParcelFileDescriptor ignored =
                         getContentResolver().openFileDescriptor(uri, "r")) {
                if (ignored == null) throw new java.io.IOException("Escudo indisponível");
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (getCurrentInputConnection() != ic) {
                        android.widget.Toast.makeText(this, "Inserção cancelada porque o campo de texto mudou.", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        EditorInfo currentEditor = getCurrentInputEditorInfo();
                        if (currentEditor == null || currentEditor.packageName == null) {
                            android.widget.Toast.makeText(this, "Campo de texto indisponível.", android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        grantUriPermission(currentEditor.packageName, uri,
                                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        ClipDescription description = new ClipDescription(name, new String[]{"image/png"});
                        InputContentInfo content = new InputContentInfo(uri, description, null);
                        boolean accepted = ic.commitContent(content,
                                InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null);
                        if (accepted) {
                            android.widget.Toast.makeText(this, name + " enviado ao aplicativo.", android.widget.Toast.LENGTH_SHORT).show();
                        } else {
                            android.widget.Toast.makeText(this,
                                    "Este aplicativo não aceitou o conteúdo inline. Nenhum código foi inserido.",
                                    android.widget.Toast.LENGTH_LONG).show();
                        }
                    } catch (Exception e) {
                        android.widget.Toast.makeText(this, "Não foi possível inserir o escudo nesta conversa.", android.widget.Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() ->
                        android.widget.Toast.makeText(this,
                                "Não foi possível preparar o escudo. Verifique a conexão e tente novamente.",
                                android.widget.Toast.LENGTH_LONG).show());
            }
        }, "clubmoji-crest-loader").start();
        render();
    }

    private class SpfcCrestView extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        SpfcCrestView(Context context) { super(context); setLayerType(View.LAYER_TYPE_SOFTWARE,null); }
        @Override protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            SpfcCrestArt.draw(canvas,getWidth(),getHeight());
        }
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
        TextView b = new TextView(this);
        b.setText(label);
        b.setContentDescription(label);
        b.setTextSize(label.equals("⌫") || label.equals("⇧") ? 23 : (label.length()>5 ? 11 : (label.length()>2 ? 14 : (label.length()==1 && Character.isLetter(label.charAt(0)) ? 23 : 20))));
        b.setTextColor(Color.WHITE);
        b.setGravity(Gravity.CENTER);
        int fontIndex = Math.max(0, Math.min(5, getSharedPreferences("clubmoji", MODE_PRIVATE).getInt("keyboard_font", 0)));
         String[] fontFamilies = {"sans-serif-medium", "sans-serif", "sans-serif-condensed", "sans-serif-light", "serif", "monospace"};
         b.setTypeface(Typeface.create(fontFamilies[fontIndex], Typeface.NORMAL));
        b.setIncludeFontPadding(false);
        b.setSingleLine(true);
        b.setFocusable(true);
        b.setClickable(true);
        b.setSoundEffectsEnabled(false);
        b.setMinimumHeight(dp(42));
        int bg = (label.equals("⚽") || label.equals("☺") || label.equals("▤") || label.equals("✦") || label.equals("🌐") || label.equals(languageBadge()) || label.equals("↵")) ? accent : keyBackground;
        GradientDrawable keyShape = new GradientDrawable();
        keyShape.setColor(bg); keyShape.setCornerRadius(label.equals(languageBadge()) ? 20 : 12);
        keyShape.setStroke(1, label.equals("⚽") || label.equals("☺") || label.equals("▤") || label.equals("✦") || label.equals("🌐") || label.equals(languageBadge()) || label.equals("↵") || label.equals("Ir") || label.equals("⌕") || label.equals("Enviar") || label.equals("OK") || label.equals("Próximo") ? accent : keyBorder);
        if (label.equals("⚽") || label.equals("☺") || label.equals("▤") || label.equals("✦") || label.equals("🌐") || label.equals(languageBadge()) || label.equals("↵") || label.equals("Ir") || label.equals("⌕") || label.equals("Enviar") || label.equals("OK") || label.equals("Próximo")) {
            GradientDrawable premiumKey = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{accent, accentSecondary});
            premiumKey.setCornerRadius(label.equals(languageBadge()) ? 20 : 12);
            premiumKey.setStroke(1, accentSecondary);
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), premiumKey, premiumKey));
        } else {
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), keyShape, keyShape));
        }
        b.setElevation(1.5f);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(1,0,1,0);
        b.setIncludeFontPadding(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,height,weight);
        // Mais espaço horizontal entre as letras para reduzir toques acidentais em duas teclas.
        boolean letterKey = label.length() == 1 && Character.isLetter(label.charAt(0));
        int horizontalGap = letterKey ? dp(4) : dp(1);
        lp.setMargins(horizontalGap, dp(2), horizontalGap, dp(2));
        row.addView(b,lp);
        b.setOnClickListener(v -> {
            SharedPreferences prefs = getSharedPreferences("clubmoji", MODE_PRIVATE);
            if (prefs.getBoolean("haptic", true)) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (prefs.getBoolean("key_sound", false)) v.playSoundEffect(SoundEffectConstants.CLICK);
            action.run();
        });
        if (label.length() == 1 && Character.isLetter(label.charAt(0))) {
            // Use o ciclo de toque padrão do Android: inserir somente no ACTION_UP.
            // Inserir no ACTION_DOWN fazia a letra entrar mesmo quando o dedo deslizava
            // para outra tecla ou iniciava um toque longo para escolher acentos.
            b.setOnLongClickListener(v -> {
                showAccentOptions(b, label);
                return true;
            });
        } else if (label.equals(languageBadge())) {
            b.setOnLongClickListener(v -> { showLanguageMenu(); return true; });
        } else if (label.equals("⌫")) {
            // Um toque apaga um caractere; manter pressionado inicia repetição contínua.
            b.setOnTouchListener((v, event) -> {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        backspaceHeld = true;
                        backspaceRepeated = false;
                        suggestionHandler.removeCallbacks(backspaceRepeat);
                        suggestionHandler.postDelayed(backspaceRepeat, 380);
                        return true;
                    case MotionEvent.ACTION_UP:
                        backspaceHeld = false;
                        suggestionHandler.removeCallbacks(backspaceRepeat);
                        if (!backspaceRepeated) v.performClick();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        backspaceHeld = false;
                        suggestionHandler.removeCallbacks(backspaceRepeat);
                        return true;
                    default:
                        return true;
                }
            });
        } else if (label.length() == 1 && Character.isLetter(label.charAt(0))) {
            b.setOnLongClickListener(v -> {
                showAccentOptions(b, label);
                return true;
            });
        }
    }

    private void showAccentOptions(View anchor, String key) {
        char base = Character.toLowerCase(key.charAt(0));
        String variants;
        switch (base) {
            case 'a': variants = upper ? "Á À Â Ã Ä" : "á à â ã ä"; break;
            case 'e': variants = upper ? "É È Ê Ë" : "é è ê ë"; break;
            case 'i': variants = upper ? "Í Ì Î Ï" : "í ì î ï"; break;
            case 'o': variants = upper ? "Ó Ò Ô Õ Ö" : "ó ò ô õ ö"; break;
            case 'u': variants = upper ? "Ú Ù Ü" : "ú ù ü"; break;
            case 'c': variants = upper ? "Ç" : "ç"; break;
            case 'n': variants = upper ? "Ñ" : "ñ"; break;
            default: return;
        }
        PopupMenu popup = new PopupMenu(this, anchor);
        for (String variant : variants.split(" ")) popup.getMenu().add(variant);
        popup.setOnMenuItemClickListener(item -> {
            commit(item.getTitle().toString());
            return true;
        });
        popup.show();
    }

    private void commit(String s) {
        cancelAutomaticWordSeparator();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        boolean previousUpper = upper;

        // Capitalização contextual: início do campo ou primeira letra após . ! ? (inclusive com espaços/quebras).
        // A regra é aplicada ao caractere que será inserido, mesmo se a tecla exibida estiver minúscula.
        if (s != null && s.length() == 1 && Character.isLetter(s.charAt(0))
                && shouldCapitalizeAtCursor(ic)) {
            s = s.substring(0, 1).toUpperCase(java.util.Locale.forLanguageTag(language));
            upper = false;
        }

        boolean wordBoundary = " ".equals(s) || (s.length() == 1 && ",.;:!?".contains(s));
        if (wordBoundary) correctCurrentWord(ic);
        String completedWord = null;
        if (wordBoundary) {
            CharSequence beforeWord = ic.getTextBeforeCursor(48, 0);
            String current = beforeWord == null ? "" : beforeWord.toString();
            int endWord = current.length();
            while (endWord > 0 && Character.isWhitespace(current.charAt(endWord - 1))) endWord--;
            int startWord = endWord;
            while (startWord > 0 && Character.isLetter(current.charAt(startWord - 1))) startWord--;
            if (startWord < endWord) completedWord = current.substring(startWord, endWord);
        }
        // "Tudo bem?" após uma saudação é uma pergunta mesmo sem o usuário digitar o sinal.
        if (" ".equals(s) && shouldAutoQuestion(ic)) {
            ic.commitText("? ", 1);
            upper = true;
            render();
            return;
        }
        boolean sentenceEnd = ".".equals(s) || "!".equals(s) || "?".equals(s);
        boolean autoSpace = getSharedPreferences("clubmoji", MODE_PRIVATE).getBoolean("auto_space", true);
        if (sentenceEnd || (s.length() == 1 && ",;:".contains(s) && autoSpace)) {
            CharSequence after = ic.getTextAfterCursor(1, 0);
            if (after == null || after.length() == 0 || !Character.isWhitespace(after.charAt(0))) ic.commitText(s + " ", 1);
            else ic.commitText(s, 1);
        } else { ic.commitText(s, 1); }
        if (wordBoundary && completedWord != null) requestBoundarySpellCheck(completedWord);
        if (s.length() == 1 && Character.isLetter(s.charAt(0)) && shouldAutoQuestionNow(ic)) {
            ic.commitText("?", 1);
            upper = true;
            render();
            return;
        }
        if (s.length() == 1 && Character.isLetter(s.charAt(0))) upper = false;
        if (sentenceEnd) upper = true;
        // Recriar o teclado inteiro a cada letra deixa a digitação lenta.
        // Só redesenha quando o estado visual do Shift realmente muda.
        if (previousUpper != upper) render(); else refreshSuggestions();
    }

    private boolean shouldCapitalizeAtCursor(InputConnection ic) {
        if (ic == null || isPasswordField()) return false;
        CharSequence before = ic.getTextBeforeCursor(256, 0);
        if (before == null || before.length() == 0) return true;
        String text = before.toString();
        int i = text.length() - 1;
        // Quebra de linha inicia uma nova frase; espaços comuns são ignorados.
        while (i >= 0 && Character.isWhitespace(text.charAt(i))) {
            if (text.charAt(i) == '\n' || text.charAt(i) == '\r') return true;
            i--;
        }
        if (i < 0) return true;
        char previous = text.charAt(i);
        return previous == '.' || previous == '!' || previous == '?';
    }

    private boolean shouldAutoQuestionNow(InputConnection ic) {
        if (ic == null || !"pt-BR".equals(language)) return false;
        CharSequence before = ic.getTextBeforeCursor(100, 0);
        if (before == null) return false;
        String text = before.toString().trim().toLowerCase(java.util.Locale.forLanguageTag(language));
        return text.matches("(?s).*(?:^|[.!?]\\s*)(?:olá[, ]*)?(?:pessoal[, ]*)?tudo bem$");
    }

    private boolean shouldAutoQuestion(InputConnection ic) {
        if (ic == null || !"pt-BR".equals(language)) return false;
        CharSequence before = ic.getTextBeforeCursor(100, 0);
        if (before == null) return false;
        String text = before.toString().trim().toLowerCase(java.util.Locale.forLanguageTag(language));
        // Só aplica ao padrão de saudação/pergunta reconhecido; não transforma qualquer "tudo bem" em pergunta.
        return text.matches("(?s).*(?:^|[.!?]\\s*)(?:olá[, ]*)?(?:pessoal[, ]*)?tudo bem$");
    }

    private void correctCurrentWord(InputConnection ic) {
        if (ic == null || isPasswordField()) return;
        SharedPreferences prefs = getSharedPreferences("clubmoji", MODE_PRIVATE);
        CharSequence before = ic.getTextBeforeCursor(96, 0);
        CharSequence after = ic.getTextAfterCursor(1, 0);
        if (before == null || before.length() == 0) return;
        // Se há uma letra imediatamente depois do cursor, ele está no meio da palavra.
        // Nunca corrigir nem separar um fragmento nessa posição.
        if (after != null && after.length() > 0 && Character.isLetter(after.charAt(0))) return;
        String typed = before.toString();
        int end = typed.length();
        // Ignore spaces inserted by the optional automatic separator and correct the last complete word.
        while (end > 0 && Character.isWhitespace(typed.charAt(end - 1))) end--;
        int start = end;
        while (start > 0 && Character.isLetter(typed.charAt(start - 1))) start--;
        if (start == end) return;
        String word = typed.substring(start, end).toLowerCase(java.util.Locale.ROOT);
        String contextual = contextualCorrection(typed, start, word);
        if (contextual != null) {
            String replacement = contextual;
            if (Character.isUpperCase(typed.charAt(start))) replacement = replacement.substring(0, 1).toUpperCase(java.util.Locale.forLanguageTag(language)) + replacement.substring(1);
            String trailing = typed.substring(end);
            ic.deleteSurroundingText(typed.length() - start, 0);
            ic.commitText(replacement + trailing, 1);
            rememberWord(replacement);
            return;
        }
        // "ola" is an unambiguous missing-accent form in Brazilian Portuguese:
        // always restore the accent, even if general autocorrection is disabled.
        boolean portuguese = language != null && language.toLowerCase(java.util.Locale.ROOT).startsWith("pt");
        String correction = portuguese && "ola".equals(word) ? "olá" : null;
        if (correction == null) {
            if (!prefs.getBoolean("auto_correct", true)) return;
            // Preserve valid inflections; only exact, reviewed typo mappings may autocorrect.
            if (isProtectedPortugueseForm(word)) { rememberWord(word); return; }
            correction = commonCorrection(word);
        }
        if (correction == null || correction.equalsIgnoreCase(word)) {
            rememberWord(word);
            return;
        }
        if (Character.isUpperCase(typed.charAt(start))) {
            correction = correction.substring(0, 1).toUpperCase(java.util.Locale.forLanguageTag(language)) + correction.substring(1);
        }
        String trailing = typed.substring(end);
        ic.deleteSurroundingText(typed.length() - start, 0);
        ic.commitText(correction + trailing, 1);
        rememberWord(correction);
    }

    private String contextualCorrection(String typed, int wordStart, String word) {
        if (language == null || !language.toLowerCase(java.util.Locale.ROOT).startsWith("pt") || word == null) return null;
        int p = wordStart;
        while (p > 0 && Character.isWhitespace(typed.charAt(p - 1))) p--;
        int previousEnd = p, previousStart = p;
        while (previousStart > 0 && Character.isLetter(typed.charAt(previousStart - 1))) previousStart--;
        if (previousStart == previousEnd) return null;
        String previous = typed.substring(previousStart, previousEnd).toLowerCase(java.util.Locale.ROOT);
        if ("boa".equals(previous) && editDistanceAtMostOne(word, "noite")) return "noite";
        if ("bom".equals(previous) && editDistanceAtMostOne(word, "dia")) return "dia";
        if ("boa".equals(previous) && editDistanceAtMostOne(word, "tarde")) return "tarde";
        return null;
    }

    private boolean editDistanceAtMostOne(String a, String b) {
        if (a.equals(b)) return true;
        if (Math.abs(a.length() - b.length()) > 1) return false;
        int i = 0, j = 0, edits = 0;
        while (i < a.length() && j < b.length()) {
            if (a.charAt(i) == b.charAt(j)) { i++; j++; continue; }
            if (++edits > 1) return false;
            if (a.length() > b.length()) i++;
            else if (b.length() > a.length()) j++;
            else { i++; j++; }
        }
        if (i < a.length() || j < b.length()) edits++;
        return edits <= 1;
    }
    private boolean isPasswordField() {
        EditorInfo info=getCurrentInputEditorInfo();
        if(info==null) return false;
        int variation=info.inputType & InputType.TYPE_MASK_VARIATION;
        return variation==InputType.TYPE_TEXT_VARIATION_PASSWORD
            || variation==InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            || variation==InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            || variation==InputType.TYPE_NUMBER_VARIATION_PASSWORD;
    }

    // Lê e interpreta o vocabulário aprendido apenas quando ele realmente muda.
    private String normalizeSuggestion(String value) {
        String cached = normalizedSuggestionCache.get(value);
        if (cached != null) return cached;
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        if (normalizedSuggestionCache.size() > 256) normalizedSuggestionCache.clear();
        normalizedSuggestionCache.put(value, normalized);
        return normalized;
    }

    private ArrayList<String> getCachedLearnedWords() {
        String raw = getSharedPreferences("clubmoji", MODE_PRIVATE).getString("learned_words", "[]");
        if (!raw.equals(cachedLearnedRaw)) {
            cachedLearnedRaw = raw;
            cachedLearnedWords.clear();
            try {
                JSONArray array = new JSONArray(raw);
                for (int i = 0; i < array.length() && i < 100; i++) {
                    String value = array.optString(i, "");
                    if (!value.isEmpty()) cachedLearnedWords.add(value);
                }
            } catch (Exception ignored) { cachedLearnedWords.clear(); }
        }
        return cachedLearnedWords;
    }

    private void rememberWord(String word) {
        if (isPasswordField() || word == null || word.length() < 3 || word.length() > 24) return;
        for (int i=0;i<word.length();i++) if (!Character.isLetter(word.charAt(i))) return;
        SharedPreferences p = getSharedPreferences("clubmoji", MODE_PRIVATE);
        JSONArray current;
        try { current = new JSONArray(p.getString("learned_words", "[]")); } catch (Exception e) { current = new JSONArray(); }
        JSONArray next = new JSONArray(); next.put(word);
        for (int i=0;i<current.length() && next.length()<100;i++) { String old=current.optString(i, ""); if (!old.equalsIgnoreCase(word)) next.put(old); }
        String updated = next.toString();
        cachedLearnedRaw = updated;
        cachedLearnedWords.clear();
        for (int i = 0; i < next.length(); i++) {
            String value = next.optString(i, "");
            if (!value.isEmpty()) cachedLearnedWords.add(value);
        }
        p.edit().putString("learned_words", updated).apply();
    }

    private boolean isProtectedPortugueseForm(String word) {
        if (!"pt-BR".equals(language) || word == null) return false;
        switch (word) {
            case "teclado": case "teclados": case "palavra": case "palavras": case "melhorar":
            case "escrevo": case "escrevi": case "escrever": case "escrevendo":
            case "escrito": case "escrita": case "escreveu": case "escreveram":
            case "corrijo": case "corrige": case "corrigi": case "corrigir":
            case "saiu": case "saio": case "saia": case "saíram": case "saindo":
            case "corrigiu": case "corrigiram": case "corrigiremos": case "corrigirão":
            case "corrigindo": case "corrigido": case "corrigida": case "corrigidos":
            case "corrigidas": case "jogador": case "jogadores": case "clubes":
            case "times": case "emojis": case "escudos": case "sugestões":
                return true;
            default: return false;
        }
    }

    private String commonCorrection(String word) {
        if (word == null) return null;
        switch (language) {
            case "en-US":
                switch (word) {
                    case "teh": return "the";
                    case "adn": return "and";
                    case "thier": return "their";
                    case "becuase": return "because";
                    case "recieve": return "receive";
                    case "definately": return "definitely";
                    case "adress": return "address";
                    case "seperate": return "separate";
                    case "dont": return "don't";
                    case "doesnt": return "doesn't";
                    case "cant": return "can't";
                    case "wont": return "won't";
                    default: return null;
                }
            case "es-ES":
                switch (word) {
                    case "q": return "que";
                    case "xq": return "porque";
                    case "dnd": return "donde";
                    case "tambn": return "también";
                    case "holaa": return "hola";
                    case "graciass": return "gracias";
                    default: return null;
                }
            default:
                switch (word) {
                    case "ola": return "olá";
                    case "correcoes": return "correções";
                    case "correçoes": return "correções";
                    case "correçao": return "correção";
                    case "elada": return "errada";
                    case "erada": return "errada";
                    case "nao": return "não";
                    case "horrivel": return "horrível";
                    case "util": return "útil";
                    case "inutil": return "inútil";
                    case "rapido": return "rápido";
                    case "rapida": return "rápida";
                    case "ultimo": return "último";
                    case "ultima": return "última";
                    case "numero": return "número";
                    case "publico": return "público";
                    case "tecnica": return "técnica";
                    case "tecnico": return "técnico";
                    case "musica": return "música";
                    case "historia": return "história";
                    case "familia": return "família";
                    case "necessario": return "necessário";
                    case "necessaria": return "necessária";
                    case "basico": return "básico";
                    case "basica": return "básica";
                    case "impossivel": return "impossível";
                    case "memoria": return "memória";
                    case "propria": return "própria";
                    case "proprio": return "próprio";
                    case "maquina": return "máquina";
                    case "pagina": return "página";
                    case "ja": return "já";
                    case "ate": return "até";
                    case "so": return "só";
                    case "configuracao": return "configuração";
                    case "configuracoes": return "configurações";
                    case "automaticamente": return "automaticamente";
                    case "voce": return "você";
                    case "voces": return "vocês";
                    case "tambem": return "também";
                    case "ninguem": return "ninguém";
                    case "alguem": return "alguém";
                    case "facil": return "fácil";
                    case "possivel": return "possível";
                    case "dificil": return "difícil";
                    case "proximo": return "próximo";
                    case "proxima": return "próxima";
                    case "coracao": return "coração";
                    case "informacao": return "informação";
                    case "aplicacao": return "aplicação";
                    case "acao": return "ação";
                    case "situacao": return "situação";
                    case "versao": return "versão";
                    case "sugstao": return "sugestão";
                    case "funvionar": return "funcionar";
                    case "quanndo": return "quando";
                    case "sugestao": return "sugestão";
                    case "virgula": return "vírgula";
                    case "nqo": return "não";
                    case "volocou": return "colocou";
                    case "coloqou": return "colocou";
                    case "acentuacao": return "acentuação";
                    case "automatico": return "automático";
                    case "automatica": return "automática";
                    case "paavra": return "palavra";
                    case "paavras": return "palavras";
                    case "corrififo": return "corrigido";
                    case "corrifido": return "corrigido";
                    case "automaticamte": return "automaticamente";
                    case "automaticamnete": return "automaticamente";
                    case "escrevr": return "escrever";
                    case "escreveerr": return "escrever";
                    case "erradoo": return "errado";
                    case "palvra": return "palavra";
                    case "palvras": return "palavras";
                    case "tecldo": return "teclado";
                    case "tecldao": return "teclado";
                    case "sugestoes": return "sugestões";
                    case "correcao": return "correção";
                    case "corrrecao": return "correção";
                    case "funcionamneto": return "funcionamento";
                    case "palavrad": return "palavras";
                    case "palvars": return "palavras";
                    case "trocadae": return "trocadas";
                    case "faltamfo": return "faltando";
                    case "letrad": return "letras";
                    case "corrigindo": return "corrigindo";
                    case "sugstoes": return "sugestões";
                    case "escrevo": return null;
                    case "escrevi": return null;
                    case "escrever": return null;
                    default: return null;
                }
        }
    }

    private int editDistance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        for (int j=0;j<=b.length();j++) previous[j]=j;
        for (int i=1;i<=a.length();i++) {
            int[] current = new int[b.length()+1];
            current[0]=i;
            for (int j=1;j<=b.length();j++) {
                int cost = Character.toLowerCase(a.charAt(i-1)) == Character.toLowerCase(b.charAt(j-1)) ? 0 : 1;
                current[j]=Math.min(Math.min(current[j-1]+1, previous[j]+1), previous[j-1]+cost);
            }
            previous=current;
        }
        return previous[b.length()];
    }

    private String bestDictionaryCorrection(String word) {
        if (word == null || word.length() < 4) return null;
        String bank = "a aonde agora ainda ajuda alguém alguma algumas amigo amigos amor ano anos antes aplicativo aprender aqui assim atenção automático automaticamente baixo bastante bem bom Brasil brasileiro buscar cada caminho casa caso certo certeza cidade claro clube clubes como começar computador condição confiança conseguir conversa coração corrigido corrigir correto corrigir criança dado depois desde desse dessa dia difícil digitar dinheiro direito dizer dúvida ela ele então enquanto entender escrever errado escola escolher estar está estou exemplo fazer família favor futebol ganhar gente grande hoje importante informação internet jogo jogador jogar juntos linguagem leitura lugar mais maior melhor mensagem meu minha muito mundo nada não ninguém nosso nova novo número obrigado onde palavra palavras para parece pessoa pequeno porque por quanto quero rápido receber resposta resultado saber sair saúde sempre senha ser sobre solução sua sugestão sugestões também teclado tempo ter texto tipo tocar trabalho tudo último usar usuário você vocês vitória campeonato campeão escudo emoji figurinha imagem símbolo teclado correção corrigir corrigido automática automático funcionamento funcionando palavra palavras escrita escrever digitação digitar sugestão correta errado errado errado errada corrigir automaticamente";
        String best = null;
        int bestDistance = 3;
        int secondDistance = 3;
        for (String candidate : bank.split(" ")) {
            int d = editDistance(word.toLowerCase(java.util.Locale.forLanguageTag(language)), candidate);
            if (d < bestDistance) { secondDistance=bestDistance; bestDistance=d; best=candidate; }
            else if (d < secondDistance) secondDistance=d;
        }
        if (bestDistance == 1 && secondDistance > 1) return best;
        if (bestDistance == 2 && word.length() >= 7 && secondDistance > 2) return best;
        return null;
    }

    private void deleteAllBeforeCursor() {
        cancelAutomaticWordSeparator();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || isPasswordField()) return;
        for (int i = 0; i < 20; i++) {
            CharSequence before = ic.getTextBeforeCursor(2048, 0);
            if (before == null || before.length() == 0) break;
            ic.deleteSurroundingText(before.length(), 0);
            if (before.length() < 2048) break;
        }
        refreshSuggestions();
    }

    private void deletePreviousWord() {
        InputConnection ic=getCurrentInputConnection();
        if(ic==null) return;
        CharSequence before=ic.getTextBeforeCursor(64,0);
        if(before==null || before.length()==0) return;
        String value=before.toString();
        int end=value.length();
        while(end>0 && Character.isWhitespace(value.charAt(end-1))) end--;
        int start=end;
        while(start>0 && (Character.isLetterOrDigit(value.charAt(start-1)) || value.charAt(start-1)=='_')) start--;
        if(start==end && start>0) start--;
        ic.deleteSurroundingText(value.length()-start,0);
    }

    private void deleteOne() {
        cancelAutomaticWordSeparator();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || isPasswordField()) return;
        try {
            ic.beginBatchEdit();
            // Se existe uma seleção ativa, apagar substitui todo o intervalo selecionado.
            // commitText vazio é mais compatível com InputConnection do que apagar apenas
            // um caractere antes do cursor, que não afeta uma seleção.
            CharSequence selected = ic.getSelectedText(0);
            if (selected != null && selected.length() > 0) {
                ic.commitText("", 1);
            } else {
                ic.deleteSurroundingTextInCodePoints(1, 0);
            }
        } catch (Exception ignored) {
            // Não deixa uma falha pontual do editor travar o teclado.
        } finally {
            try { ic.endBatchEdit(); } catch (Exception ignored) { }
        }
        refreshSuggestions();
    }
    private String enterLabel() {
        EditorInfo info=getCurrentInputEditorInfo();
        if(info==null) return "↵";
        switch(info.imeOptions & EditorInfo.IME_MASK_ACTION) {
            case EditorInfo.IME_ACTION_GO: return "Ir";
            case EditorInfo.IME_ACTION_SEARCH: return "⌕";
            case EditorInfo.IME_ACTION_SEND: return "Enviar";
            case EditorInfo.IME_ACTION_DONE: return "OK";
            case EditorInfo.IME_ACTION_NEXT: return "Próximo";
            default: return "↵";
        }
    }

    private void enter() {
        InputConnection ic=getCurrentInputConnection(); if(ic==null)return;
        EditorInfo info=getCurrentInputEditorInfo();
        int action=info==null?EditorInfo.IME_ACTION_NONE:info.imeOptions & EditorInfo.IME_MASK_ACTION;
        if(action==EditorInfo.IME_ACTION_GO || action==EditorInfo.IME_ACTION_SEARCH || action==EditorInfo.IME_ACTION_SEND || action==EditorInfo.IME_ACTION_DONE || action==EditorInfo.IME_ACTION_NEXT) ic.performEditorAction(action);
        else ic.commitText("\n",1);
        upper = true;
        render();
    }
    private static class KeyboardWallpaperDrawable extends android.graphics.drawable.Drawable {
        private final GradientDrawable base;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int accentColor;
        private final String mark;
        KeyboardWallpaperDrawable(int background, int surface, int accent, String mark) {
            this.base = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{background, surface, background});
            this.accentColor = accent;
            this.mark = mark;
        }
        @Override public void draw(Canvas canvas) {
            android.graphics.Rect bounds = getBounds();
            base.setBounds(bounds);
            base.draw(canvas);
            float w = bounds.width(), h = bounds.height();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, w * 0.008f));
            paint.setColor(accentColor);
            paint.setAlpha(16);
            float radius = Math.min(w, h) * 0.30f;
            canvas.drawCircle(w * 0.78f, h * 0.48f, radius, paint);
            canvas.drawCircle(w * 0.78f, h * 0.48f, radius * 0.78f, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
            paint.setTextSize(Math.min(w * 0.17f, h * 0.24f));
            paint.setAlpha(19);
            canvas.drawText(mark, w * 0.78f, h * 0.54f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, w * 0.004f));
            paint.setAlpha(12);
            canvas.drawLine(w * 0.48f, 0, w, h * 0.72f, paint);
            paint.setAlpha(255);
        }
        @Override public void setAlpha(int alpha) { base.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { base.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

}
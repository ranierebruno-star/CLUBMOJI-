package br.com.clubmoji.sdk;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.widget.TextView;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders CLUBMOJI shortcode tokens and assigned private-use code points as
 * inline drawable spans inside an app that explicitly integrates this SDK.
 * It cannot change how non-integrated third-party apps render messages.
 */
public final class ClubmojiRenderer {
    private static final Pattern TOKEN = Pattern.compile(":clubmoji:([a-z0-9_]+):|([\\uE000-\\uE0FF])");

    private ClubmojiRenderer() { }

    /**
     * Replaces known shortcodes or CLUBMOJI private-use characters with inline
     * spans. Unknown shortcodes/code points remain readable as text/glyphs.
     * Map keys are stable club IDs. Drawable assets and trademark permissions
     * are supplied by the integrating app.
     */
    public static SpannableStringBuilder render(CharSequence source, Map<String, Drawable> crests) {
        SpannableStringBuilder result = new SpannableStringBuilder(source == null ? "" : source);
        applySpans(result, crests);
        return result;
    }

    /**
     * Applies spans directly to an existing editable field without replacing
     * its text, preserving cursor position and IME composition.
     */
    public static void renderEditable(android.widget.EditText target, Map<String, Drawable> crests) {
        if (target == null) throw new IllegalArgumentException("EditText obrigatório");
        android.text.Editable editable = target.getText();
        if (editable == null) return;
        applySpans(editable, crests);
    }

    /** Applies rendered content to a TextView owned by the integrating app. */
    public static void renderInto(TextView target, CharSequence source, Map<String, Drawable> crests) {
        if (target == null) throw new IllegalArgumentException("TextView obrigatório");
        target.setText(render(source, crests), TextView.BufferType.SPANNABLE);
    }

    private static void applySpans(android.text.Spannable text, Map<String, Drawable> crests) {
        CrestSpan[] previous = text.getSpans(0, text.length(), CrestSpan.class);
        for (CrestSpan span : previous) text.removeSpan(span);
        if (crests == null || crests.isEmpty() || text.length() == 0) return;
        Matcher matcher = TOKEN.matcher(text);
        while (matcher.find()) {
            String clubId;
            if (matcher.group(1) != null) {
                clubId = matcher.group(1);
            } else {
                clubId = ClubmojiEmojiCode.clubIdFor(text.charAt(matcher.start(2)));
            }
            Drawable drawable = clubId == null ? null : crests.get(clubId);
            if (drawable != null) {
                text.setSpan(new CrestSpan(copyDrawable(drawable)), matcher.start(), matcher.end(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    private static Drawable copyDrawable(Drawable source) {
        Drawable.ConstantState state = source.getConstantState();
        Drawable copy = state == null ? source.mutate() : state.newDrawable().mutate();
        copy.setCallback(null);
        return copy;
    }

    private static final class CrestSpan extends ReplacementSpan {
        private final Drawable drawable;

        CrestSpan(Drawable drawable) { this.drawable = drawable; }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end,
                                     Paint.FontMetricsInt metrics) {
            Paint.FontMetricsInt fm = paint.getFontMetricsInt();
            if (metrics != null) {
                metrics.ascent = fm.ascent;
                metrics.descent = fm.descent;
                metrics.top = fm.top;
                metrics.bottom = fm.bottom;
                metrics.leading = fm.leading;
            }
            int size = Math.max(1, fm.descent - fm.ascent);
            drawable.setBounds(0, 0, size, size);
            return size;
        }

        @Override public void draw(Canvas canvas, CharSequence text, int start, int end,
                                   float x, int top, int y, int bottom, Paint paint) {
            Paint.FontMetricsInt fm = paint.getFontMetricsInt();
            int size = Math.max(1, fm.descent - fm.ascent);
            float iconTop = y + (fm.ascent + fm.descent - size) / 2f;
            canvas.save();
            canvas.translate(x, iconTop);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
            canvas.restore();
        }
    }
}

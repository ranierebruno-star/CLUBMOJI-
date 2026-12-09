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
 * Renders CLUBMOJI shortcodes as inline drawable spans inside an app
 * that explicitly integrates this SDK. It does not modify other apps.
 */
public final class ClubmojiRenderer {
    private static final Pattern TOKEN = Pattern.compile(":clubmoji:([a-z0-9_]+):");

    private ClubmojiRenderer() { }

    /**
     * Replaces known tokens with inline spans. Unknown tokens remain readable text.
     * Map keys are stable club IDs (for example "spfc", "flamengo").
     * Drawable assets and trademark permissions are supplied by the integrating app.
     */
    public static SpannableStringBuilder render(CharSequence source, Map<String, Drawable> crests) {
        SpannableStringBuilder result = new SpannableStringBuilder(source == null ? "" : source);
        // Re-rendering a TextView after another crest loads must replace old spans,
        // not stack duplicate ReplacementSpans over the same shortcode ranges.
        CrestSpan[] previous = result.getSpans(0, result.length(), CrestSpan.class);
        for (CrestSpan span : previous) result.removeSpan(span);
        if (crests == null || crests.isEmpty()) return result;
        Matcher matcher = TOKEN.matcher(result);
        while (matcher.find()) {
            Drawable drawable = crests.get(matcher.group(1));
            if (drawable != null) {
                result.setSpan(new CrestSpan(copyDrawable(drawable)), matcher.start(), matcher.end(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return result;
    }

    /** Applies rendered content to a TextView owned by the integrating app. */
    public static void renderInto(TextView target, CharSequence source, Map<String, Drawable> crests) {
        if (target == null) throw new IllegalArgumentException("TextView obrigatório");
        target.setText(render(source, crests), TextView.BufferType.SPANNABLE);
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

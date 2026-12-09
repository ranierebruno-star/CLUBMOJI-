package br.com.clubmoji;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

public final class SpfcCrestArt {
    private SpfcCrestArt() {}
    public static void draw(Canvas canvas, int width, int height) {
        if (width <= 0 || height <= 0) return;
        int save = canvas.save();
        float scale = Math.min(width / 512f, height / 512f);
        float ox = (width - 512f * scale) / 2f;
        float oy = (height - 512f * scale) / 2f;
        canvas.translate(ox, oy);
        canvas.scale(scale, scale);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path shield = new Path();
        shield.moveTo(28,24); shield.lineTo(484,24); shield.lineTo(484,260);
        shield.lineTo(256,494); shield.lineTo(28,260); shield.close();
        p.setColor(Color.BLACK); p.setStyle(Paint.Style.FILL); canvas.drawPath(shield,p);
        Path white = new Path();
        white.moveTo(39,35); white.lineTo(473,35); white.lineTo(473,255);
        white.lineTo(256,480); white.lineTo(39,255); white.close();
        p.setColor(Color.WHITE); canvas.drawPath(white,p);
        Path inner = new Path();
        inner.moveTo(56,52); inner.lineTo(456,52); inner.lineTo(456,249);
        inner.lineTo(256,456); inner.lineTo(56,249); inner.close();
        p.setColor(Color.BLACK); canvas.drawPath(inner,p);
        p.setColor(Color.WHITE); canvas.drawRect(74,70,438,205,p);
        p.setColor(Color.BLACK); canvas.drawRect(78,74,434,201,p);
        p.setColor(Color.WHITE); p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed",android.graphics.Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(92); p.setLetterSpacing(0);
        canvas.drawText("SPFC",256,164,p);
        Path red = new Path();
        red.moveTo(56,222); red.lineTo(224,222); red.lineTo(224,423); red.close();
        p.setColor(Color.rgb(205,0,25)); canvas.drawPath(red,p);
        Path black = new Path();
        black.moveTo(288,222); black.lineTo(456,222); black.lineTo(288,423); black.close();
        p.setColor(Color.BLACK); canvas.drawPath(black,p);
        Path center = new Path();
        center.moveTo(224,222); center.lineTo(288,222); center.lineTo(288,423); center.lineTo(256,456); center.lineTo(224,423); center.close();
        p.setColor(Color.WHITE); canvas.drawPath(center,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xffe9e9e9);
        canvas.drawPath(shield,p);
        canvas.restoreToCount(save);
    }
}
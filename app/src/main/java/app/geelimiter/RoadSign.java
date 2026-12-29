package app.geelimiter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.View;

final class RoadSign extends View {
    private int value;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect bounds = new Rect();

    RoadSign(Context context, int limit) {
        super(context);
        paint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        setLimit(limit);
    }

    void setLimit(int limit) {
        value = limit;
        setContentDescription("Ограничение " + limit + " км/ч");
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(cx, cy);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setColor(0xFFF41F31);
        canvas.drawCircle(cx, cy, radius * 0.963f, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, radius * 0.789f, paint);
        String number = Integer.toString(value);
        paint.setColor(0xFF080A0D);
        paint.setTextSize(radius * 1.25f);
        paint.getTextBounds(number, 0, number.length(), bounds);
        if (bounds.width() > radius * 1.30f) {
            paint.setTextSize(paint.getTextSize() * radius * 1.30f / bounds.width());
            paint.getTextBounds(number, 0, number.length(), bounds);
        }
        canvas.drawText(number, cx - bounds.exactCenterX(), cy - bounds.exactCenterY(), paint);
    }
}

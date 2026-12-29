package app.geelimiter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ViewGroup;

/** A miniature screen. Position values describe travel within the available space. */
final class PositionPad extends ViewGroup {
    private final Options.Layout layout;
    private final Point screen;
    private final RoadSign sign;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF frame = new RectF();
    private float offsetX, offsetY;

    PositionPad(Context context, Point screen, Options.Layout layout, int limit) {
        super(context);
        this.screen = screen;
        this.layout = layout;
        sign = new RoadSign(context, limit);
        addView(sign);
        setWillNotDraw(false);
        setClickable(true);
        setContentDescription("Положение знака. Нажмите на нужное место или перетащите знак.");
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(width, height);
        float factor = Math.min((width - 6f) / screen.x, (height - 6f) / screen.y);
        float w = Math.round(screen.x * factor);
        float h = Math.round(screen.y * factor);
        frame.set((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2);
        int spec = MeasureSpec.makeMeasureSpec(layout.diameter((int) w, (int) h), MeasureSpec.EXACTLY);
        sign.measure(spec, spec);
    }

    @Override protected void onDraw(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.BG);
        canvas.drawRoundRect(frame, 12, 12, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Ui.LINE);
        paint.setStrokeWidth(2);
        canvas.drawRoundRect(frame, 12, 12, paint);
        paint.setStrokeWidth(1);
        for (int i = 1; i < 3; i++) {
            float x = frame.left + frame.width() * i / 3f;
            float y = frame.top + frame.height() * i / 3f;
            canvas.drawLine(x, frame.top, x, frame.bottom, paint);
            canvas.drawLine(frame.left, y, frame.right, y, paint);
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int size = sign.getMeasuredWidth();
        int x = Math.round(frame.left + (frame.width() - size) * layout.x / 100f);
        int y = Math.round(frame.top + (frame.height() - size) * layout.y / 100f);
        sign.layout(x, y, x + size, y + size);
    }

    private int percent(float n) { return Math.max(0, Math.min(100, Math.round(n * 100))); }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!frame.contains(x, y)) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                boolean inside = x >= sign.getLeft() && x <= sign.getRight()
                        && y >= sign.getTop() && y <= sign.getBottom();
                offsetX = inside ? x - sign.getLeft() : sign.getWidth() / 2f;
                offsetY = inside ? y - sign.getTop() : sign.getHeight() / 2f;
                break;
            case MotionEvent.ACTION_UP:
                getParent().requestDisallowInterceptTouchEvent(false);
                performClick();
                break;
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        layout.x = percent((x - offsetX - frame.left) / (frame.width() - sign.getWidth()));
        layout.y = percent((y - offsetY - frame.top) / (frame.height() - sign.getHeight()));
        requestLayout();
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}

package app.geelimiter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class Ui {
    static final int BG = 0xFF0D1116;
    static final int PANEL = 0xFF191F27;
    static final int TILE = 0xFF262F39;
    static final int LINE = 0xFF35404C;
    static final int WHITE = 0xFFF4F7FB;
    static final int MUTED = 0xFFABB9C8;
    static final int GREEN = 0xFFC1FC63;
    static final int INK = 0xFF142006;
    static final int AMBER = 0xFFFFCC77;
    static final int RED = 0xFFFF676E;
    static final int MATCH = -1;
    static final int WRAP = -2;

    final Activity activity;
    private final float density;
    final boolean compact, wide;
    final int inset;

    Ui(Activity activity) {
        this.activity = activity;
        density = activity.getResources().getDisplayMetrics().density;
        int width = activity.getResources().getConfiguration().screenWidthDp;
        int height = activity.getResources().getConfiguration().screenHeightDp;
        wide = width >= 920 || (width >= 710 && width > height);
        compact = width < 510 || (wide && width < 1010);
        inset = compact ? 15 : 24;
    }

    int dp(float n) { return Math.round(density * n); }

    GradientDrawable box(int color, int radius, int border) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        if (border != 0) shape.setStroke(dp(1.5f), border);
        return shape;
    }

    void surface(View view, int color, int radius, int border) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x38879DA1),
                box(color, radius, border), box(Color.WHITE, radius, 0)));
        view.setFocusable(true);
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(activity);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout panel() {
        LinearLayout l = column();
        pad(l, compact ? 15 : 21, wide ? 14 : compact ? 16 : 20);
        l.setBackground(box(PANEL, 24, 0));
        return l;
    }

    void pad(View view, int x, int y) {
        view.setPadding(dp(x), dp(y), dp(x), dp(y));
    }

    void add(LinearLayout parent, View view, int w, int h, float weight, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, weight);
        if (parent.getOrientation() == LinearLayout.VERTICAL) lp.topMargin = dp(gap);
        else lp.leftMargin = dp(gap);
        parent.addView(view, lp);
    }

    void stack(LinearLayout parent, View view, int gap) {
        add(parent, view, MATCH, WRAP, 0, gap);
    }

    void flex(LinearLayout row, View view, int gap) {
        add(row, view, 0, WRAP, 1, gap);
    }

    TextView text(String text, float size, int color, boolean bold) {
        TextView v = new TextView(activity);
        v.setText(text);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        v.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    TextView heading(String title) {
        return text(title, compact ? 20 : 24, WHITE, true);
    }

    TextView button(String title, boolean primary, View.OnClickListener action) {
        TextView v = text(title, compact ? 17 : 20, primary ? INK : WHITE, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(compact ? 54 : 62));
        pad(v, compact ? 12 : 16, 10);
        surface(v, primary ? GREEN : TILE, 16, 0);
        v.setOnClickListener(action);
        return v;
    }

    void icon(TextView view, String symbol, int color) {
        Drawable icon = new Symbol(symbol, color);
        int size = dp(compact ? 21 : 25);
        icon.setBounds(0, 0, size, size);
        view.setCompoundDrawables(icon, null, null, null);
        view.setCompoundDrawablePadding(dp(9));
    }

    AlertDialog dialog(String title, LinearLayout container) {
        pad(container, compact ? 18 : 26, 24);
        TextView label = heading(title);
        label.setPadding(0, 0, 0, dp(18));
        container.addView(label, 0);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(container);
        AlertDialog dialog = new AlertDialog.Builder(activity).setView(scroll).create();
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(box(PANEL, 26, 0));
            int available = activity.getResources().getConfiguration().screenWidthDp - 24;
            window.setLayout(dp(Math.min(580, available)), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dialog;
    }

    static final class Symbol extends Drawable {
        private final String type;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Symbol(String type, int color) {
            this.type = type;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(color);
        }

        @Override public void draw(Canvas c) {
            c.save();
            c.translate(getBounds().left, getBounds().top);
            c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            switch (type) {
                case "power":
                    c.drawArc(3, 3, 21, 21, -51, 282, false, paint);
                    c.drawLine(12, 2, 12, 11, paint);
                    break;
                case "play":
                    Path path = new Path();
                    path.moveTo(6, 4);
                    path.lineTo(20, 12);
                    path.lineTo(6, 20);
                    path.close();
                    paint.setStyle(Paint.Style.FILL_AND_STROKE);
                    c.drawPath(path, paint);
                    break;
                case "edit":
                    Path pencil = new Path();
                    pencil.moveTo(4, 16);
                    pencil.lineTo(16, 4);
                    pencil.lineTo(20, 8);
                    pencil.lineTo(8, 20);
                    pencil.lineTo(3, 21);
                    pencil.close();
                    c.drawPath(pencil, paint);
                    c.drawLine(13, 7, 17, 11, paint);
                    break;
                case "position":
                    c.drawCircle(12, 12, 7, paint);
                    c.drawLine(12, 1, 12, 7, paint);
                    c.drawLine(12, 17, 12, 23, paint);
                    c.drawLine(1, 12, 7, 12, paint);
                    c.drawLine(17, 12, 23, 12, paint);
                    break;
                case "sound":
                    Path speaker = new Path();
                    speaker.moveTo(3, 9);
                    speaker.lineTo(7, 9);
                    speaker.lineTo(12, 5);
                    speaker.lineTo(12, 19);
                    speaker.lineTo(7, 15);
                    speaker.lineTo(3, 15);
                    speaker.close();
                    c.drawPath(speaker, paint);
                    c.drawArc(10, 7, 18, 17, -50, 100, false, paint);
                    c.drawArc(6, 3, 22, 21, -48, 96, false, paint);
                    break;
                case "selected":
                    c.drawCircle(12, 12, 9, paint);
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(12, 12, 5, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    break;
                default:
                    c.drawCircle(12, 12, 9, paint);
            }
            c.restore();
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}

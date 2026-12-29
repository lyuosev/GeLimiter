package app.geelimiter;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.WindowManager;

/** One owner for the real warning and the short, mutually exclusive output tests. */
final class Output {
    private static final long SIGN_DURATION_MS = 5000;
    private static Output instance;
    static Output get(Context context) {
        if (instance == null) instance = new Output(context.getApplicationContext());
        return instance;
    }

    private final Context app;
    private final Options options;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable testEnd = () -> {
        testing = false;
        detach();
    };
    private final Runnable warningEnd = this::clearLive;
    private final Runnable retryHud = this::retryHud;
    private WindowManager windows;
    private RoadSign view;
    private final Signal signal;
    private boolean testing;
    private int liveLimit;
    private boolean fallback;
    private boolean unavailable;

    private Output(Context app) {
        this.app = app;
        options = new Options(app);
        signal = new Signal(app, handler);
    }

    boolean isFallback() { return fallback; }
    boolean unavailable() { return unavailable; }
    boolean isLive() { return liveLimit != 0; }

    String test(Display display, Options.Layout layout) {
        if (isLive()) return "Сейчас активно предупреждение о превышении.";
        cancelTest();
        if (!Settings.canDrawOverlays(app)) return "Разрешите показ поверх других приложений.";
        if (display == null || !display.isValid()) return "Экран недоступен.";
        if (!show(display, layout, options.previewLimit())) return "Android отклонил вывод на этот экран. Проверьте разрешения ГУ.";
        testing = true;
        handler.postDelayed(testEnd, SIGN_DURATION_MS);
        play();
        return null;
    }

    void cancelTest() {
        if (!testing) return;
        handler.removeCallbacks(testEnd);
        testEnd.run();
        signal.stop();
    }

    void warn(int limit) {
        cancelTest();
        handler.removeCallbacks(warningEnd);
        liveLimit = limit;
        redraw();
        handler.postDelayed(warningEnd, SIGN_DURATION_MS);
        play();
    }

    void redraw() {
        if (!isLive()) return;
        handler.removeCallbacks(retryHud);
        if (java.util.Arrays.binarySearch(options.limits(), liveLimit) < 0) {
            clearLive();
            return;
        }
        detach();
        fallback = false;
        if (options.hud()) {
            if (show(options.confirmedProjection(), options.layout(true), liveLimit)) {
                unavailable = false;
                return;
            }
            fallback = true;
            handler.postDelayed(retryHud, 750);
        }
        unavailable = !show(options.main(), options.layout(false), liveLimit);
    }

    // The display may be listed before WindowManager accepts overlays at boot.
    // Keep the GU fallback in place until the HUD actually accepts this sign.
    private void retryHud() {
        if (!isLive() || !fallback || !options.hud()) return;
        if (show(options.confirmedProjection(), options.layout(true), liveLimit)) {
            fallback = false;
            unavailable = false;
            if (SpeedService.running != null) SpeedService.running.publish();
        } else handler.postDelayed(retryHud, 750);
    }

    void clearLive() {
        handler.removeCallbacks(warningEnd);
        handler.removeCallbacks(retryHud);
        if (isLive()) {
            liveLimit = 0;
            detach();
        }
        fallback = false;
        unavailable = false;
    }

    void stop() {
        clearLive();
        if (!testing) signal.stop();
    }

    private boolean show(Display display, Options.Layout layout, int limit) {
        if (display == null || !display.isValid() || !Settings.canDrawOverlays(app)) return false;
        try {
            Context context = app.createDisplayContext(display);
            int type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
            if (Build.VERSION.SDK_INT >= 30) context = context.createWindowContext(type, null);
            WindowManager manager = context.getSystemService(WindowManager.class);
            Point size = Options.size(display);
            int diameter = layout.diameter(size.x, size.y);
            int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    diameter, diameter, type, flags, PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.LEFT;
            params.x = Math.round((size.x - diameter) * layout.x / 100f);
            params.y = Math.round((size.y - diameter) * layout.y / 100f);
            params.setTitle("GeLimiter");
            RoadSign sign = new RoadSign(context, limit);
            manager.addView(sign, params);
            detach();
            windows = manager;
            view = sign;
            return true;
        } catch (RuntimeException error) {
            Log.w("GeLimiter", "Cannot display sign", error);
            return false;
        }
    }

    private void detach() {
        if (view == null) return;
        try {
            windows.removeViewImmediate(view);
        } catch (RuntimeException ignored) {
            // The system can destroy the window first when the display disconnects.
        }
        view = null;
        windows = null;
    }

    void play() {
        signal.play(options.volume());
    }
}

package app.geelimiter;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Display;
import java.util.Arrays;
import java.util.Locale;

final class Options {
    final SharedPreferences prefs;
    private final DisplayManager displays;
    private final Context app;
    private static final int[] DEFAULTS = {80, 120, 150};

    Options(Context context) {
        app = context.getApplicationContext();
        prefs = app.getSharedPreferences("limiter", Context.MODE_PRIVATE);
        displays = app.getSystemService(DisplayManager.class);
    }

    int[] limits() {
        int[] values = new int[DEFAULTS.length];
        int count = 0;
        for (int i = 0; i < values.length; i++) {
            int saved = prefs.getInt("limit" + i, 0);
            if (saved >= 10 && saved <= 250) values[count++] = saved;
        }
        // Partially populated old settings may already contain a new default in another slot.
        for (int candidate : DEFAULTS) {
            if (count == values.length) break;
            boolean used = false;
            for (int value : values) if (value == candidate) used = true;
            if (!used) values[count++] = candidate;
        }
        Arrays.sort(values);
        return values;
    }

    int previewLimit() { return limits()[0]; }
    boolean enabled() { return prefs.getBoolean("enabled", false); }
    boolean hud() { return prefs.getBoolean("hud", false); }
    boolean autoStart() { return prefs.getBoolean("auto", false); }
    int volume() { return prefs.getInt("volume", 90); }

    boolean precise() {
        return app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    boolean background() {
        return Build.VERSION.SDK_INT < 29 || app.checkSelfPermission(
                Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    Display main() { return displays.getDisplay(Display.DEFAULT_DISPLAY); }
    Display[] all() { return displays.getDisplays(); }

    static Point size(Display display) {
        Point size = new Point();
        display.getRealSize(size);
        return size;
    }

    static String label(Display display) {
        Point p = size(display);
        return "№ " + display.getDisplayId() + "  ·  " + p.x + " × " + p.y;
    }

    static String signature(Display display) {
        return label(display) + "  " + display.getName();
    }

    Display projection() {
        String chosen = prefs.getString("display", "");
        // 2.0.0–2.0.1 stored "№ <transient Android ID>  ·  <resolution>  <name>".
        // Preserve that format for updates. Never use the ID alone for identification.
        String separator = "  ·  ";
        int split = chosen.indexOf(separator);
        String profile = split < 0 ? "" : chosen.substring(split + separator.length());
        boolean atlas = profile.startsWith("800 × 480  ") &&
                chosen.equals(prefs.getString("verified", ""));
        Display sameProfile = null, sameSize = null;
        int profiles = 0, sizes = 0;
        for (Display display : all()) {
            if (display.getDisplayId() == Display.DEFAULT_DISPLAY || !display.isValid()) continue;
            Point p = size(display);
            String currentProfile = p.x + " × " + p.y + "  " + display.getName();
            String current = "№ " + display.getDisplayId() + separator + currentProfile;
            if (chosen.equals(current)) return display;
            if (currentProfile.equals(profile)) {
                sameProfile = display;
                profiles++;
            }
            if (p.x == 800 && p.y == 480) {
                sameSize = display;
                sizes++;
            }
            if (chosen.isEmpty() && display.getName().toLowerCase(Locale.ROOT).contains("hud"))
                return display;
        }
        if (profiles > 0) return profiles == 1 ? sameProfile : null;
        // ONE OS can also change the display name. Only use a unique secondary 800×480.
        return (atlas || chosen.isEmpty()) && sizes == 1 ? sameSize : null;
    }

    Display confirmedProjection() {
        String chosen = prefs.getString("display", "");
        if (chosen.isEmpty() || !chosen.equals(prefs.getString("verified", ""))) return null;
        return projection();
    }

    boolean confirmed(Display display) {
        if (display == null || !display.isValid()) return false;
        Display resolved = confirmedProjection();
        return resolved != null && resolved.getDisplayId() == display.getDisplayId();
    }

    Layout layout(boolean projection) {
        String key = projection ? "hud." : "main.";
        return new Layout(prefs.getInt(key + "size", projection ? 32 : 38),
                prefs.getInt(key + "x", projection ? 90 : 93),
                prefs.getInt(key + "y", projection ? 45 : 19));
    }

    void saveLayout(boolean projection, Layout value) {
        String key = projection ? "hud." : "main.";
        prefs.edit().putInt(key + "size", value.size)
                .putInt(key + "x", value.x).putInt(key + "y", value.y).apply();
    }

    static final class Layout {
        int size, x, y;
        Layout(int size, int x, int y) {
            this.size = size;
            this.x = x;
            this.y = y;
        }
        int diameter(int width, int height) {
            return Math.max(1, Math.round(Math.min(width, height) * size / 100f));
        }
    }
}

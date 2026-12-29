package app.geelimiter;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

public final class SpeedService extends Service implements LocationListener, DisplayManager.DisplayListener {
    static SpeedService running;
    static Runnable onChange;
    private static final int NOTICE = 80;
    private static final long MAX_AGE = 6000;
    private static final String CHANNEL = "speed";
    private final Threshold threshold = new Threshold();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = () -> clearFix("Поиск GPS");
    private LocationManager locations;
    private DisplayManager displays;
    private Options options;
    private Output output;
    private int speed = -1;
    private String state = "Поиск GPS";
    private long lastSample = -1;
    private String lastNotice;
    private String limitsLabel;
    private boolean subscribed;

    int speed() { return speed; }
    String state() { return state; }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        options = new Options(this);
        configureLimits();
        output = Output.get(this);
        locations = getSystemService(LocationManager.class);
        displays = getSystemService(DisplayManager.class);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Контроль скорости", NotificationManager.IMPORTANCE_LOW));
        startForeground(NOTICE, notification("Поиск GPS"));
        displays.registerDisplayListener(this, handler);
        running = this;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) {
            options.prefs.edit().putBoolean("enabled", false).apply();
        }
        if (!options.enabled() || !options.precise()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!subscribed) {
            try {
                locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0f, this, Looper.getMainLooper());
                subscribed = true;
                if (!locations.isProviderEnabled(LocationManager.GPS_PROVIDER)) state = "GPS выключен";
            } catch (SecurityException e) {
                state = "Нет доступа к GPS";
            } catch (IllegalArgumentException e) {
                state = "Нет GPS на устройстве";
            }
        }
        publish();
        return START_STICKY;
    }

    @Override public void onLocationChanged(Location fix) {
        long time = fix.getElapsedRealtimeNanos() / 1000000L;
        long age = SystemClock.elapsedRealtime() - time;
        if (time <= lastSample || age < 0 || age >= MAX_AGE || !fix.hasSpeed()) return;
        float ms = fix.getSpeed();
        if (!Float.isFinite(ms) || ms < 0 || ms > 110 ||
                (fix.hasSpeedAccuracy() && fix.getSpeedAccuracyMetersPerSecond() > 4f)) return;
        if (lastSample >= 0 && time - lastSample >= MAX_AGE) threshold.lostFix();
        lastSample = time;
        speed = Math.round(ms * 3.6f);
        state = "GPS подключён";
        handler.removeCallbacks(timeout);
        handler.postDelayed(timeout, MAX_AGE - age);
        evaluate();
    }

    private void configureLimits() {
        int[] values = options.limits();
        threshold.configure(values);
        limitsLabel = values[0] + " / " + values[1] + " / " + values[2];
    }

    private void evaluate() {
        int limit = threshold.accept(speed, lastSample);
        if (limit != 0) output.warn(limit);
        publish();
    }

    void refreshSettings() {
        configureLimits();
        if (lastSample >= 0 && SystemClock.elapsedRealtime() - lastSample >= MAX_AGE) {
            clearFix("Поиск GPS");
            return;
        }
        if (speed >= 0) {
            output.redraw();
            evaluate();
        } else publish();
    }

    private void clearFix(String info) {
        handler.removeCallbacks(timeout);
        speed = -1;
        state = info;
        threshold.lostFix();
        output.clearLive();
        publish();
    }

    @Override public void onProviderDisabled(String provider) { clearFix("GPS выключен"); }
    @Override public void onProviderEnabled(String provider) { clearFix("Поиск GPS"); }
    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }

    private void screenChanged() {
        output.redraw();
        publish();
    }
    @Override public void onDisplayAdded(int id) { screenChanged(); }
    @Override public void onDisplayRemoved(int id) { screenChanged(); }
    @Override public void onDisplayChanged(int id) { screenChanged(); }
    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        screenChanged();
    }

    private Notification notification(String message) {
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), flags);
        PendingIntent stop = PendingIntent.getService(this, 2,
                new Intent(this, SpeedService.class).setAction("stop"), flags);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_status)
                .setContentTitle("GeLimiter  ·  " + limitsLabel + " км/ч")
                .setContentText(message).setContentIntent(open).setOngoing(true)
                .setShowWhen(false).setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, "Отключить", stop).build()).build();
    }

    void publish() {
        String status = state;
        if (!Settings.canDrawOverlays(this) || output.unavailable()) status = "Знак недоступен · проверьте разрешения";
        else if (options.hud() && (output.isFallback() || options.confirmedProjection() == null))
            status = "HUD недоступен · вывод на ГУ";
        else if (speed >= 0) status = "Контроль включён  ·  " + (options.hud() ? "HUD" : "Экран ГУ");
        String key = status + limitsLabel;
        if (!key.equals(lastNotice)) {
            lastNotice = key;
            getSystemService(NotificationManager.class).notify(NOTICE, notification(status));
        }
        if (onChange != null) onChange.run();
    }

    @Override public void onDestroy() {
        running = null;
        handler.removeCallbacks(timeout);
        displays.unregisterDisplayListener(this);
        if (subscribed) locations.removeUpdates(this);
        output.stop();
        stopForeground(true);
        if (onChange != null) onChange.run();
        super.onDestroy();
    }
}

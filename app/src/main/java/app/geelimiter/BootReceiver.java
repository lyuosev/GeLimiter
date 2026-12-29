package app.geelimiter;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        Options opts = new Options(context);
        if (!opts.enabled() || !opts.autoStart() || !opts.precise() ||
                !opts.background() || !Settings.canDrawOverlays(context)) return;
        try {
            context.startForegroundService(new Intent(context, SpeedService.class));
        } catch (RuntimeException e) {
            android.util.Log.w("GeLimiter", "Autostart unavailable", e);
        }
    }
}

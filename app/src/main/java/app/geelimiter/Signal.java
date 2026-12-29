package app.geelimiter;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.util.Log;
import android.widget.Toast;
import java.io.IOException;

/** The service and both screen tests use the same navigation audio route. */
final class Signal {
    private static final AudioAttributes GUIDANCE = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
    private final Context app;
    private final Handler handler;
    private final AudioManager audio;
    private final Runnable timeout = this::stop;
    private MediaPlayer player;
    private AudioFocusRequest focus;

    Signal(Context app, Handler handler) {
        this.app = app;
        this.handler = handler;
        audio = app.getSystemService(AudioManager.class);
    }

    void play(int volume) {
        stop();
        if (volume == 0) return;
        try (AssetFileDescriptor source = app.getResources().openRawResourceFd(R.raw.alert)) {
            if (source == null) throw new IOException("Missing audio resource");
            player = new MediaPlayer();
            player.setAudioAttributes(GUIDANCE);
            player.setDataSource(source);
            float gain = volume / 100f;
            player.setVolume(gain, gain);
            player.setOnPreparedListener(this::start);
            player.setOnCompletionListener(p -> { if (p == player) stop(); });
            player.setOnErrorListener((p, what, extra) -> {
                if (p == player) fail(new IOException("Audio error " + what + "/" + extra));
                return true;
            });
            // Drop stale alerts if the head unit's decoder is slow to start.
            handler.postDelayed(timeout, 3000);
            player.prepareAsync();
        } catch (IOException | RuntimeException e) {
            fail(e);
        }
    }

    private void start(MediaPlayer prepared) {
        if (prepared != player) return;
        try {
            handler.removeCallbacks(timeout);
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(GUIDANCE)
                    .setOnAudioFocusChangeListener(change -> {
                        if (prepared != player) return;
                        if (change == AudioManager.AUDIOFOCUS_LOSS
                                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stop();
                    }, handler)
                    .build();
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                Log.w("GeLimiter", "Navigation audio focus denied");
                stop();
                return;
            }
            prepared.start();
            handler.postDelayed(timeout, prepared.getDuration() + 2000L);
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    private void fail(Exception error) {
        Log.w("GeLimiter", "Cannot play alert", error);
        stop();
        Toast.makeText(app, "Не удалось воспроизвести сигнал", Toast.LENGTH_LONG).show();
    }

    void stop() {
        handler.removeCallbacks(timeout);
        if (player != null) {
            player.release();
            player = null;
        }
        if (focus != null) {
            try {
                audio.abandonAudioFocusRequest(focus);
            } catch (RuntimeException e) {
                Log.w("GeLimiter", "Cannot release audio focus", e);
            }
            focus = null;
        }
    }
}

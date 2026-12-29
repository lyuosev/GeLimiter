package app.geelimiter;

import android.widget.SeekBar;

abstract class BarListener implements SeekBar.OnSeekBarChangeListener {
    @Override public void onStartTrackingTouch(SeekBar bar) { }
    @Override public void onStopTrackingTouch(SeekBar bar) { }
}

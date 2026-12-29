package app.geelimiter;

import static app.geelimiter.Ui.*;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.graphics.Typeface;
import android.hardware.display.DisplayManager;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;

public final class MainActivity extends Activity implements DisplayManager.DisplayListener {
    private Ui ui;
    private Options opts;
    private Output output;
    private TextView power, speed, status, hudLabel, chooseGu, chooseHud, volumeLabel, autoInfo;
    private RoadSign sign;
    private Switch auto;
    private DisplayManager screens;
    private final TextView[] presets = new TextView[3];
    private Runnable deferred;
    private boolean waitingOverlay;
    private boolean waitingBackground;
    private boolean waitingFine;
    private boolean showingRunning;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new Ui(this);
        opts = new Options(this);
        output = Output.get(this);
        screens = getSystemService(DisplayManager.class);
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        LinearLayout layout = ui.column();
        ui.pad(layout, ui.inset, ui.wide ? 12 : ui.compact ? 16 : 22);
        page.addView(layout);
        ui.stack(layout, header(), 0);

        LinearLayout content = ui.wide ? ui.row() : ui.column();
        content.setGravity(Gravity.TOP);
        ui.stack(layout, content, ui.wide ? 14 : ui.compact ? 17 : 24);
        LinearLayout left = ui.column();
        LinearLayout right = ui.column();
        if (ui.wide) {
            ui.flex(content, left, 0);
            ui.flex(content, right, 20);
        } else {
            ui.stack(content, left, 0);
            ui.stack(content, right, 16);
        }
        ui.stack(left, dashboard(), 0);
        ui.stack(left, limits(), 16);
        ui.stack(right, destinations(), 0);
        ui.stack(ui.wide ? left : right, soundPanel(), 16);
        ui.stack(right, startupPanel(), 16);
        ShortcutManager shortcuts = getSystemService(ShortcutManager.class);
        if (shortcuts != null && shortcuts.isRequestPinShortcutSupported()) {
            ui.stack(right, ui.button("Добавить ярлык на рабочий стол", false, v -> {
                try {
                    Intent open = new Intent(this, MainActivity.class).setAction(Intent.ACTION_MAIN);
                    ShortcutInfo shortcut = new ShortcutInfo.Builder(this, "open")
                            .setShortLabel("GeLimiter")
                            .setIcon(Icon.createWithResource(this, R.drawable.ic_app))
                            .setIntent(open).build();
                    if (!shortcuts.requestPinShortcut(shortcut, null)) toast("Лаунчер не принял ярлык");
                } catch (RuntimeException error) {
                    toast("Этот лаунчер не поддерживает закрепление ярлыка");
                }
            }), 16);
        }
        setContentView(page);
        refresh();
    }

    private View header() {
        LinearLayout row = ui.row();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_status);
        logo.setColorFilter(GREEN);
        ui.add(row, logo, ui.compact ? 32 : 44, ui.compact ? 32 : 44, 0, 0);
        TextView brand = ui.text("GeLimiter", ui.compact ? 23 : 31, WHITE, true);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(-0.04f);
        ui.add(row, brand, WRAP, WRAP, 0, 8);
        ui.flex(row, ui.text(ui.compact ? "" : "2.0.2", 16, MUTED, false), 9);
        power = ui.button("Включить", true, v -> toggle());
        ui.add(row, power, WRAP, WRAP, 0, 0);
        return row;
    }

    private View dashboard() {
        LinearLayout panel = ui.panel();
        status = ui.text("", ui.compact ? 17 : 21, MUTED, true);
        status.setOnClickListener(v -> {
            if (SpeedService.running != null && !getSystemService(LocationManager.class)
                    .isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                settings(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            } else if (SpeedService.running != null && !Settings.canDrawOverlays(this)) {
                overlay(this::changed);
            }
        });
        ui.stack(panel, status, 0);
        LinearLayout row = ui.row();
        LinearLayout number = ui.column();
        speed = ui.text("—", ui.compact ? 78 : 112, WHITE, true);
        speed.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        speed.setSingleLine();
        speed.setLetterSpacing(-0.035f);
        speed.setAutoSizeTextTypeUniformWithConfiguration(40, ui.compact ? 86 : 116, 2,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        ui.add(number, speed, MATCH, ui.compact ? 99 : ui.wide ? 112 : 132, 0, 0);
        ui.stack(number, ui.text("км/ч", ui.compact ? 18 : 23, MUTED, true), 0);
        ui.flex(row, number, 0);
        sign = new RoadSign(this, opts.previewLimit());
        sign.setOnClickListener(v -> position());
        int diameter = ui.compact ? 106 : ui.wide ? 134 : 151;
        ui.add(row, sign, diameter, diameter, 0, 12);
        ui.stack(panel, row, 8);
        return panel;
    }

    private View limits() {
        LinearLayout panel = ui.panel();
        LinearLayout head = ui.row();
        ui.flex(head, ui.heading("Пороги, км/ч"), 0);
        TextView edit = ui.button("Изменить", false, v -> editLimits());
        edit.setMinHeight(ui.dp(48));
        ui.icon(edit, "edit", WHITE);
        ui.add(head, edit, WRAP, WRAP, 0, 6);
        ui.stack(panel, head, 0);
        LinearLayout row = ui.row();
        for (int i = 0; i < presets.length; i++) {
            TextView tile = ui.text("", ui.compact ? 32 : 43, GREEN, true);
            tile.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            tile.setGravity(Gravity.CENTER);
            tile.setSingleLine();
            tile.setAutoSizeTextTypeUniformWithConfiguration(21, ui.compact ? 36 : 46, 1,
                    android.util.TypedValue.COMPLEX_UNIT_SP);
            ui.surface(tile, 0xFF293925, 16, 0);
            tile.setOnClickListener(v -> editLimits());
            presets[i] = tile;
            ui.add(row, tile, 0, ui.compact ? 74 : 88, 1, i == 0 ? 0 : 10);
        }
        ui.stack(panel, row, 16);
        ui.stack(panel, ui.text("Все три порога действуют одновременно", 16, MUTED, false), 12);
        return panel;
    }

    private View destinations() {
        LinearLayout panel = ui.panel();
        ui.stack(panel, ui.heading("Вывод знака"), 0);
        LinearLayout row = ui.row();
        chooseGu = ui.button("Экран ГУ", false, v -> {
            opts.prefs.edit().putBoolean("hud", false).apply();
            changed();
        });
        chooseHud = ui.button("HUD", false, v -> {
            if (opts.confirmedProjection() != null) {
                opts.prefs.edit().putBoolean("hud", true).apply();
                changed();
            } else test(true);
        });
        ui.flex(row, chooseGu, 0);
        ui.flex(row, chooseHud, 10);
        ui.stack(panel, row, 17);

        LinearLayout tests = ui.row();
        TextView testMain = ui.button("Тест ГУ", false, v -> test(false));
        TextView testHud = ui.button("Тест HUD", false, v -> test(true));
        ui.icon(testMain, "play", GREEN);
        ui.icon(testHud, "play", GREEN);
        ui.flex(tests, testMain, 0);
        ui.flex(tests, testHud, 10);
        ui.stack(panel, tests, 10);
        TextView position = ui.button("Размер и положение", false, v -> position());
        ui.icon(position, "position", WHITE);
        ui.stack(panel, position, 10);
        hudLabel = ui.text("", ui.compact ? 15 : 18, MUTED, false);
        hudLabel.setMinHeight(ui.dp(50));
        hudLabel.setOnClickListener(v -> selectDisplay());
        hudLabel.setFocusable(true);
        ui.stack(panel, hudLabel, 5);
        return panel;
    }

    private View soundPanel() {
        LinearLayout panel = ui.panel();
        LinearLayout row = ui.row();
        ui.flex(row, ui.heading("Громкость"), 0);
        volumeLabel = ui.text(volumeText(opts.volume()), ui.compact ? 18 : 21, GREEN, true);
        ui.add(row, volumeLabel, WRAP, WRAP, 0, 5);
        TextView listen = ui.button("", false, v -> {
            if (output.isLive()) toast("Уже активно предупреждение");
            else if (opts.volume() == 0) toast("Увеличьте громкость");
            else output.play();
        });
        listen.setContentDescription("Прослушать сигнал");
        ui.icon(listen, "sound", WHITE);
        listen.setCompoundDrawablePadding(0);
        listen.setMinHeight(ui.dp(50));
        ui.add(row, listen, WRAP, WRAP, 0, 14);
        ui.stack(panel, row, 0);
        SeekBar bar = new SeekBar(this);
        bar.setMax(100);
        bar.setProgress(opts.volume());
        bar.setContentDescription("Громкость сигнала");
        bar.setOnSeekBarChangeListener(new BarListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean user) {
                volumeLabel.setText(volumeText(progress));
                if (user) opts.prefs.edit().putInt("volume", progress).apply();
            }
        });
        ui.add(panel, bar, MATCH, 52, 0, 4);
        return panel;
    }

    private static String volumeText(int percent) { return percent == 0 ? "Выкл." : percent + " %"; }

    private View startupPanel() {
        LinearLayout panel = ui.panel();
        LinearLayout row = ui.row();
        ui.flex(row, ui.heading("Автозапуск"), 0);
        auto = new Switch(this);
        auto.setContentDescription("Автозапуск после загрузки ГУ");
        auto.setMinHeight(ui.dp(52));
        auto.setSwitchMinWidth(ui.dp(64));
        auto.setScaleY(1.25f);
        auto.setOnClickListener(v -> toggleAuto());
        ui.add(row, auto, WRAP, WRAP, 0, 6);
        ui.stack(panel, row, 0);
        autoInfo = ui.text("", ui.compact ? 16 : 18, MUTED, false);
        autoInfo.setOnClickListener(v -> toggleAuto());
        ui.stack(panel, autoInfo, 4);
        return panel;
    }

    private void select(TextView view, boolean selected) {
        ui.surface(view, selected ? 0xFF293925 : TILE, 16, selected ? GREEN : 0);
        view.setTextColor(selected ? GREEN : WHITE);
        ui.icon(view, selected ? "selected" : "unselected", selected ? GREEN : MUTED);
        view.setSelected(selected);
    }

    private void refresh() {
        boolean active = SpeedService.running != null && opts.enabled();
        showingRunning = active;
        ui.surface(power, active ? TILE : GREEN, 16, 0);
        power.setText(active ? "Отключить" : "Включить");
        power.setTextColor(active ? WHITE : INK);
        ui.icon(power, "power", active ? WHITE : INK);
        int[] limits = opts.limits();
        for (int i = 0; i < presets.length; i++) {
            presets[i].setText(String.valueOf(limits[i]));
        }
        select(chooseGu, !opts.hud());
        select(chooseHud, opts.hud());
        Display target = opts.projection();
        String details = target == null ? "Экран HUD не найден" : "HUD  " + Options.label(target);
        if (opts.hud() && !opts.confirmed(target)) details = "HUD недоступен · вывод на ГУ";
        hudLabel.setText(details + "    ›");
        boolean allowed = opts.autoStart() && opts.background() && opts.precise();
        auto.setChecked(allowed);
        autoInfo.setText(!allowed ? "Включать контроль после загрузки ГУ" :
                (active ? "Контроль возобновится после загрузки ГУ" :
                        "Нажмите «Включить», чтобы возобновлять контроль после загрузки ГУ"));
        updateSpeed();
    }

    private void updateSpeed() {
        SpeedService service = SpeedService.running;
        int value = service != null ? service.speed() : -1;
        int[] limits = opts.limits();
        int current = limits[0];
        for (int limit : limits) if (value >= limit) current = limit;
        sign.setLimit(current);
        boolean over = value >= current;
        speed.setText(value >= 0 ? String.valueOf(value) : "—");
        speed.setTextColor(over ? RED : WHITE);
        String info = service == null ? "Контроль выключен" : service.state();
        if (over) info = "Достигнут порог " + current + " км/ч";
        if (service != null && (!Settings.canDrawOverlays(this) || output.unavailable())) {
            info = "Разрешите показ поверх окон";
        } else if (output.isFallback()) info = "HUD недоступен · знак на ГУ";
        status.setText("●  " + info);
        status.setTextColor(service == null ? MUTED : over ? RED : value < 0 ? AMBER : GREEN);
    }

    private void changed() {
        output.cancelTest();
        if (SpeedService.running != null) SpeedService.running.refreshSettings();
        refresh();
    }

    private void toggle() {
        if (SpeedService.running != null && opts.enabled()) {
            opts.prefs.edit().putBoolean("enabled", false).apply();
            stopService(new Intent(this, SpeedService.class));
            refresh();
        } else enable(false);
    }

    private void enable(boolean wantAuto) {
        if (!opts.precise()) {
            deferred = () -> enable(wantAuto);
            if (opts.prefs.getBoolean("asked", false) &&
                    !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
                deferred = null;
                explain("Нужен точный GPS", "В разрешениях приложения откройте «Местоположение» и включите точную геолокацию.",
                        this::appSettings);
                return;
            }
            opts.prefs.edit().putBoolean("asked", true).apply();
            waitingFine = true;
            requestPermissions(new String[] {Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION}, 10);
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            overlay(() -> enable(wantAuto));
            return;
        }
        opts.prefs.edit().putBoolean("enabled", true).apply();
        try {
            startForegroundService(new Intent(this, SpeedService.class));
        } catch (RuntimeException e) {
            opts.prefs.edit().putBoolean("enabled", false).apply();
            toast("Android не разрешил запуск службы");
            refresh();
            return;
        }
        if (wantAuto) allowAuto();
        else if (!opts.prefs.getBoolean("autoAsked", false)) {
            opts.prefs.edit().putBoolean("autoAsked", true).apply();
            if (opts.background()) opts.prefs.edit().putBoolean("auto", true).apply();
            else allowAuto();
        }
        refresh();
    }

    private void toggleAuto() {
        if (opts.autoStart() && opts.background() && opts.precise()) {
            opts.prefs.edit().putBoolean("auto", false).apply();
        } else enable(true);
        refresh();
    }

    private void allowAuto() {
        opts.prefs.edit().putBoolean("autoAsked", true).apply();
        if (opts.background()) {
            opts.prefs.edit().putBoolean("auto", true).apply();
            return;
        }
        explain("Автозапуск с ГУ",
                "Чтобы после перезагрузки получать скорость по GPS, выберите «Разрешения» → «Местоположение» → «Разрешать всегда». Во время поездки контроль уже работает.",
                () -> {
                    // Android may recreate the activity after a grant in Settings.
                    opts.prefs.edit().putBoolean("auto", true).apply();
                    waitingBackground = true;
                    if (Build.VERSION.SDK_INT == 29) {
                        requestPermissions(new String[] { Manifest.permission.ACCESS_BACKGROUND_LOCATION }, 11);
                    } else appSettings();
                });
    }

    private void overlay(Runnable action) {
        deferred = action;
        explain("Знак поверх приложений", "Разрешите GeLimiter показывать знак поверх карты и других окон. Затем вернитесь в приложение.",
                () -> {
                    waitingOverlay = true;
                    Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
                    if (intent.resolveActivity(getPackageManager()) == null) intent.setData(null);
                    settings(intent);
                });
    }

    private void appSettings() {
        settings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    private void settings(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException ex) {
            waitingBackground = waitingOverlay = false;
            toast("Откройте разрешения GeLimiter в настройках Android");
        }
    }

    private void explain(String title, String body, Runnable action) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(body)
                .setNegativeButton("Позже", null)
                .setPositiveButton("Настройки", (dialog, which) -> action.run()).show();
    }

    private void resumeDeferred(boolean granted) {
        Runnable action = deferred;
        deferred = null;
        if (granted && action != null) action.run();
        else if (!granted) toast("Разрешение не выдано");
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] grants) {
        super.onRequestPermissionsResult(code, names, grants);
        if (code == 10 && waitingFine) {
            waitingFine = false;
            resumeDeferred(opts.precise());
        }
        if (code == 11) finishBackground();
        refresh();
    }

    private void finishBackground() {
        waitingBackground = false;
        opts.prefs.edit().putBoolean("auto", opts.background()).apply();
        if (!opts.background()) toast("Для автозапуска нужен постоянный доступ к GPS");
    }

    @Override protected void onResume() {
        super.onResume();
        if (waitingOverlay) {
            waitingOverlay = false;
            resumeDeferred(Settings.canDrawOverlays(this));
        }
        if (waitingBackground && Build.VERSION.SDK_INT != 29) finishBackground();
        if (opts.enabled() && opts.autoStart() && opts.precise() && opts.background()
                && Settings.canDrawOverlays(this) && SpeedService.running == null) {
            enable(false);
        }
        refresh();
    }

    @Override protected void onStart() {
        super.onStart();
        screens.registerDisplayListener(this, null);
        SpeedService.onChange = () -> {
            if (showingRunning != (SpeedService.running != null && opts.enabled())) refresh();
            else updateSpeed();
        };
    }

    @Override protected void onStop() {
        SpeedService.onChange = null;
        screens.unregisterDisplayListener(this);
        super.onStop();
    }

    @Override public void onDisplayAdded(int id) { refresh(); }
    @Override public void onDisplayRemoved(int id) { output.cancelTest(); refresh(); }
    @Override public void onDisplayChanged(int id) { refresh(); }

    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }
    private void editLimits() {
        LinearLayout panel = ui.column();
        EditText[] values = new EditText[3];
        int[] limits = opts.limits();
        for (int i = 0; i < 3; i++) {
            LinearLayout row = ui.row();
            EditText number = new EditText(this);
            number.setInputType(InputType.TYPE_CLASS_NUMBER);
            number.setFilters(new InputFilter[] {new InputFilter.LengthFilter(3)});
            number.setText(String.valueOf(limits[i]));
            number.setTextSize(29);
            number.setTextColor(WHITE);
            number.setSelectAllOnFocus(true);
            number.setGravity(Gravity.CENTER);
            number.setContentDescription("Лимит " + (i + 1));
            values[i] = number;
            ui.add(row, ui.button("−5", false, v -> adjust(number, -5)), ui.compact ? 65 : 90, WRAP, 0, 0);
            ui.flex(row, number, 8);
            ui.add(row, ui.button("+5", false, v -> adjust(number, 5)), ui.compact ? 65 : 90, WRAP, 0, 8);
            ui.stack(panel, row, i == 0 ? 0 : 13);
        }
        TextView hint = ui.text("От 10 до 250 км/ч. Числа можно вводить вручную.", 17, MUTED, false);
        ui.stack(panel, hint, 16);
        AlertDialog dialog = ui.dialog("Лимиты скорости", panel);
        actions(panel, dialog, () -> {
            int[] numbers = new int[3];
            for (int i = 0; i < 3; i++) {
                numbers[i] = readNumber(values[i]);
                if (numbers[i] < 10 || numbers[i] > 250) {
                    hint.setText("Введите скорость от 10 до 250 км/ч.");
                    hint.setTextColor(RED);
                    values[i].requestFocus();
                    return;
                }
            }
            java.util.Arrays.sort(numbers);
            if (numbers[0] == numbers[1] || numbers[1] == numbers[2]) {
                hint.setTextColor(RED);
                hint.setText("Укажите три разных значения скорости.");
                return;
            }
            opts.prefs.edit().remove("preset").putInt("limit0", numbers[0]).putInt("limit1", numbers[1])
                    .putInt("limit2", numbers[2]).apply();
            dialog.dismiss();
            changed();
        });
    }

    private int readNumber(EditText field) {
        try { return Integer.parseInt(field.getText().toString()); }
        catch (NumberFormatException ex) { return 0; }
    }

    private void adjust(EditText field, int delta) {
        int value = Math.min(250, Math.max(10, readNumber(field) + delta));
        field.setText(String.valueOf(value));
        field.selectAll();
    }

    private void actions(LinearLayout panel, AlertDialog dialog, Runnable save) {
        LinearLayout row = ui.row();
        ui.flex(row, ui.button("Отмена", false, v -> dialog.dismiss()), 0);
        ui.flex(row, ui.button("Сохранить", true, v -> save.run()), 10);
        ui.stack(panel, row, 20);
    }

    private void position() {
        boolean hud = opts.hud();
        Display display = hud ? opts.projection() : opts.main();
        if (display == null) {
            selectDisplay();
            return;
        }
        Options.Layout draft = opts.layout(hud);
        LinearLayout panel = ui.column();
        ui.stack(panel, ui.text("Перетащите знак на нужное место", 18, MUTED, false), 0);
        PositionPad pad = new PositionPad(this, Options.size(display), draft, opts.previewLimit());
        int screenHeight = getResources().getConfiguration().screenHeightDp;
        ui.add(panel, pad, MATCH, Math.min(320, Math.max(175, screenHeight - 405)), 0, 14);
        TextView size = ui.text("Размер  ·  " + draft.size + " %", 20, WHITE, true);
        ui.stack(panel, size, 15);
        SeekBar slider = new SeekBar(this);
        slider.setContentDescription("Диаметр в процентах от короткой стороны");
        slider.setMax(55);
        slider.setProgress(draft.size - 10);
        slider.setOnSeekBarChangeListener(new BarListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                draft.size = value + 10;
                size.setText("Размер  ·  " + draft.size + " %");
                pad.requestLayout();
            }
        });
        ui.add(panel, slider, MATCH, 54, 0, 0);
        TextView trySign = ui.button(hud ? "Тест HUD" : "Тест ГУ", false, v -> {
            if (!Settings.canDrawOverlays(this)) {
                overlay(() -> showTest(display, draft, false));
            } else showTest(display, draft, false);
        });
        ui.icon(trySign, "play", GREEN);
        ui.stack(panel, trySign, 6);
        AlertDialog dialog = ui.dialog(hud ? "Знак на HUD" : "Знак на экране ГУ", panel);
        dialog.setOnDismissListener(d -> output.cancelTest());
        actions(panel, dialog, () -> {
            opts.saveLayout(hud, draft);
            dialog.dismiss();
            changed();
        });
    }

    private void selectDisplay() {
        ArrayList<Display> displays = new ArrayList<>();
        for (Display display : opts.all()) {
            if (display.getDisplayId() != Display.DEFAULT_DISPLAY && display.isValid()) displays.add(display);
        }
        if (displays.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("HUD не найден")
                    .setMessage("Android видит только основной экран. Проверьте, включена ли проекция в настройках автомобиля. Пока знак доступен на ГУ.")
                    .setPositiveButton("Понятно", null).show();
            return;
        }
        LinearLayout panel = ui.column();
        ui.stack(panel, ui.text("Выберите экран проекции на стоянке. На Atlas это часто дисплей 800 × 480.", 17, MUTED, false), 0);
        AlertDialog dialog = ui.dialog("Дисплей HUD", panel);
        for (Display display : displays) {
            TextView option = ui.button(Options.label(display) + "\n" + display.getName(),
                    opts.confirmed(display), v -> {
                        dialog.dismiss();
                        runTest(display, true);
                    });
            ui.stack(panel, option, 12);
        }
        ui.stack(panel, ui.button("Назад", false, v -> dialog.dismiss()), 12);
    }

    private void test(boolean hud) {
        Display display = hud ? opts.projection() : opts.main();
        if (display == null) {
            selectDisplay();
            return;
        }
        runTest(display, hud);
    }

    private void runTest(Display display, boolean hud) {
        if (!Settings.canDrawOverlays(this)) {
            overlay(() -> showTest(display, opts.layout(hud), hud));
        } else showTest(display, opts.layout(hud), hud);
    }

    private void showTest(Display display, Options.Layout layout, boolean verify) {
        String error = output.test(display, layout);
        if (error != null) {
            toast(error);
            return;
        }
        if (!verify) return;
        LinearLayout panel = ui.column();
        ui.stack(panel, ui.text("Виден знак «" + opts.previewLimit() + "» на лобовом стекле? " +
                "Проверьте изображение на стоянке.", 20, WHITE, false), 0);
        ui.stack(panel, ui.text("Дисплей " + Options.label(display), 17, MUTED, false), 12);
        AlertDialog dialog = ui.dialog("Проверка HUD", panel);
        dialog.setOnDismissListener(d -> output.cancelTest());
        ui.stack(panel, ui.button("Да, использовать HUD", true, v -> {
            dialog.dismiss();
            if (!display.isValid()) {
                toast("Дисплей отключён");
                return;
            }
            String name = Options.signature(display);
            opts.prefs.edit().putString("display", name).putString("verified", name)
                    .putBoolean("hud", true).apply();
            changed();
        }), 20);
        ui.stack(panel, ui.button("Нет, оставить на ГУ", false, v -> {
            dialog.dismiss();
            opts.prefs.edit().putBoolean("hud", false).remove("display").remove("verified").apply();
            changed();
        }), 10);
        ui.stack(panel, ui.button("Выбрать другой дисплей", false, v -> {
            dialog.dismiss();
            selectDisplay();
        }), 10);
    }
}

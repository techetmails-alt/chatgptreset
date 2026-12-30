package app.chatgptreset;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;

import java.util.Locale;

/** Any color for the ground of the widget and for the plates on it. The page wears them at once, the widget as soon as the finger lifts. */
public final class ColorActivity extends Activity {
    private static final int[] GROUNDS = {Palette.GROUND, 0xFF1448A0, 0xFF8CC8EE, 0xFF14603C, 0xFFA6DEC4, 0xFF55309A, 0xFFF0A6C0, 0xFFE27A1C, 0xFFF2CC45, 0xFF50545C, 0xFF0E0F12, 0xFFF6F6F4};
    private static final int[] PLATES = {Palette.PLATE, 0xFF111216, 0xFFFFFFFF, 0xFFB00020, 0xFF0B5A35, 0xFFF5C518, 0xFF4A1E9E, 0xFF1F7AE0, 0xFF19A7A0, 0xFFE8590C, 0xFFE64980, 0xFF868E96};
    private static final String[] GROUND_NAMES = {"Красный", "Синий", "Голубой", "Зелёный", "Мятный", "Фиолетовый", "Розовый", "Оранжевый", "Жёлтый", "Серый", "Чёрный", "Белый"};
    private static final String[] PLATE_NAMES = {"Тёмно-синий", "Чёрный", "Белый", "Красный", "Зелёный", "Жёлтый", "Фиолетовый", "Синий", "Бирюзовый", "Оранжевый", "Розовый", "Серый"};
    private static final int IN_ROW = 6;

    private Settings settings;
    private SeekBar hue, full, bright;
    private EditText code;
    private boolean plates;   // the plates are being colored, not the ground
    private boolean writing;  // the page itself moves its controls

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_color);
        settings = new Settings(this);
        plates = state != null && state.getBoolean("plates");
        // Opened from the menu of a widget, which wants an answer.
        int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        findViewById(R.id.ground).setOnClickListener(v -> turn(false));
        findViewById(R.id.plate).setOnClickListener(v -> turn(true));
        findViewById(R.id.done).setOnClickListener(v -> finish());
        findViewById(R.id.reset).setOnClickListener(v -> {
            settings.file.edit().remove("ground").remove("plate").apply();
            turn(plates);
            WidgetProvider.redraw(this);
        });
        hue = slider(R.id.hue);
        full = slider(R.id.full);
        bright = slider(R.id.bright);
        code = findViewById(R.id.code);
        code.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                String hex = s.toString().replace("#", "");
                if (writing || hex.length() != 6) return;
                pick(0xFF000000 | Integer.parseInt(hex, 16), false);
                WidgetProvider.redraw(ColorActivity.this);
            }
        });
        turn(plates);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("plates", plates);
    }

    private int now() {
        return plates ? settings.plate() : settings.ground();
    }

    private void turn(boolean toPlates) {
        plates = toPlates;
        LinearLayout box = findViewById(R.id.samples);
        box.removeAllViews();
        int[] colors = plates ? PLATES : GROUNDS;
        int gap = dp(6);
        for (int from = 0; from < colors.length; from += IN_ROW) {
            LinearLayout row = new LinearLayout(this);
            for (int i = from; i < from + IN_ROW; i++) {
                int color = colors[i];
                View v = new View(this);
                v.setContentDescription((plates ? PLATE_NAMES : GROUND_NAMES)[i]);
                v.setTag(color);
                v.setOnClickListener(x -> {
                    pick(color, true);
                    WidgetProvider.redraw(this);
                });
                LinearLayout.LayoutParams room = new LinearLayout.LayoutParams(0, dp(44), 1);
                room.setMargins(i == from ? 0 : gap, from == 0 ? 0 : gap, 0, 0);
                row.addView(v, room);
            }
            box.addView(row);
        }
        pick(now(), true);
    }

    /** Takes a color. moveCode: the field shows it too, unless the person is typing there. */
    private void pick(int color, boolean moveCode) {
        settings.file.edit().putInt(plates ? "plate" : "ground", color).apply();
        writing = true;
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        if (hsv[1] > 0 && hsv[2] > 0) hue.setProgress(Math.round(hsv[0])); // gray has no hue, black no fullness either
        if (hsv[2] > 0) full.setProgress(Math.round(hsv[1] * 100));
        bright.setProgress(Math.round(hsv[2] * 100));
        if (moveCode) code.setText(String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF));
        writing = false;
        paint();
    }

    private SeekBar slider(int id) {
        SeekBar bar = findViewById(id);
        GradientDrawable line = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0, 0});
        line.setCornerRadius(dp(5));
        bar.setProgressDrawable(line);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar b, int at, boolean byPerson) {
                if (!byPerson || writing) return;
                int color = Color.HSVToColor(new float[]{hue.getProgress(), full.getProgress() / 100f, bright.getProgress() / 100f});
                settings.file.edit().putInt(plates ? "plate" : "ground", color).apply();
                writing = true;
                code.setText(String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF));
                writing = false;
                paint();
            }

            @Override
            public void onStartTrackingTouch(SeekBar b) { }

            @Override
            public void onStopTrackingTouch(SeekBar b) {
                WidgetProvider.redraw(ColorActivity.this);
            }
        });
        return bar;
    }

    @Override
    protected void onStop() {
        WidgetProvider.redraw(this); // also after a change by the arrow keys, which no finger ends
        super.onStop();
    }

    private void paint() {
        Palette p = Palette.of(this);
        Painter.page(this, p);
        Painter.plate(findViewById(plates ? R.id.plate : R.id.ground), p.accent, p.onAccent);
        Painter.plate(findViewById(plates ? R.id.ground : R.id.plate), p.box, p.ink);
        findViewById(R.id.ground).setSelected(!plates);
        findViewById(R.id.plate).setSelected(plates);

        ViewGroup box = findViewById(R.id.samples);
        for (int r = 0; r < box.getChildCount(); r++) for (int i = 0; i < IN_ROW; i++) {
            View v = ((ViewGroup) box.getChildAt(r)).getChildAt(i);
            boolean on = (int) v.getTag() == now();
            GradientDrawable form = new GradientDrawable();
            form.setColor((int) v.getTag());
            form.setCornerRadius(dp(12));
            form.setStroke(dp(on ? 3 : 1), on ? p.ink : p.soft);
            v.setBackground(form);
            v.setSelected(on);
        }
        float h = hue.getProgress(), s = full.getProgress() / 100f, b = bright.getProgress() / 100f;
        int[] rainbow = new int[7];
        for (int i = 0; i < 7; i++) rainbow[i] = Color.HSVToColor(new float[]{i * 60 % 360, 1, 1});
        track(hue, p, rainbow);
        track(full, p, Color.HSVToColor(new float[]{h, 0, b}), Color.HSVToColor(new float[]{h, 1, b}));
        track(bright, p, 0xFF000000, Color.HSVToColor(new float[]{h, s, 1}));
    }

    /** Paints the line of a slider. It stays the same drawable: with a new one the slider would forget how thin the line is. */
    private void track(SeekBar bar, Palette p, int... colors) {
        GradientDrawable line = (GradientDrawable) bar.getProgressDrawable();
        line.setColors(colors);
        line.setStroke(1, p.soft);
        bar.setThumbTintList(ColorStateList.valueOf(p.ink));
    }

    private int dp(int x) {
        return Math.round(x * getResources().getDisplayMetrics().density);
    }
}

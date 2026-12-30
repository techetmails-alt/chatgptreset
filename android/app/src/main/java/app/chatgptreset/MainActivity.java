package app.chatgptreset;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.time.ZoneId;
import java.util.List;

/** The same news as on the widget, and all that can be set. */
public final class MainActivity extends Activity {
    private static final int FEW = 6;
    private Store store;
    private Settings settings;
    private boolean all; // the whole list of news is open
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (file, key) -> runOnUiThread(this::show);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        store = new Store(this);
        settings = new Settings(this);
        all = state != null && state.getBoolean("all");
        ((TextView) findViewById(R.id.about)).setText(getString(R.string.about, BuildConfig.VERSION_NAME));
        click(R.id.add, this::add);
        click(R.id.color, () -> startActivity(new Intent(this, ColorActivity.class)));
        click(R.id.tibo, () -> OpenActivity.open(this, OpenActivity.TIBO));
        click(R.id.update, () -> OpenActivity.open(this, Updates.APK));
        click(R.id.allow, this::allow);
        click(R.id.more, () -> {
            all = true;
            show();
        });
        click(R.id.reload, () -> {
            LoadJob.now(this);
            Toast.makeText(this, "Обновляю новости", Toast.LENGTH_SHORT).show();
        });
        if (Build.VERSION.SDK_INT >= 33 && !settings.file.contains("asked")) ask();
    }

    @Override
    protected void onStart() {
        super.onStart();
        store.file.registerOnSharedPreferenceChangeListener(changed);
        settings.file.registerOnSharedPreferenceChangeListener(changed);
        show();
        LoadJob.keep(this);
        if (store.isOlderThan(10 * 60000L)) LoadJob.now(this);
    }

    @Override
    protected void onStop() {
        store.file.unregisterOnSharedPreferenceChangeListener(changed);
        settings.file.unregisterOnSharedPreferenceChangeListener(changed);
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("all", all);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        show();
        LoadJob.keep(this);
    }

    private void click(int id, Runnable then) {
        findViewById(id).setOnClickListener(v -> then.run());
    }

    private void add() {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (!manager.isRequestPinAppWidgetSupported() || !manager.requestPinAppWidget(new ComponentName(this, WidgetProvider.class), null, null))
            Toast.makeText(this, "Задержите палец на главном экране, откройте «Виджеты» и найдите «Сброс лимитов»", Toast.LENGTH_LONG).show();
    }

    @android.annotation.TargetApi(33)
    private void ask() {
        settings.file.edit().putBoolean("asked", true).apply();
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    /** After a refusal the phone may not ask again, so its own settings open. */
    private void allow() {
        if (Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) ask();
        else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    private void show() {
        long now = System.currentTimeMillis();
        Forecast f = store.forecast(now);
        String age = store.age(now);
        text(R.id.label, f.label + (age.isEmpty() ? "" : " · " + age));
        text(R.id.value, f.value);
        text(R.id.hour, f.hour == null ? "" : f.hour);
        text(R.id.below, (f.hour == null ? f.sub + (f.wait.isEmpty() ? "" : " · ") : "") + f.wait + (f.usual ? " · обычное время прошлых сбросов" : "") + (f.last && f.at > 0 ? " · пока последний" : ""));
        see(R.id.past, f.before != null);
        text(R.id.past_label, f.beforeDone ? "Прошлый сброс прошёл" : "Прошлый был обещан");
        text(R.id.past_value, f.before == null ? "" : f.before);
        text(R.id.update, settings.isOld() ? "Скачать новую версию " + settings.newName() : "");
        findViewById(R.id.head).setOnClickListener(v -> OpenActivity.open(this, f.url));

        Palette p = Palette.of(this);
        List<Item> items = store.shown();
        ViewGroup rows = findViewById(R.id.rows);
        rows.removeAllViews();
        for (Item n : all || items.size() <= FEW ? items : items.subList(0, FEW)) {
            View row = getLayoutInflater().inflate(R.layout.row, rows, false);
            words(row, R.id.title, n.title, p.ink);
            words(row, R.id.meta, Forecast.date(n.at, ZoneId.systemDefault()) + " · " + n.site, p.soft);
            ((ImageView) row.findViewById(R.id.mark)).setColorFilter(n.reset ? p.accent : p.soft);
            row.setOnClickListener(v -> OpenActivity.open(this, n.url));
            rows.addView(row);
        }
        see(R.id.more, !all && items.size() > FEW);
        showSwitches(p);
        Painter.page(this, p);
    }

    private void showSwitches(Palette p) {
        boolean allowed = getSystemService(android.app.NotificationManager.class).areNotificationsEnabled();
        ((TextView) findViewById(R.id.alerts_note)).setText(allowed ? R.string.alerts_note : R.string.alerts_off);
        see(R.id.allow, !allowed);
        see(R.id.switches, allowed);
        ViewGroup box = findViewById(R.id.switches);
        if (box.getChildCount() == 0) for (Alert alert : Alert.values()) getLayoutInflater().inflate(R.layout.row_switch, box);
        for (Alert alert : Alert.values()) {
            Switch s = (Switch) box.getChildAt(alert.ordinal());
            s.setText(alert.title);
            s.setTextColor(p.ink);
            int[][] states = {{android.R.attr.state_checked}, {}};
            s.setThumbTintList(new ColorStateList(states, new int[]{p.ink, p.soft}));
            s.setTrackTintList(new ColorStateList(states, new int[]{p.accent, p.box}));
            s.setOnCheckedChangeListener(null);
            s.setChecked(settings.wants(alert) && Notifier.isAllowed(this, alert));
            s.setOnCheckedChangeListener((v, on) -> set(alert, on));
        }
    }

    private void set(Alert alert, boolean on) {
        settings.file.edit().putBoolean(alert.key, on).apply();
        if (on && !Notifier.isAllowed(this, alert)) // switched off in the settings of the phone
            startActivity(new Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())
                    .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, alert.key));
        LoadJob.keep(this);
        Notifier.check(this); // sets or drops the alarm for the hour before
    }

    private void see(int id, boolean on) {
        findViewById(id).setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void text(int id, String words) {
        ((TextView) findViewById(id)).setText(words);
        see(id, !words.isEmpty());
    }

    private static void words(View row, int id, String words, int color) {
        TextView v = row.findViewById(id);
        v.setText(words);
        v.setTextColor(color);
    }
}

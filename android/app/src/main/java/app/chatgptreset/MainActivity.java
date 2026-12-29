package app.chatgptreset;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.ZoneId;

/** The same news as on the widget, with a button that puts the widget on the home screen. */
public final class MainActivity extends Activity {
    private Store store;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (file, key) -> runOnUiThread(this::show);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        store = new Store(this);
        findViewById(R.id.add).setOnClickListener(v -> add());
        findViewById(R.id.reload).setOnClickListener(v -> {
            LoadJob.start(this, true);
            Toast.makeText(this, "Обновляю новости", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        store.file.registerOnSharedPreferenceChangeListener(changed);
        show();
        if (System.currentTimeMillis() - store.loadedAt() > 10 * 60000L) LoadJob.start(this, true);
    }

    @Override
    protected void onStop() {
        store.file.unregisterOnSharedPreferenceChangeListener(changed);
        super.onStop();
    }

    private void add() {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (!manager.isRequestPinAppWidgetSupported() || !manager.requestPinAppWidget(new ComponentName(this, WidgetProvider.class), null, null))
            Toast.makeText(this, "Задержите палец на главном экране, откройте «Виджеты» и найдите «Сброс лимитов»", Toast.LENGTH_LONG).show();
    }

    private void show() {
        long now = System.currentTimeMillis();
        Forecast f = store.forecast(now);
        String age = store.age(now);
        text(R.id.label, f.label + (age.isEmpty() ? "" : " · " + age));
        text(R.id.value, f.value);
        text(R.id.hour, f.hour == null ? "" : f.hour);
        text(R.id.below, (f.hour == null ? f.sub + (f.wait.isEmpty() ? "" : " · ") : "") + f.wait + (f.usual ? " · обычное время прошлых сбросов" : ""));
        findViewById(R.id.past).setVisibility(f.before == null ? View.GONE : View.VISIBLE);
        text(R.id.past_label, f.beforeDone ? "Прошлый сброс прошёл" : "Прошлый был обещан");
        text(R.id.past_value, f.before == null ? "" : f.before);
        findViewById(R.id.head).setOnClickListener(v -> OpenActivity.open(this, f.url));

        ViewGroup rows = findViewById(R.id.rows);
        rows.removeAllViews();
        for (Item n : store.items()) {
            View row = getLayoutInflater().inflate(R.layout.row, rows, false);
            ((TextView) row.findViewById(R.id.title)).setText(n.title);
            ((TextView) row.findViewById(R.id.meta)).setText(Forecast.date(n.at, ZoneId.systemDefault()) + " · " + n.site);
            ((ImageView) row.findViewById(R.id.mark)).setImageResource(n.reset ? R.drawable.mark_reset : R.drawable.mark);
            row.setOnClickListener(v -> OpenActivity.open(this, n.url));
            rows.addView(row);
        }
    }

    private void text(int id, String words) {
        TextView v = findViewById(id);
        v.setText(words);
        v.setVisibility(words.isEmpty() ? View.GONE : View.VISIBLE);
    }
}

package app.chatgptreset;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import java.time.ZoneId;

/** The widget. The system calls it about every 30 minutes, an alarm of its own when the words on it change. */
public final class WidgetProvider extends AppWidgetProvider {
    private static final String TICK = "app.chatgptreset.TICK", REFRESH = "app.chatgptreset.REFRESH";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (REFRESH.equals(action)) LoadJob.start(context, true);
        else if (TICK.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)) redraw(context);
        else super.onReceive(context, intent);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        redraw(context);
        LoadJob.start(context, false);
        LoadJob.keep(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        redraw(context);
    }

    @Override
    public void onDisabled(Context context) {
        context.getSystemService(AlarmManager.class).cancel(send(context, TICK));
        LoadJob.keep(context);
    }

    static PendingIntent refresh(Context context) {
        return send(context, REFRESH);
    }

    private static PendingIntent send(Context context, String action) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, WidgetProvider.class).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static int[] ids(Context context) {
        return AppWidgetManager.getInstance(context).getAppWidgetIds(new ComponentName(context, WidgetProvider.class));
    }

    static void redraw(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = ids(context);
        if (ids.length == 0) return;
        long now = System.currentTimeMillis();
        Store store = new Store(context);
        Forecast f = store.forecast(now);
        for (int id : ids) manager.updateAppWidget(id, Face.of(context, manager.getAppWidgetOptions(id), f, store.age(now)));
        manager.notifyAppWidgetViewDataChanged(ids, R.id.list);
        // It may come up to 10 minutes late and wakes no sleeping phone: that spares the battery.
        context.getSystemService(AlarmManager.class).setWindow(AlarmManager.RTC, f.nextTick(now, ZoneId.systemDefault()), 10 * 60000L, send(context, TICK));
    }
}

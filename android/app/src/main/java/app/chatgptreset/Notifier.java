package app.chatgptreset;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.time.Instant;
import java.time.ZoneId;

/** Tells of a reset: when the news promise it, an hour before it, and once it has come. */
final class Notifier {
    private Notifier() { }

    /** Tells what is new, and sets the alarm for the hour before the next reset. */
    static synchronized void check(Context context) {
        long now = System.currentTimeMillis();
        Store store = new Store(context);
        if (store.loadedAt() == 0) return;
        Settings settings = new Settings(context);
        Forecast f = store.forecast(now);
        Told told = settings.told();
        for (Alert alert : told.next(f, now)) if (settings.wants(alert)) switch (alert) {
            case PROMISED:
                show(context, alert, "Сброс обещан: " + f.value + (f.hour == null ? "" : ", " + f.hour), (f.wait.isEmpty() ? "" : up(f.wait) + (f.last ? ", пока последний" : "") + ". ") + f.headline, f.url, 0);
                break;
            case SOON:
                show(context, alert, "Сброс " + f.wait, f.value + ", " + f.hour + (f.usual ? ", обычное время прошлых сбросов" : ""), f.url, f.at - now + NoteReader.HOUR);
                break;
            case CAME:
                show(context, alert, "Сброс прошёл" + (f.last && !f.promised ? ", пока последний" : ""), f.cameHeadline, f.cameUrl, 0);
                break;
            default:
        }
        settings.save(told);

        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent wake = PendingIntent.getBroadcast(context, 0, new Intent(context, WakeReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (f.promised && f.hour != null && f.at - Told.AHEAD > now && settings.wants(Alert.SOON)) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, f.at - Told.AHEAD, wake);
        else alarms.cancel(wake);
    }

    static void newVersion(Context context, String name) {
        if (new Settings(context).wants(Alert.UPDATE)) show(context, Alert.UPDATE, "Вышла версия " + name, "Нажмите, чтобы скачать, и установите поверх старой", Updates.APK, 0);
    }

    /** life: after so many ms it goes by itself, 0 if it stays. */
    private static void show(Context context, Alert alert, String title, String text, String url, long life) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        channel(manager, alert);
        Intent open = url == null ? new Intent(context, MainActivity.class) : new Intent(context, OpenActivity.class).putExtra(OpenActivity.URL, url);
        Notification.Builder n = new Notification.Builder(context, alert.key).setSmallIcon(R.drawable.ic_alert).setColor(new Settings(context).ground())
                .setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(context, 10 + alert.ordinal(), open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        if (life > 0) n.setTimeoutAfter(life);
        int hour = Instant.now().atZone(ZoneId.systemDefault()).getHour();
        if (hour >= 23 || hour < 8) n.setGroup("night").setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY); // with no summary it makes no sound
        manager.notify(1 + alert.ordinal(), n.build());
    }

    private static void channel(NotificationManager manager, Alert alert) {
        manager.createNotificationChannel(new NotificationChannel(alert.key, alert.title, NotificationManager.IMPORTANCE_DEFAULT));
    }

    /** The phone's own settings let this kind through. */
    static boolean isAllowed(Context context, Alert alert) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        channel(manager, alert);
        return manager.areNotificationsEnabled() && manager.getNotificationChannel(alert.key).getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    private static String up(String words) {
        return words.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + words.substring(1);
    }
}

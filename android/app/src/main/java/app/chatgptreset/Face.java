package app.chatgptreset;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Locale;

/** Draws the widget for the size that the person gave it. */
final class Face {
    private Face() { }

    static RemoteViews of(Context context, Bundle options, Forecast f, String age) {
        int narrow = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), high = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        int broad = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), low = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
        if (narrow <= 0 || high <= 0) return draw(context, 320, 200, f, age); // the launcher has not said yet
        return new RemoteViews(draw(context, broad, low, f, age), draw(context, narrow, high, f, age));
    }

    /** width and height in dp. */
    static RemoteViews draw(Context context, int width, int height, Forecast f, String age) {
        boolean wide = width >= 250, tall = height >= 280;
        int layout = wide ? (height < 150 ? R.layout.face_flat : R.layout.face_list) : tall ? R.layout.face_tall : height < 130 ? R.layout.face_tiny : R.layout.face_small;
        RemoteViews v = new RemoteViews(context.getPackageName(), layout);
        // Text grows with the person's font size, so the room shrinks by it.
        float scale = context.getResources().getConfiguration().fontScale, room = (width - 32) / scale, rows = (height - 32) / scale;

        String label = f.label;
        if (layout == R.layout.face_list && !age.isEmpty()) label += " · " + age;
        else if (layout == R.layout.face_list && room > 280 && !label.contains("ChatGPT")) label += " · ChatGPT";
        else if (room < 92) label = shorter(label);
        text(v, R.id.label, label);
        boolean line = layout == R.layout.face_tiny && room < 140 && f.hour != null; // no room for the plate: "30 дек., 03:00"
        text(v, R.id.value, line ? f.value + ", " + f.hour.substring(2) : f.value);
        v.setTextViewTextSize(R.id.value, TypedValue.COMPLEX_UNIT_SP, line ? (room < 85 ? 11 : room < 110 ? 13 : 15) : layout == R.layout.face_tiny ? (room < 175 ? 18 : 20) : heroSize(f.value, layout == R.layout.face_list ? room * 0.55f : layout == R.layout.face_flat ? room * 0.5f : room, rows < 150 && !wide ? 28 : 34));
        text(v, R.id.hour, f.hour == null || line ? "" : f.hour);
        if (layout == R.layout.face_tiny) v.setTextViewTextSize(R.id.hour, TypedValue.COMPLEX_UNIT_SP, room < 175 ? 13 : 15);
        text(v, R.id.sub, f.hour == null ? f.sub : "");

        boolean beside = layout == R.layout.face_list && room >= 320 && f.hour != null;
        String usual = !f.usual ? "" : room < (layout == R.layout.face_list ? 190 : 100) ? "обычно" : "обычное время"; // it says that the news names no hour
        if (layout == R.layout.face_list) {
            text(v, R.id.wait, beside ? f.wait : "");
            text(v, R.id.usual, beside && f.usual ? "обычно" : "");
            text(v, R.id.below, beside ? "" : f.wait + (f.usual ? " · " + usual : ""));
            boolean past = tall && f.before != null;
            v.setViewVisibility(R.id.past, past ? View.VISIBLE : View.GONE);
            if (past) {
                text(v, R.id.past_label, room < 280 ? (f.beforeDone ? "Прошёл" : "Обещали") : f.beforeDone ? "Прошлый сброс прошёл" : "Прошлый был обещан");
                text(v, R.id.past_value, f.before);
            }
            v.setOnClickPendingIntent(R.id.refresh, WidgetProvider.refresh(context));
        } else {
            boolean low = rows < (layout == R.layout.face_flat ? 80 : 150) && layout != R.layout.face_tall; // no line of its own for "обычное время"
            String mark = low && f.usual && (room >= (layout == R.layout.face_flat ? 280 : layout == R.layout.face_tiny ? 135 : 105)) ? " · обычно" : "";
            text(v, R.id.wait, layout == R.layout.face_tiny && rows < 48 ? "" : layout == R.layout.face_small ? f.wait : f.wait + mark);
            if (layout == R.layout.face_small || layout == R.layout.face_tall) v.setTextViewTextSize(R.id.wait, TypedValue.COMPLEX_UNIT_SP, room < 125 ? (room < 85 ? 12 : 13) : 15);
            text(v, R.id.usual, low ? "" : usual);
            text(v, R.id.caption, layout == R.layout.face_small && rows < 130 ? "" : !age.isEmpty() ? age : !mark.isEmpty() ? "ChatGPT" + mark : room < 130 ? "ChatGPT" : "Лимиты ChatGPT");
        }
        if (layout == R.layout.face_list || layout == R.layout.face_tall) {
            v.setRemoteAdapter(R.id.list, new Intent(context, ListService.class));
            v.setEmptyView(R.id.list, R.id.empty);
            v.setTextViewText(R.id.empty, f.loaded ? context.getString(R.string.no_news) : "");
            v.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(context, 1, new Intent(context, OpenActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0))); // each row adds its own address
        }
        // The day opens the news that names it.
        Intent open = f.url != null ? new Intent(context, OpenActivity.class).putExtra(OpenActivity.URL, f.url) : new Intent(context, MainActivity.class);
        v.setOnClickPendingIntent(R.id.head, PendingIntent.getActivity(context, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    private static void text(RemoteViews v, int id, String text) {
        v.setTextViewText(id, text);
        v.setViewVisibility(id, text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** "Сброс обещан" is "Обещан" where the room is narrow and the type is large. */
    private static String shorter(String label) {
        String word = label.replace("Сброс ", "").replace(" сброс", "");
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }

    /** The largest size at which the words fit on one line. */
    private static int heroSize(String words, float room, int most) {
        float ems = 0;
        for (char c : words.toCharArray()) ems += c == ' ' || c == '.' ? 0.3f : Character.isUpperCase(c) ? 0.72f : 0.62f;
        for (int size : new int[]{34, 28, 24}) if (size <= most && ems * size <= room) return size;
        return 20;
    }
}

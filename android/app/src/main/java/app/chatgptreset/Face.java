package app.chatgptreset;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Locale;

/** Draws the widget for the size that the person gave it. */
final class Face {
    private static final float WHOLE = 118, SHORT = 80; // the button in a title row, with some room before it, in sp
    private static final float LINE = 1.18f;            // a line of text is so much higher than its size

    private Face() { }

    static RemoteViews of(Context context, Bundle options, Forecast f, String age) {
        int narrow = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), high = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        int broad = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), low = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
        if (narrow <= 0 || high <= 0) return draw(context, 320, 200, f, age); // the launcher has not said yet
        return new RemoteViews(draw(context, broad, low, f, age), draw(context, narrow, high, f, age));
    }

    /** width and height in dp. */
    static RemoteViews draw(Context context, int width, int height, Forecast f, String age) {
        // Text grows with the person's font size, so the room shrinks by it.
        float scale = scale(context), room = (width - 32) / scale;
        boolean wide = width >= 250;
        int layout = wide ? (height >= 280 ? R.layout.face_large : height >= 150 ? R.layout.face_list : room >= 285 ? R.layout.face_flat : R.layout.face_narrow)
                : height >= 280 ? R.layout.face_tall : height < 130 ? R.layout.face_tiny : low(context, room, height - 32, f, age) ? R.layout.face_low : R.layout.face_small;
        RemoteViews v = new RemoteViews(context.getPackageName(), layout);
        Skin skin = new Skin(context);
        skin.words(v, R.id.label, p -> p.soft).words(v, R.id.value, p -> p.ink).words(v, R.id.hour, p -> p.onAccent).words(v, R.id.wait, p -> p.ink)
                .picture(v, R.id.ground, p -> p.ground).picture(v, R.id.plate, p -> p.accent);
        if (layout != R.layout.face_tiny) skin.words(v, R.id.sub, p -> p.soft).words(v, R.id.usual, p -> p.soft);
        text(v, R.id.value, f.value);
        hour(v, f.hour);

        if (layout == R.layout.face_list || layout == R.layout.face_large) list(context, v, skin, layout == R.layout.face_large, room, f, age);
        else if (layout == R.layout.face_low) low(context, v, skin, room, f, age);
        else if (layout == R.layout.face_small || layout == R.layout.face_tall) column(context, v, skin, layout == R.layout.face_tall, room, height - 32, f, age);
        else if (layout == R.layout.face_tiny) tiny(context, v, skin, room, (height - 32) / scale, f);
        else flat(context, v, skin, layout == R.layout.face_flat, room, height / scale, f);

        if (layout == R.layout.face_list || layout == R.layout.face_large || layout == R.layout.face_tall) {
            v.setRemoteAdapter(R.id.list, new Intent(context, ListService.class));
            skin.words(v, R.id.empty, p -> p.soft);
            v.setEmptyView(R.id.list, R.id.empty);
            v.setTextViewText(R.id.empty, f.loaded ? context.getString(R.string.no_news) : "");
            v.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(context, 1, new Intent(context, OpenActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0))); // each row adds its own address
        }
        // The day opens the news that names it.
        Intent open = f.url != null ? new Intent(context, OpenActivity.class).putExtra(OpenActivity.URL, f.url) : new Intent(context, MainActivity.class);
        v.setOnClickPendingIntent(R.id.head, PendingIntent.getActivity(context, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    /** 4 cells wide: the day over the headlines. The button stands in the title row, in the large one under the day. */
    private static void list(Context context, RemoteViews v, Skin skin, boolean large, float room, Forecast f, String age) {
        String label = f.label;
        float free = room - 38; // beside the arrow
        if (large) tibo(context, v, skin, 44, true, true, 15);
        else {
            boolean whole = wide(label, 13) + WHOLE <= free;
            free -= whole ? WHOLE : SHORT;
            if (wide(label, 13) > free) label = shorter(label);
            tibo(context, v, skin, 32, whole, true, 13);
        }
        String more = !age.isEmpty() ? age : f.last && f.at > 0 ? "пока последний" : label.contains("ChatGPT") ? "" : "ChatGPT";
        if (!more.isEmpty() && wide(label + " · " + more, 13) <= free) label += " · " + more;
        else if (!age.isEmpty()) label = age; // that the news is old matters more
        text(v, R.id.label, label);

        int size = hero(v, f.value, room * 0.55f, 34);
        boolean beside = f.hour == null || room >= 320;
        text(v, R.id.sub, f.hour == null ? f.sub : "");
        text(v, R.id.wait, !beside ? "" : fit(f.wait, 13, room - wide(f.value, size) - 14));
        see(v, R.id.usual, beside && f.usual);
        text(v, R.id.below, beside ? "" : f.wait + (f.usual ? wide(f.wait + " · обычное время", 13) <= room ? " · обычное время" : " · обычно" : "")); // the news names no hour
        skin.picture(v, R.id.refresh, p -> p.soft).words(v, R.id.below, p -> p.ink);
        v.setOnClickPendingIntent(R.id.refresh, WidgetProvider.refresh(context));
        if (!large) return;
        skin.words(v, R.id.past_label, p -> p.soft).words(v, R.id.past_value, p -> p.ink).picture(v, R.id.past_box, p -> p.box);
        see(v, R.id.past, f.before != null);
        text(v, R.id.past_label, room < 280 ? (f.beforeDone ? "Прошёл" : "Обещали") : f.beforeDone ? "Прошлый сброс прошёл" : "Прошлый был обещан");
        text(v, R.id.past_value, f.before == null ? "" : f.before);
    }

    /** Whether the words on a promised hour leave no room under them, while the button fits beside the hour. */
    private static boolean low(Context context, float room, int rows, Forecast f, String age) {
        float words = lines(context, 13) + lines(context, 28) + lines(context, 17) + lines(context, 15) + (age.isEmpty() ? 0 : lines(context, 13) + 4);
        return f.hour != null && !f.wait.isEmpty() && rows - words - 33 < 32 && 105 + 23 / scale(context) <= room;
    }

    /** 2 cells wide and hardly 2 high. */
    private static void low(Context context, RemoteViews v, Skin skin, float room, Forecast f, String age) {
        text(v, R.id.label, wide(f.label, 13) > room ? shorter(f.label) : f.label);
        hero(v, f.value, room, 28);
        size(v, R.id.hour, 17);
        see(v, R.id.usual, false);
        text(v, R.id.sub, "");
        text(v, R.id.wait, f.wait);
        skin.words(v, R.id.age, p -> p.soft);
        text(v, R.id.age, age);
        tibo(context, v, skin, 28, false, 105 + 40 / scale(context) <= room, 13);
    }

    /** 2 cells wide: the words one under the other. In the low one the button takes the room that is left, in the high one the headlines follow it. */
    private static void column(Context context, RemoteViews v, Skin skin, boolean high, float room, int rows, Forecast f, String age) {
        text(v, R.id.label, wide(f.label, 13) > room ? shorter(f.label) : f.label);
        int small = wide(f.wait, 15) <= room ? 15 : 13;
        String wait = fit(f.wait, small, room);
        size(v, R.id.wait, small);
        text(v, R.id.wait, wait);
        skin.words(v, R.id.age, p -> p.soft);
        text(v, R.id.age, age);

        boolean over = f.hour == null && f.at == 0 && !wait.isEmpty(), sub = f.hour == null && !(over && high); // a reset that is over can do without the word on its hour
        int size = hero(v, f.value, room, 34), hour = f.usual && room < 146 ? 17 : 20;
        float line = lines(context, 13), left = rows - 25 - line - (wait.isEmpty() ? 0 : lines(context, small)) - (age.isEmpty() ? 0 : line + 4); // for day, hour and button
        if (!high) {
            float need = lines(context, size) + (sub ? line + 4 : 0) + (f.hour != null ? lines(context, hour) + 8 : 0);
            if (over && left - need < 40) {
                sub = false;
                need -= line + 4;
            }
            if (left - need < 32) { // smaller type makes room for the button
                size = hero(v, f.value, room, 28);
                hour = 17;
                need = lines(context, size) + (sub ? line + 4 : 0) + (f.hour != null ? lines(context, hour) + 8 : 0);
            }
            left -= need;
        }
        boolean tight = false;
        String beside = "";
        if (!high && f.hour != null && left < 30) { // the wait moves beside the hour and gives its line to the button
            float gain = rows - 22 - line - lines(context, 28) - lines(context, 17) - (age.isEmpty() ? 0 : line + 4);
            tight = gain >= 30;
            if (tight) {
                left = gain;
                for (int type : new int[]{17, 15}) if (beside.isEmpty()) {
                    beside = beside(f.wait, room - wide(f.hour, type) - 24);
                    if (!beside.isEmpty()) hour = type;
                }
                text(v, R.id.wait, "");
                skin.words(v, R.id.usual, p -> p.ink);
            }
        }
        v.setTextViewText(R.id.usual, tight ? beside : context.getString(R.string.usual));
        see(v, R.id.usual, tight ? !beside.isEmpty() : f.usual && room >= 134);
        size(v, R.id.hour, hour);
        text(v, R.id.sub, sub ? f.sub : "");
        float button = high ? 36 : Math.min(Math.min(56, rows * 0.42f), left);
        see(v, R.id.tibo, button >= 30);
        tibo(context, v, skin, button, wide(context.getString(R.string.tibo), 13) + 16 <= room, room >= 118 || room < 90, room >= 118 ? 15 : 13);
    }

    private static float scale(Context context) {
        return context.getResources().getConfiguration().fontScale;
    }

    /** How high a line of this size is, in dp. New phones make large type grow less with the person's font size. */
    private static float lines(Context context, int size) {
        android.util.DisplayMetrics m = context.getResources().getDisplayMetrics();
        return LINE * TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, m) / m.density;
    }

    /** 2 cells wide and 1 high: little room for the hour, and for the button only once the reset is over or in a wide one. */
    private static void tiny(Context context, RemoteViews v, Skin skin, float room, float rows, Forecast f) {
        float words = f.hour == null ? Math.max(wide(f.label, 13), wide(f.value, 18)) : 130;
        boolean button = room - words >= 54;
        see(v, R.id.tibo, button);
        tibo(context, v, skin, 36, false, room - words >= 72, 13);
        if (button) room -= room - words >= 72 ? 72 : 54;
        text(v, R.id.label, wide(f.label, 13) > room ? shorter(f.label) : f.label);
        boolean line = room < 140 && f.hour != null; // no room for the plate: "30 дек., 03:00"
        if (line) {
            v.setTextViewText(R.id.value, f.value + ", " + f.hour.substring(2));
            hour(v, null);
        }
        size(v, R.id.value, line ? (room < 85 ? 11 : room < 110 ? 13 : 15) : room < 175 ? 18 : 20);
        size(v, R.id.hour, room < 175 ? 13 : 15);
        text(v, R.id.wait, rows < 48 ? "" : fit(f.wait, 13, room) + (f.usual && room >= 135 ? " · обычно" : ""));
    }

    /** 4 cells wide and 1 high: day, hour, and the button at the end, or under the hour where the row is narrow. */
    private static void flat(Context context, RemoteViews v, Skin skin, boolean side, float room, float height, Forecast f) {
        float beside = side ? 210 : 112; // hour and button
        text(v, R.id.label, wide(f.label, 13) > room - beside ? shorter(f.label) : f.label);
        hero(v, f.value, room - beside, 34);
        boolean button = side || height >= 76;
        text(v, R.id.sub, f.hour == null && (side || !button || f.wait.isEmpty() || height >= 110) ? f.sub : "");
        text(v, R.id.wait, side || !button || f.hour == null || height >= 104 ? fit(f.wait, 13, 104) : "");
        see(v, R.id.usual, f.usual && height >= (button && !side ? 128 : 100));
        see(v, R.id.tibo, button);
        boolean whole = !side && room >= 230 && (f.hour == null && wide(f.wait, 13) > 84 || scale(context) <= 1.1f);
        tibo(context, v, skin, side ? 40 : 32, whole, !whole, side ? 15 : 13);
    }

    /** The link to the posts of the one who says first that a reset comes. high in dp. */
    private static void tibo(Context context, RemoteViews v, Skin skin, float high, boolean whole, boolean arrow, int size) {
        v.setTextViewText(R.id.tibo_words, context.getString(whole ? R.string.tibo : R.string.tibo_short));
        size(v, R.id.tibo_words, size);
        see(v, R.id.tibo_icon, arrow);
        v.setInt(R.id.tibo_strut, "setHeight", Math.round(high * context.getResources().getDisplayMetrics().density));
        skin.words(v, R.id.tibo_words, p -> p.onAccent).picture(v, R.id.tibo_icon, p -> p.onAccent).picture(v, R.id.tibo_plate, p -> p.accent);
        v.setOnClickPendingIntent(R.id.tibo, PendingIntent.getActivity(context, 3, new Intent(context, OpenActivity.class).putExtra(OpenActivity.URL, OpenActivity.TIBO),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static void hour(RemoteViews v, String hour) {
        text(v, R.id.hour, hour == null ? "" : hour);
        see(v, R.id.plate, hour != null);
    }

    private static void text(RemoteViews v, int id, String text) {
        v.setTextViewText(id, text);
        see(v, id, !text.isEmpty());
    }

    private static void see(RemoteViews v, int id, boolean on) {
        v.setViewVisibility(id, on ? View.VISIBLE : View.GONE);
    }

    private static void size(RemoteViews v, int id, int sp) {
        v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp);
    }

    /** "Сброс обещан" is "Обещан" where the room is narrow. */
    private static String shorter(String label) {
        String word = label.replace("Сброс ", "").replace(" сброс", "");
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }

    /** The words on what comes next, shorter ones where the room is narrow. */
    private static String fit(String wait, int size, float room) {
        return wide(wait, size) <= room ? wait : wait.replace("новый не обещан", "нового нет").replace("пока последний", "последний");
    }

    /** "через 7,5 ч" beside the hour is "ещё 7,5 ч" or "7,5 ч", or nothing where even that is too wide. */
    private static String beside(String wait, float room) {
        for (String t : new String[]{wait, wait.replace("через", "ещё"), wait.replace("через ", "")}) if (wide(t, 13) <= room) return t;
        return "";
    }

    /** The largest size at which the day fits on one line. */
    private static int hero(RemoteViews v, String words, float room, int most) {
        int size = 20;
        for (int s : new int[]{24, 28, 34}) if (s <= most && wide(words, s) <= room) size = s;
        size(v, R.id.value, size);
        return size;
    }

    /** How wide the words are, about, in sp. */
    static float wide(String words, int size) {
        float ems = 0;
        for (char c : words.toCharArray()) ems += " .,:·|".indexOf(c) >= 0 ? 0.32f : "шщжмюыфШЩЖМЮЫФ".indexOf(c) >= 0 ? 0.82f : Character.isUpperCase(c) ? 0.7f : 0.59f;
        return ems * size;
    }
}

package app.chatgptreset;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** The news on file, so that the widget has something to show before and without a load. */
final class Store {
    private static final int FORMAT = 2; // of the items: version 1.0 knew less of each
    final SharedPreferences file;

    Store(Context context) {
        file = context.getSharedPreferences("news", Context.MODE_PRIVATE);
    }

    List<Item> items() {
        List<Item> items = new ArrayList<>();
        try {
            JSONArray list = new JSONArray(file.getString("items", "[]"));
            for (int i = 0; i < list.length(); i++) items.add(Item.fromJson(list.getJSONObject(i)));
        } catch (JSONException e) { // written by another version: the next load writes it anew
            items.clear();
        }
        return items;
    }

    /** Those for the eye. The others only help to find the date. */
    List<Item> shown() {
        List<Item> items = items();
        items.removeIf(n -> n.mute);
        return items;
    }

    boolean isOlderThan(long ms) {
        return Math.abs(System.currentTimeMillis() - loadedAt()) > ms || file.getInt("format", 1) != FORMAT;
    }

    long loadedAt() {
        return file.getLong("loadedAt", 0);
    }

    long linksAt() {
        return file.getLong("linksAt", 0);
    }

    boolean failed() {
        return file.getBoolean("failed", false);
    }

    void save(Newsroom.News news, long now) throws JSONException {
        JSONArray list = new JSONArray();
        for (Item n : news.items) list.put(n.toJson());
        file.edit().putString("items", list.toString()).putLong("loadedAt", now).putLong("linksAt", news.linksAt).putBoolean("failed", false).putInt("format", FORMAT).apply();
    }

    void fail() {
        file.edit().putBoolean("failed", true).putLong("failedAt", System.currentTimeMillis()).apply();
    }

    Forecast forecast(long now) {
        Forecast f = Forecast.of(items(), loadedAt() > 0, now, ZoneId.systemDefault());
        if (loadedAt() == 0 && failed()) {
            f.value = "Нет связи";
            f.sub = "попробую ещё раз";
        }
        return f;
    }

    /** Says how old the news is once several loads in a row have not worked, else nothing. */
    String age(long now) {
        ZoneId zone = ZoneId.systemDefault();
        long at = loadedAt();
        return at == 0 || now - at < 3 * NoteReader.HOUR ? "" : "данные на " + (now - at > 20 * NoteReader.HOUR ? Forecast.date(at, zone) : Forecast.clock(at, zone).substring(2));
    }
}

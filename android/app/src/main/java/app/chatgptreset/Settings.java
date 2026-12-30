package app.chatgptreset;

import android.content.Context;
import android.content.SharedPreferences;

/** What the person has chosen, and what the app has already told. */
final class Settings {
    final SharedPreferences file;

    Settings(Context context) {
        file = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    int ground() {
        return file.getInt("ground", Palette.GROUND);
    }

    int plate() {
        return file.getInt("plate", Palette.PLATE);
    }

    boolean wants(Alert alert) {
        return file.getBoolean(alert.key, true);
    }

    /** The code of the newest version that the repository names, or 0. */
    int newCode() {
        return file.getInt("newCode", 0);
    }

    String newName() {
        return file.getString("newName", "");
    }

    boolean isOld() {
        return newCode() > BuildConfig.VERSION_CODE;
    }

    Told told() {
        Told t = new Told();
        t.first = !file.contains("toldPromise");
        t.promise = file.getLong("toldPromise", 0);
        t.promisedAt = file.getLong("toldPromisedAt", 0);
        t.soon = file.getLong("toldSoon", 0);
        t.came = file.getLong("toldCame", 0);
        return t;
    }

    void save(Told t) {
        file.edit().putLong("toldPromise", t.promise).putLong("toldPromisedAt", t.promisedAt).putLong("toldSoon", t.soon).putLong("toldCame", t.came).apply();
    }
}

package app.chatgptreset;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

/** Looks twice a day if the repository has a newer version of the app. It only says so: the person downloads and installs it. */
final class Updates {
    static final String APK = "https://github.com/techetmails-alt/chatgptreset/raw/main/limit-reset.apk";
    private static final String VERSION = "https://raw.githubusercontent.com/techetmails-alt/chatgptreset/main/version.json";

    private Updates() { }

    static void check(Context context, Newsroom.Web web, long now) {
        Settings settings = new Settings(context);
        if (Math.abs(now - settings.file.getLong("versionAt", 0)) < 12 * NoteReader.HOUR) return;
        try {
            JSONObject o = new JSONObject(web.get(VERSION));
            int code = o.getInt("code");
            String name = o.getString("name");
            if (!name.matches("[0-9.]{1,12}")) return;
            boolean told = code <= settings.newCode();
            settings.file.edit().putLong("versionAt", now).putInt("newCode", code).putString("newName", name).apply();
            if (code > BuildConfig.VERSION_CODE && !told) Notifier.newVersion(context, name);
        } catch (Exception e) { // the next load tries again
            Log.w("LimitReset", "no word on versions: " + e);
        }
    }
}

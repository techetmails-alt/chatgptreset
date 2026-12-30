package app.chatgptreset;

import android.content.Context;
import android.os.Build;
import android.widget.RemoteViews;

import java.util.function.ToIntFunction;

/** Puts the colors of the person on the views of a widget. From Android 12 on they follow the dark mode at once, before it with the next redraw. */
final class Skin {
    private final Palette day, night;
    private final boolean dark;

    Skin(Context context) {
        Settings s = new Settings(context);
        day = Palette.of(s.ground(), s.plate(), false);
        night = Palette.of(s.ground(), s.plate(), true);
        dark = Palette.isNight(context);
    }

    Skin words(RemoteViews v, int id, ToIntFunction<Palette> color) {
        return set(v, id, "setTextColor", color);
    }

    /** The picture is one flat form, and takes the color as a whole. */
    Skin picture(RemoteViews v, int id, ToIntFunction<Palette> color) {
        return set(v, id, "setColorFilter", color);
    }

    private Skin set(RemoteViews v, int id, String method, ToIntFunction<Palette> color) {
        if (Build.VERSION.SDK_INT >= 31) v.setColorInt(id, method, color.applyAsInt(day), color.applyAsInt(night));
        else v.setInt(id, method, color.applyAsInt(dark ? night : day));
        return this;
    }
}

package app.chatgptreset;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.widget.TextView;

/** Puts the colors of the person on a page of the app. The tag of a view names its color. */
final class Painter {
    private Painter() { }

    static void page(Activity page, Palette p) {
        page.findViewById(R.id.page).setBackgroundColor(p.ground);
        tree(page.findViewById(R.id.page), p);
        View window = page.getWindow().getDecorView();
        window.setBackgroundColor(p.ground);
        if (Build.VERSION.SDK_INT >= 30) {
            int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            window.getWindowInsetsController().setSystemBarsAppearance(p.isLight() ? bars : 0, bars);
        } else window.setSystemUiVisibility(p.isLight() ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        if (Build.VERSION.SDK_INT < 35) { // from Android 15 on the bars show the page itself
            page.getWindow().setStatusBarColor(p.ground);
            page.getWindow().setNavigationBarColor(p.ground);
        }
    }

    static void tree(View v, Palette p) {
        if (v.getTag() instanceof String) switch ((String) v.getTag()) {
            case "ink":
                ((TextView) v).setTextColor(p.ink);
                break;
            case "soft":
                ((TextView) v).setTextColor(p.soft);
                break;
            case "box":
                plate(v, p.box, p.ink);
                break;
            case "accent":
                plate(v, p.accent, p.onAccent);
                break;
            default:
        }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) tree(((ViewGroup) v).getChildAt(i), p);
    }

    static void plate(View v, int color, int ink) {
        v.setBackgroundTintList(ColorStateList.valueOf(color));
        if (v instanceof TextView) ((TextView) v).setTextColor(ink);
    }
}

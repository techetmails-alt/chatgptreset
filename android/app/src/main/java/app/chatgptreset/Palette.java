package app.chatgptreset;

import android.content.Context;
import android.content.res.Configuration;

/**
 * The colors of the widget and the app. The person picks two, the ground and the plates on it.
 * The ink, the soft ink and the box follow from the ground, so that all stays readable on any of them.
 */
final class Palette {
    static final int GROUND = 0xFF910015, PLATE = 0xFF00067E; // dark red with dark blue
    private static final int GROUND_AT_NIGHT = 0xFF64040C;
    private static final double[] BLACK = {0, 0, 0}, WHITE = {255, 255, 255}, COAL = {17, 18, 22};

    final int ground, ink, soft, box, accent, onAccent;

    private interface Test {
        boolean ok(double[] c);
    }

    private Palette(double[] ground, double[] plate) {
        double[] ink = inkOn(ground), away = ink == WHITE ? BLACK : WHITE, near = ink == WHITE ? WHITE : BLACK;
        // The box goes away from the ink where it can.
        double[] dark = step(ground, away, 0.19, c -> contrast(c, ground) >= 1.16);
        double[] box = contrast(dark, ground) >= 1.16 ? dark : step(ground, near, 0.06, c -> contrast(c, ground) >= 1.16);
        double[] accent = contrast(plate, ground) >= 1.15 ? plate : step(plate, near, 0.1, c -> contrast(c, ground) >= 1.3);
        this.ground = color(ground);
        this.ink = color(ink);
        this.soft = color(step(ground, ink, 0.78, c -> contrast(c, ground) >= 4.5 && contrast(c, box) >= 4.5));
        this.box = color(box);
        this.accent = color(accent);
        this.onAccent = color(inkOn(accent));
    }

    static Palette of(int ground, int plate, boolean night) {
        return new Palette(!night ? parts(ground) : ground == GROUND ? parts(GROUND_AT_NIGHT) : night(parts(ground)), parts(plate));
    }

    /** That of the person, for the look that the phone has now. */
    static Palette of(Context context) {
        Settings s = new Settings(context);
        return of(s.ground(), s.plate(), isNight(context));
    }

    static boolean isNight(Context context) {
        return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    boolean isLight() {
        return ink != 0xFFFFFFFF;
    }

    /** The same hue, deep enough for a dark room. */
    private static double[] night(double[] c) {
        double part = 0.32;
        double[] to = blend(c, BLACK, part);
        while (light(to) > 0.05) to = blend(c, BLACK, part += 0.04);
        return to;
    }

    private static double[] step(double[] from, double[] to, double part, Test test) {
        double[] c = blend(from, to, part);
        while (!test.ok(c) && part < 1) c = blend(from, to, part += 0.04);
        return c;
    }

    private static double[] inkOn(double[] c) {
        for (double[] ink : new double[][]{WHITE, COAL, BLACK}) if (contrast(c, ink) >= 4.5) return ink;
        return WHITE;
    }

    private static double[] blend(double[] a, double[] b, double part) {
        return new double[]{a[0] + (b[0] - a[0]) * part, a[1] + (b[1] - a[1]) * part, a[2] + (b[2] - a[2]) * part};
    }

    /** How light a color looks, by the rule of the web's guide on contrast. */
    private static double light(double[] c) {
        double[] x = new double[3];
        for (int i = 0; i < 3; i++) x[i] = c[i] / 255 <= 0.04045 ? c[i] / 255 / 12.92 : Math.pow((c[i] / 255 + 0.055) / 1.055, 2.4);
        return 0.2126 * x[0] + 0.7152 * x[1] + 0.0722 * x[2];
    }

    private static double contrast(double[] a, double[] b) {
        double x = light(a), y = light(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    static double contrast(int a, int b) {
        return contrast(parts(a), parts(b));
    }

    private static double[] parts(int c) {
        return new double[]{c >> 16 & 255, c >> 8 & 255, c & 255};
    }

    private static int color(double[] c) {
        int all = 255;
        for (double x : c) all = all << 8 | (int) Math.round(Math.min(255, Math.max(0, x)));
        return all;
    }
}

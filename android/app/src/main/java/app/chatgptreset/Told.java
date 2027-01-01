package app.chatgptreset;

import java.util.EnumSet;

/** Remembers which resets the person has been told of, so that each of them is told once. */
final class Told {
    private static final long HOUR = NoteReader.HOUR;
    static final long AHEAD = HOUR;

    boolean first;      // nothing has been told yet: the news on file is no news
    long promise, soon, came;   // the reset of the last message of each kind
    long promisedAt;    // when the last promise was told

    /** What to tell now. Notes on the same reset can differ by some hours. */
    EnumSet<Alert> next(Forecast f, long now) {
        EnumSet<Alert> all = EnumSet.noneOf(Alert.class);
        if (f.cameAt > 0 && now - f.cameAt < 48 * HOUR && f.cameAt - came > 18 * HOUR) {
            came = f.cameAt;
            all.add(Alert.CAME);
        }
        if (f.promised && (f.at > 0 ? Math.abs(f.at - promise) > 12 * HOUR : now - promisedAt > 24 * HOUR)) {
            if (f.at > 0) promise = f.at;
            promisedAt = now;
            all.add(Alert.PROMISED);
        }
        long left = f.at - now;
        if (f.promised && f.hour != null && left > 0 && left <= AHEAD + 5 * 60000 && Math.abs(f.at - soon) > 12 * HOUR) {
            soon = f.at;
            if (!all.contains(Alert.PROMISED)) all.add(Alert.SOON); // else that message has just said it
        }
        if (first) all.clear();
        first = false;
        return all;
    }
}

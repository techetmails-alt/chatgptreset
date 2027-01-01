package app.chatgptreset;

import app.chatgptreset.Item.Event;
import app.chatgptreset.Item.Event.Kind;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** What the widget says: the promised reset, else, as a guess, the next one while they are daily, else the last one. */
final class Forecast {
    private static final long HOUR = NoteReader.HOUR, DAY = NoteReader.DAY, HALF = HOUR / 2;
    private static final String[] MONTHS = {"янв.", "февр.", "мар.", "апр.", "мая", "июн.", "июл.", "авг.", "сент.", "окт.", "нояб.", "дек."};

    String label, value;
    String hour;            // "≈ 03:00", or null if no news names one
    String sub = "";        // what stands there with no hour
    String wait = "";       // "через 13,5 ч"
    boolean usual;          // the hour is that of the resets before, not one that the news names
    String before;          // the reset before it, or null
    boolean beforeDone;
    String url, headline = ""; // the news that names it
    long at;                // when it comes, or 0
    boolean promised;       // the news names it, so it is more than what daily resets let expect
    boolean last;           // the news calls it the last one for now
    long cameAt;            // the last reset that has come by the news, or 0, and that news
    String cameUrl, cameHeadline;
    boolean loaded;         // some news has come since the install

    /** A reset that one or more notes name, with its place in time. */
    private static final class Reset {
        Item item, proof; // proof: the note that says that it has come
        Event event;
        long at, end;
        boolean exact, usual, done;
    }

    static Forecast of(List<Item> items, boolean loaded, long now, ZoneId zone) {
        List<Item> news = new ArrayList<>();
        for (Item n : items) if (n.reset && n.at <= now) news.add(n);

        long usual = -1, latest = Long.MIN_VALUE;
        for (Item n : news) for (Event e : n.events)
            if (e.kind == Kind.TIMED && now - e.day < 14 * DAY && e.day + e.clock > latest) {
                latest = e.day + e.clock;
                usual = e.clock;
            }

        List<Reset> resets = resetsOf(news, usual, now);
        Reset last = null, next = null;
        for (Reset r : resets) {
            if (r.end <= now) last = r;
            else if (next == null) next = r;
        }
        Item daily = null, end = null;
        for (Item n : news) {
            if (daily == null && n.daily && now - n.at < 3 * DAY) daily = n;
            if (end == null && n.last && now - n.at < 14 * DAY) end = n;
        }

        Forecast f = new Forecast();
        f.loaded = loaded;
        for (Reset r : resets) if (r.done && r.end <= now) {
            f.cameAt = r.at;
            f.cameUrl = r.proof.url;
            f.cameHeadline = r.proof.title;
        }
        if (next != null) {
            f.promised = true;
            f.last = isLast(next, end);
            return f.coming("Сброс обещан", next, last, now, zone);
        }
        if (daily != null && usual >= 0) {
            boolean over = false;
            for (Item n : news) over |= (n.open || n.last) && n.at >= daily.at;
            if (!over) {
                Reset r = new Reset();
                r.item = daily;
                r.at = NoteReader.moscowDay(now) + usual;
                if (r.at <= now) r.at += DAY;
                r.end = r.at;
                r.exact = r.usual = true;
                return f.coming("Возможен сброс", r, last, now, zone);
            }
        }
        Item fresh = null;
        for (Item n : news) if (fresh == null && (n.soon || n.done)) fresh = n;
        if (fresh != null && !fresh.done && now - fresh.at < 2 * DAY && (last == null || fresh.at > last.end + (NoteReader.looksAhead(fresh) ? 0 : 12 * HOUR)) && fresh.events.isEmpty()
                && !fresh.open && !fresh.last) {
            f.promised = true;
            f.label = "Сброс обещан";
            f.value = fresh.daily ? "Ежедневно" : "Скоро";
            f.sub = "час не назван";
            f.url = fresh.url;
            f.headline = fresh.title;
            f.setBefore(last, zone);
        } else if (last != null) {
            f.label = last.done ? "Сброс прошёл" : "Был обещан";
            f.value = date(last.at, zone);
            f.hour = last.exact && !last.usual ? clock(last.at, zone) : null;
            f.sub = "час не назван";
            f.last = isLast(last, end);
            f.wait = f.last ? "пока последний" : "новый не обещан";
            f.url = last.item.url;
            f.headline = last.item.title;
        } else {
            f.label = "Сброс ChatGPT";
            f.value = loaded ? "Не обещан" : "Загрузка";
            f.sub = loaded ? "за 30 дней" : "новостей";
            for (Item n : items) if (f.url == null && !n.mute) f.url = n.url;
        }
        return f;
    }

    /** "The last one for now" holds until a later reset comes up. */
    private static boolean isLast(Reset r, Item end) {
        return end != null && r.at - end.at < 36 * HOUR;
    }

    private Forecast coming(String label, Reset r, Reset last, long now, ZoneId zone) {
        long left = day(r.at, zone).toEpochDay() - day(now, zone).toEpochDay();
        this.label = label;
        value = date(r.at, zone);
        hour = r.exact ? clock(r.at, zone) : null;
        usual = r.usual;
        sub = "час не назван";
        wait = r.exact ? waitOf(r.at - now) : left <= 0 ? "сегодня" : left == 1 ? "завтра" : "через " + days(left);
        url = r.item.url;
        headline = r.item.title;
        at = r.end;
        setBefore(last, zone);
        return this;
    }

    private void setBefore(Reset last, ZoneId zone) {
        if (last == null) return;
        // The usual hour is a guess for what comes, no fact on what was.
        before = date(last.at, zone) + (last.exact && !last.usual ? ", " + clock(last.at, zone).substring(2) : "");
        beforeDone = last.done;
    }

    /** News on the same reset, less than 12 hours apart, is 1 reset. The most exact note names it, any of them can say that it has come. */
    private static List<Reset> resetsOf(List<Item> news, long usual, long now) {
        List<Reset> named = new ArrayList<>(), all = new ArrayList<>();
        for (Item n : news) for (Event e : n.events) named.add(place(n, e, usual));
        named.sort(Comparator.comparingLong(r -> r.at));
        for (int i = 0; i < named.size(); ) {
            int from = i;
            Item proof = null;
            for (; i < named.size() && named.get(i).at - named.get(from).at < 12 * HOUR; i++) if (named.get(i).event.done) proof = better(proof, named.get(i).item);
            List<Reset> same = new ArrayList<>(named.subList(from, i));
            same.sort(Comparator.<Reset>comparingInt(r -> r.event.kind.ordinal()).thenComparing(r -> r.item.en).thenComparing(r -> !r.item.direct)
                    .thenComparing(r -> -r.event.written));
            Reset it = same.get(0);
            for (Reset r : same) if (it.item.en && !r.item.en) it.item = r.item; // a tap opens a Russian note where there is one
            it.done = proof != null;
            it.proof = proof;
            all.add(it);
        }
        for (Item n : news) if (n.by > 0 || n.done) {
            long by = n.by > 0 ? n.by : n.at;
            if (by > now) continue;
            Reset it = null;
            for (Reset r : all) if (r.at <= by + HOUR && by - r.at < 36 * HOUR && (it == null || r.at > it.at)) it = r;
            if (it == null) {
                it = new Reset();
                it.item = n;
                it.at = it.end = by;
                all.add(it);
            }
            it.done = true;
            it.proof = better(it.proof, n);
        }
        all.sort(Comparator.comparingLong(r -> r.end));
        return all;
    }

    /** Of two notes the Russian one, then the one whose headline says it. */
    private static Item better(Item a, Item b) {
        return a == null || a.en && !b.en || a.en == b.en && !a.done && b.done ? b : a;
    }

    /**
     * With no hour in the news the usual one stands in. A day by the clock of the US ends at 11:00 in Moscow.
     * So does a bare date whose usual hour had passed when it was written.
     */
    private static Reset place(Item n, Event e, long usual) {
        Reset r = new Reset();
        r.item = n;
        r.event = e;
        if (e.kind == Kind.TIMED) {
            r.at = r.end = e.day + e.clock;
            r.exact = true;
        } else if (usual < 0) {
            r.at = e.day + (e.kind == Kind.NIGHT ? 3 : e.kind == Kind.US ? 15 : 12) * HOUR;
            r.end = e.day + (e.kind == Kind.NIGHT ? 9 : e.kind == Kind.US ? 35 : 24) * HOUR;
        } else {
            r.at = e.day + usual;
            if (e.kind == Kind.US && usual < 11 * HOUR) r.at += DAY;
            if (e.kind == Kind.NIGHT && usual >= 12 * HOUR) r.at -= DAY;
            if (e.kind == Kind.DATE && !e.done && r.at <= e.written) r.at += DAY;
            r.end = r.at;
            r.exact = r.usual = true;
        }
        return r;
    }

    /** The next moment at which the words change: a half hour less, the reset itself, or a new day. */
    long nextTick(long now, ZoneId zone) {
        long tick = day(now, zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + 1000;
        if (at + 1000 > now) tick = Math.min(tick, at + 1000);
        if (hour != null && at > now) {
            long k = Math.floorDiv(at - now + 1000 - HALF / 2 - 1, HALF); // the last half hour whose start is still to come
            if (k >= 0) tick = Math.min(tick, at - k * HALF - HALF / 2 + 1000);
        }
        return tick;
    }

    static String waitOf(long ms) {
        if (ms < HALF / 2) return "вот-вот";
        if (ms < 3 * HALF / 2) return "через 30 мин";
        if (ms < 5 * HALF / 2) return "через час";
        if (ms >= 36 * HOUR) return "через " + days(Math.round((double) ms / DAY));
        long halves = Math.round((double) ms / HALF);
        return "через " + halves / 2 + (halves % 2 == 1 ? ",5" : "") + " ч";
    }

    private static String days(long n) {
        return n + " " + (n % 10 == 1 && n % 100 != 11 ? "день" : n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 12 || n % 100 > 14) ? "дня" : "дней");
    }

    private static LocalDate day(long at, ZoneId zone) {
        return Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
    }

    static String date(long at, ZoneId zone) {
        LocalDate d = day(at, zone);
        return d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1];
    }

    static String clock(long at, ZoneId zone) {
        ZonedDateTime t = Instant.ofEpochMilli(at).atZone(zone);
        return String.format(Locale.ROOT, "≈ %02d:%02d", t.getHour(), t.getMinute());
    }
}

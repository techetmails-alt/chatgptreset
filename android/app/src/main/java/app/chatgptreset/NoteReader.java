package app.chatgptreset;

import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static java.util.regex.Pattern.UNICODE_CASE;

import app.chatgptreset.Item.Event;
import app.chatgptreset.Item.Event.Kind;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the resets in the words of a note: "28 декабря в 03:00 мск", "29 декабря в три часа ночи",
 * "ночью с 29 на 30 число", "29 декабря по времени США". Hours in Russian news are Moscow time (UTC+3).
 */
final class NoteReader {
    static final long HOUR = 3600000L, DAY = 24 * HOUR, MSK = 3 * HOUR;

    private static final List<String> MONTHS = Arrays.asList("января", "февраля", "марта", "апреля", "мая", "июня",
            "июля", "августа", "сентября", "октября", "ноября", "декабря");
    private static final String NAME = String.join("|", MONTHS);
    private static final String[] HOUR_STEMS = {"двенадцат", "одиннадцат", "десят", "девят", "вос", "сем", "шест", "пят", "четыр", "тр", "дв"};

    static final Pattern DONE = re("сбросила|обнулила|восстановила|обнуляет|обнуляют");
    private static final Pattern CAME = re("состоял|случил|заверш|прош[её]л|сбросила|обнулила|восстановила|о восстановлении|восстановлен");
    private static final Pattern DAILY = re("ежедневн|кажд(ый|ые) (день|сутки)");
    private static final Pattern ON = re("сброс|сбрас|ресет|обнул|восстан|лимит|квот|обновлени|раскат|произойд|состоя");
    private static final Pattern STAMP = re("^(обновлено|опубликовано)");
    private static final Pattern EARLIER = re("предыдущ|перв|втор|трет");
    private static final Pattern DATE = re("(?<![0-9])([0-9]{1,2})\\s+(" + NAME + ")");
    private static final Pattern CLOCK = re("(?<![0-9:])([01]?[0-9]|2[0-3]):([0-5][0-9])(?![0-9])|(?<![а-яё])полу?ноч[ьи]"
            + "|(?<![а-яё0-9])(?:([0-9]{1,2}|[а-яё]+)\\s+)?час[а-яё]*\\s+(ночи|утра|дня|вечера)");
    private static final Pattern NIGHT = re("ноч[а-яё]*[^.;]{0,30}?(?:с\\s+[0-9]{1,2}(?:\\s+[а-яё]+)?\\s+)?(?<![а-яё])на\\s+([0-9]{1,2})\\s+(" + NAME + "|числ)"
            + "|утр[а-яё]*\\s+([0-9]{1,2})\\s+(" + NAME + ")");
    private static final Pattern PACIFIC = Pattern.compile("[Тт]ихоокеан|\\bP[SD]?T\\b"), MOSCOW = re("мск|моск");
    private static final Pattern BY_US = re("^[^.;]{0,20}(времени США|американск|тихоокеан)");
    private static final Pattern OPEN_A = re("сброс|ресет"), OPEN_B = re("неизвестн|не планиру"), OPEN_NOT = re("врем|час");

    private NoteReader() { }

    static Pattern re(String words) {
        return Pattern.compile(words, CASE_INSENSITIVE | UNICODE_CASE);
    }

    static boolean saysDaily(String text) {
        return DAILY.matcher(text).find();
    }

    /** "Whether there will be another one is not known." */
    static boolean saysOpen(String text) {
        for (String s : sentences(text))
            if (OPEN_A.matcher(s).find() && OPEN_B.matcher(s).find() && !OPEN_NOT.matcher(s).find()) return true;
        return false;
    }

    /** All resets of a note: from its text, or from the headline if the text names none. */
    static List<Event> read(Item n) {
        long written = n.changed > 0 ? n.changed : n.at;
        List<String> lines = sentences(n.text);
        List<Event> found = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String s = lines.get(i), after = i + 1 < lines.size() ? lines.get(i + 1) : "";
            if (!ON.matcher(s).find()) continue;
            boolean came = CAME.matcher(s).find() || (CAME.matcher(after).find() && !EARLIER.matcher(after).find());
            for (Event e : inSentence(s, written, false)) {
                e.done = came && e.day + Math.max(e.clock, 0) <= written;
                found.add(e);
            }
        }
        if (found.isEmpty()) for (Event e : inSentence(n.title, n.at, true)) {
            e.done = DONE.matcher(n.title).find() && e.day + Math.max(e.clock, 0) <= n.at;
            found.add(e);
        }
        if (found.size() > 6) found = new ArrayList<>(found.subList(0, 6));
        for (Event e : found) e.written = written;
        return found;
    }

    private static List<String> sentences(String text) {
        List<String> all = new ArrayList<>();
        for (String s : text.split("(?<=[.!?])\\s+")) if (!s.isEmpty() && !STAMP.matcher(s).find()) all.add(s);
        return all;
    }

    private static final class Day {
        int from, to;
        long at;
        boolean used;

        int gap(int start, int end) {
            return Math.max(from - end, start - to);
        }
    }

    private static List<Event> inSentence(String s, long written, boolean title) {
        List<Event> found = new ArrayList<>();
        List<Day> days = new ArrayList<>();
        for (Matcher m = DATE.matcher(s); m.find(); ) {
            Day x = new Day();
            x.from = m.start();
            x.to = m.end();
            x.at = nearest(Integer.parseInt(m.group(1)), monthOf(m.group(2)), written);
            days.add(x);
        }
        for (Matcher m = CLOCK.matcher(s); m.find(); ) {
            int start = m.start(), end = m.end();
            Day day = null;
            for (Day x : days) if (x.gap(start, end) <= 32 && (day == null || x.gap(start, end) < day.gap(start, end))) day = x;
            String after = s.substring(end, Math.min(s.length(), end + 35)).split("[,;.]", 2)[0];
            long clock = clockOf(m), at;
            if (PACIFIC.matcher(after).find() && !MOSCOW.matcher(after).find()) { // the hour of California
                int month = utc(written).getMonthValue();
                clock += (month > 3 && month < 11 ? 10 : 11) * HOUR;
            }
            if (day != null) {
                day.used = true;
                at = day.at;
            } else {
                if (!title) continue;
                at = moscowDay(written);
                if (at + clock <= written) at += DAY;
            }
            found.add(new Event(at + clock / DAY * DAY, clock % DAY, Kind.TIMED));
        }
        for (Matcher m = NIGHT.matcher(s); m.find(); ) {
            boolean night = m.group(1) != null;
            long at = nearest(Integer.parseInt(m.group(night ? 1 : 3)), monthOf(m.group(night ? 2 : 4)), written);
            for (Day x : days) if (x.at == at) x.used = true;
            found.add(new Event(at, -1, Kind.NIGHT));
        }
        for (Day x : days) if (!x.used) {
            if (BY_US.matcher(s.substring(x.to)).find()) found.add(new Event(x.at, -1, Kind.US));
            else if (title) found.add(new Event(x.at, -1, Kind.DATE));
        }
        return found;
    }

    private static long clockOf(Matcher m) {
        if (m.group(1) != null) return Integer.parseInt(m.group(1)) * HOUR + Integer.parseInt(m.group(2)) * 60000L;
        if (m.group(4) == null) return 0; // midnight
        String word = m.group(3) == null ? "" : m.group(3).toLowerCase(Locale.ROOT), part = m.group(4).toLowerCase(Locale.ROOT);
        int h = 1;
        if (word.matches("[0-9]+")) h = Integer.parseInt(word);
        else for (int i = 0; i < HOUR_STEMS.length; i++) if (word.startsWith(HOUR_STEMS[i])) {
            h = 12 - i;
            break;
        }
        if (part.equals("дня") || part.equals("вечера")) h = h % 12 + 12;
        else if (part.equals("ночи")) h = h % 12;
        return h * HOUR;
    }

    private static int monthOf(String word) {
        return MONTHS.indexOf(word.toLowerCase(Locale.ROOT));
    }

    private static LocalDateTime utc(long at) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneOffset.UTC);
    }

    /** The midnight in Moscow that begins the day of this moment. */
    static long moscowDay(long at) {
        return Math.floorDiv(at + MSK, DAY) * DAY - MSK;
    }

    /** The day of the month nearest to a moment. month: 0 to 11, or -1 if the note names none. */
    private static long nearest(int day, int month, long near) {
        LocalDate now = utc(near + MSK).toLocalDate(), base = month >= 0 ? LocalDate.of(now.getYear(), month + 1, 1) : now.withDayOfMonth(1);
        List<Long> all = new ArrayList<>();
        for (int i = -1; i <= 1; i++)
            all.add((month >= 0 ? base.plusYears(i) : base.plusMonths(i)).plusDays(day - 1).toEpochDay() * DAY - MSK);
        all.sort(Comparator.comparingLong(x -> Math.abs(x - near)));
        return all.get(0);
    }
}

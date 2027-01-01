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

    private static final Pattern RUSSIAN = re("[а-яё]"), RESET = re("сброс|сбрас|обнул|восстанов|reset");
    private static final Pattern DONE = re("сбросил[аи]|обнулил[аи]|восстановил[аи]|обнуляет|обнуляют|сброшены|обнулены");
    private static final Pattern LAST = re("пока последн|последн[а-яё]+ (на|в) (ближайш|эт|праздн|год)|(станет|будет|стал|назвал[аи]?) ([а-яё]+ ){0,3}последним|больше сбросов (не|пока)");
    private static final Pattern CAME = re("(?<!не )(состоял|случил|заверш|прош[её]л|сбросила|обнулила|восстановила|о восстановлении|восстановлен)");
    private static final Pattern DAILY = re("ежедневн|кажд(ый|ые) (день|сутки)"); // the next one: "после пяти ежедневных сбросов"
    private static final Pattern NO_MORE = re("(после|заверш|законч|прекра|останов)[^.]{0,40}ежедневн|ежедневн[^.]{0,40}(заверш|законч|прекра|останов|больше не)");
    private static final Pattern STARTED = re("(запустил|пров[её]л|начал)[аи]?\\s[^.]*(сброс|сбрас|ресет)"), STAMPED = re("^обновлено\\s+([0-9]{1,2})\\s+(" + NAME + ")[^0-9]{1,12}([0-9]{1,2}):([0-9]{2})");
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

    // English headlines: "by 7 P.M. ET on Dec. 26", "before December 12, 12:00 UTC+8", "tomorrow", "the last for now".
    private static final List<String> EN_MONTHS = Arrays.asList("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec");
    private static final String EN_NAME = String.join("|", EN_MONTHS);
    private static final Pattern EN_RESET = re("\\bresets?\\b"), WHO = re("\\b(chatgpt|codex|openai|gpt|tibo|(th)?sottiaux)\\b"), TOMORROW = re("\\btomorrow\\b"), EN_DAILY = re("\\b(daily|every day|each day)\\b");
    private static final Pattern GUIDE = re("\\b(how|why|when do|what|guide|explained|settings|math|pricing|password)\\b|\\?");
    private static final Pattern EN_DATE = re("(?<!\\w)(by |before |until )?(?:(" + EN_NAME + ")[a-z]*\\.?\\s+(\\d{1,2})(?![\\d:])|(\\d{1,2})\\s+(" + EN_NAME + ")[a-z]*(?!\\w))");
    private static final Pattern PLAN = re("\\b(to|will|may|might|could)\\s+(\\w+\\s+){0,2}reset\\b|\\b(plan|schedule|announce|promise|tease|prepare|confirm)(s|d|ed)?\\b.*\\bresets?\\b"
            + "|\\bresets?\\b.*\\b(coming|tomorrow|soon|scheduled|planned|(by|before)\\s+(\\d|" + EN_NAME + "))|\\b(another|new|second|third|fourth|fifth|next)\\s+(\\w+\\s+){0,2}reset\\b");
    private static final Pattern EN_CAME = re("\\b(have|has|had|were|was|been|are)\\s+(just\\s+|now\\s+)?reset\\b|\\bopenai(\\s+(codex|team|lead))*\\s+(just\\s+|again\\s+|quietly\\s+)?resets?\\b|\\b(limits?|quotas?)\\s+(just\\s+)?reset\\b");
    private static final Pattern EN_NO_MORE = re("\\b(after|following|ends?|ended|stops?|last|final|two|three|four|five|six|seven|\\d+)\\s+(\\w+\\s+){0,3}daily\\b"); // "after five daily rounds"
    private static final Pattern EN_AHEAD = re("\\b(will|may|might|could|plans?|coming|soon|tomorrow|another|next|new(?! year)|again|teases?|promises?|to\\s+(\\w+\\s+){0,2}reset)\\b");
    private static final Pattern EN_LAST = re("\\b(last|final)\\s+(one\\s+|reset\\s+)?(for now|of the (year|holidays?|season))\\b|\\b(the|its)\\s+(last|final)\\s+(holiday\\s+|usage\\s+|limits?\\s+)?(one|reset)\\b|\\bno (more|further) resets\\b");
    private static final Pattern EN_CLOCK = re("(?<![\\d:])(\\d{1,2})(?::(\\d{2}))?\\s*(?:([ap])\\.?m\\.?)?\\s*\\(?(UTC|GMT|E[SD]?T|Eastern|P[SD]?T|Pacific|C[SD]T|CET|Beijing|MSK|Moscow)\\b([+-]\\d{1,2})?");

    private NoteReader() { }

    /** Fills in what a note says on resets, by its language. */
    static void fill(Item n) {
        n.events = new ArrayList<>();
        n.en = !RUSSIAN.matcher(n.title).find();
        if (n.en) {
            fillEnglish(n);
            return;
        }
        n.reset = RESET.matcher(n.title).find();
        if (!n.reset) return;
        String said = n.title + " " + n.text;
        n.done = DONE.matcher(n.title).find();
        n.soon = !n.done;
        n.last = LAST.matcher(said).find();
        n.daily = DAILY.matcher(said).find() && !NO_MORE.matcher(said).find();
        n.by = cameBy(n);
        n.open = saysOpen(n.text);
        n.events = read(n);
    }

    /** Whether an English headline says no more than that a reset is announced: soon after a reset it tells of that one. */
    static boolean looksAhead(Item n) {
        return !n.en || EN_AHEAD.matcher(n.title).find();
    }

    /**
     * "Обновлено 1 января в 07:18. В 04:10 Тибо подтвердил, что сброс состоялся": by the hour of the update a reset had come,
     * though the note names no date for it.
     */
    private static long cameBy(Item n) {
        long written = n.changed > 0 ? n.changed : n.at, by = 0;
        String[] lines = n.text.split("(?<=[.!?])\\s+");
        for (int i = 0; i + 1 < lines.length; i++) {
            Matcher m = STAMPED.matcher(lines[i]);
            String said = lines[i + 1];
            if (m.find() && ON.matcher(said).find() && (CAME.matcher(said).find() || STARTED.matcher(said).find()) && inSentence(said, written, false).isEmpty())
                by = Math.max(by, nearest(Integer.parseInt(m.group(1)), monthOf(m.group(2)), written) + Integer.parseInt(m.group(3)) * HOUR + Integer.parseInt(m.group(4)) * 60000L);
        }
        return by;
    }

    private static void fillEnglish(Item n) {
        boolean ours = false, plan = false, came = false;
        if (!GUIDE.matcher(n.title).find()) for (String part : n.title.split("[;:,]\\s+")) {
            if (!EN_RESET.matcher(part).find()) continue;
            boolean planned = PLAN.matcher(part).find();
            ours |= WHO.matcher(part).find();
            plan |= planned;
            came |= !planned && EN_CAME.matcher(part).find();
        }
        Event event = ours ? englishEvent(n) : null;
        n.done = ours && came && !(event != null && !plan && event.day > n.at);
        n.last = ours && EN_LAST.matcher(n.title).find();
        n.soon = ours && (plan || event != null && !n.done);
        n.daily = n.soon && plan && EN_DAILY.matcher(n.title).find() && !EN_NO_MORE.matcher(n.title).find();
        n.reset = n.soon || n.done || n.last;
        if (event == null || !n.soon) return;
        event.written = n.at;
        n.events.add(event);
    }

    private static Event englishEvent(Item n) {
        Matcher date = EN_DATE.matcher(n.title), c = EN_CLOCK.matcher(n.title);
        long today = Math.floorDiv(n.at - 8 * HOUR, DAY) * DAY - MSK; // the day in California
        Long day = null;
        boolean dated = date.find();
        if (dated) {
            boolean first = date.group(2) != null; // "Dec. 26", else "26 Dec"
            day = nearest(Integer.parseInt(date.group(first ? 3 : 4)), EN_MONTHS.indexOf(date.group(first ? 2 : 5).toLowerCase(Locale.ROOT)), n.at);
        } else if (TOMORROW.matcher(n.title).find()) day = today + DAY;
        if (c.find() && Integer.parseInt(c.group(1)) < 24) {
            int hour = Integer.parseInt(c.group(1)), month = utc(n.at).getMonthValue();
            if (c.group(3) != null) hour = hour % 12 + (c.group(3).equalsIgnoreCase("p") ? 12 : 0);
            long clock = (hour - offset(c.group(4).toLowerCase(Locale.ROOT), month > 3 && month < 11) - (c.group(5) == null ? 0 : Integer.parseInt(c.group(5)))) * HOUR
                    + (c.group(2) == null ? 0 : Integer.parseInt(c.group(2))) * 60000L;
            long at = (day == null ? today : day) + MSK + clock;
            if (day == null && at <= n.at) at += DAY;
            return new Event(moscowDay(at), at - moscowDay(at), Kind.TIMED);
        }
        return day == null ? null : new Event(day, -1, dated && date.group(1) != null ? Kind.DATE : Kind.US);
    }

    /** Hours ahead of UTC. */
    private static int offset(String zone, boolean summer) {
        if (zone.equals("cet")) return summer ? 2 : 1;
        switch (zone.charAt(0)) {
            case 'e': return summer ? -4 : -5;
            case 'c': return summer ? -5 : -6;
            case 'p': return summer ? -7 : -8;
            case 'b': return 8;
            case 'm': return 3;
            default: return 0;
        }
    }

    static Pattern re(String words) {
        return Pattern.compile(words, CASE_INSENSITIVE | UNICODE_CASE);
    }

    /** "Whether there will be another one is not known." */
    private static boolean saysOpen(String text) {
        for (String s : sentences(text))
            if (OPEN_A.matcher(s).find() && OPEN_B.matcher(s).find() && !OPEN_NOT.matcher(s).find()) return true;
        return false;
    }

    /** All resets of a note: from its text, or from the headline if the text names none. */
    private static List<Event> read(Item n) {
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

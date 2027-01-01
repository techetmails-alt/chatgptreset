package app.chatgptreset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ForecastTest {
    private static final String MOSCOW = "Europe/Moscow";
    private static final Item TIMED = note("OpenAI вновь сбросит лимиты", "2026-12-27T14:00:00Z", "Сброс пройдёт 29 декабря в три часа ночи по Москве. Лимиты обещают обнулять ежедневно.");
    private static final Item NIGHT = note("OpenAI ещё раз сбросит лимиты — 29 декабря", "2026-12-29T05:00:00Z", "Обновление раскатят ночью с 29 на 30 число. Будет ли шестой сброс, неизвестно.");

    private static Item note(String title, String at, String text) {
        Item n = new Item();
        n.title = title;
        n.text = text;
        n.url = "https://example.com/";
        n.at = time(at);
        n.direct = true;
        NoteReader.fill(n);
        return n;
    }

    private static long time(String at) {
        return Instant.parse(at).toEpochMilli();
    }

    private static Forecast at(String now, String zone, Item... items) {
        List<Item> all = new ArrayList<>(Arrays.asList(items));
        all.sort((a, b) -> Long.compare(b.at, a.at));
        return Forecast.of(all, true, time(now), ZoneId.of(zone));
    }

    private static void check(Forecast f, String label, String value, String hour, String wait) {
        assertEquals(Arrays.asList(label, value, hour, wait), Arrays.asList(f.label, f.value, f.hour, f.wait));
    }

    @Test
    public void theHourFollowsTheClockOfThePhone() {
        String now = "2026-12-29T10:30:00Z";
        check(at(now, MOSCOW, TIMED, NIGHT), "Сброс обещан", "30 дек.", "≈ 03:00", "через 13,5 ч");
        check(at(now, "Europe/Prague", TIMED, NIGHT), "Сброс обещан", "30 дек.", "≈ 01:00", "через 13,5 ч");
        check(at(now, "Asia/Yekaterinburg", TIMED, NIGHT), "Сброс обещан", "30 дек.", "≈ 05:00", "через 13,5 ч");
        check(at(now, "Asia/Vladivostok", TIMED, NIGHT), "Сброс обещан", "30 дек.", "≈ 10:00", "через 13,5 ч");
        assertTrue(at(now, MOSCOW, TIMED, NIGHT).usual);
    }

    @Test
    public void aPromiseIsNoFact() {
        check(at("2026-12-30T01:00:00Z", MOSCOW, TIMED, NIGHT), "Был обещан", "30 дек.", null, "новый не обещан");
        Item done = note("OpenAI сбросила лимиты в пятый раз", "2026-12-30T06:00:00Z", "");
        check(at("2026-12-30T07:00:00Z", MOSCOW, TIMED, NIGHT, done), "Сброс прошёл", "30 дек.", null, "новый не обещан");
    }

    @Test
    public void dailyResetsGoOn() {
        check(at("2026-12-29T06:00:00Z", MOSCOW, TIMED), "Возможен сброс", "30 дек.", "≈ 03:00", "через 18 ч");
    }

    @Test
    public void hoursInWords() {
        check(at("2026-12-27T10:00:00Z", MOSCOW, note("OpenAI сбросит лимиты", "2026-12-27T09:00:00Z", "Сброс состоится 28 декабря в 9 часов вечера.")), "Сброс обещан", "28 дек.", "≈ 21:00", "через 32 ч");
        check(at("2026-12-25T10:00:00Z", MOSCOW, note("OpenAI сбросит лимиты", "2026-12-25T09:00:00Z", "Сброс пройдёт до 13:00 по тихоокеанскому времени 25 декабря.")), "Сброс обещан", "26 дек.", "≈ 00:00", "через 11 ч");
    }

    @Test
    public void noNewsAtAll() {
        check(at("2026-12-27T10:00:00Z", MOSCOW), "Сброс ChatGPT", "Не обещан", null, "");
        assertEquals("Загрузка", Forecast.of(new ArrayList<>(), false, 0, ZoneId.of(MOSCOW)).value);
    }

    @Test
    public void theWaitGoesDownByHalfHours() {
        assertEquals("через 6 дней", Forecast.waitOf(6 * NoteReader.DAY));
        assertEquals("через 2 дня", Forecast.waitOf(36 * NoteReader.HOUR));
        assertEquals("через 13 ч", Forecast.waitOf(13 * NoteReader.HOUR + 14 * 60000));
        assertEquals("через час", Forecast.waitOf(50 * 60000));
        assertEquals("через 30 мин", Forecast.waitOf(20 * 60000));
        assertEquals("вот-вот", Forecast.waitOf(10 * 60000));
    }

    @Test
    public void theWordsNeverChangeBeforeTheTick() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        long end = time("2026-12-30T03:00:00Z");
        for (long now = time("2026-12-29T05:00:00Z"); now < end; ) {
            Forecast f = Forecast.of(Arrays.asList(NIGHT, TIMED), true, now, zone);
            long tick = f.nextTick(now, zone);
            assertTrue(tick > now && tick <= now + NoteReader.DAY);
            Forecast later = Forecast.of(Arrays.asList(NIGHT, TIMED), true, Math.max(now, tick - 1100), zone);
            assertEquals(f.label + f.value + f.wait, later.label + later.value + later.wait);
            if (f.at > now + NoteReader.HOUR) assertFalse(tick > now + NoteReader.HOUR / 2 + 1000);
            now = tick;
        }
    }

    @Test
    public void englishHeadlines() {
        check(at("2026-12-26T08:00:00Z", MOSCOW, note("OpenAI Plans Second Usage Limit Reset by 7 P.M. ET on Dec. 26", "2026-12-26T00:59:00Z", "")), "Сброс обещан", "27 дек.", "≈ 03:00", "через 16 ч");
        check(at("2026-12-11T10:00:00Z", MOSCOW, note("OpenAI announces the reset of GPT usage quotas before December 12, 12:00 UTC+8.", "2026-12-11T08:00:00Z", "")), "Сброс обещан", "12 дек.", "≈ 07:00", "через 18 ч");
        check(at("2026-12-11T10:00:00Z", MOSCOW, note("When Do ChatGPT Limits Reset? 5-Hour, Weekly & Reset Types", "2026-12-11T08:00:00Z", "")), "Сброс ChatGPT", "Не обещан", null, "");
        assertFalse(note("Claude Desktop Removes Scanner; ChatGPT Resets May Shift Weekly Quotas", "2026-12-11T08:00:00Z", "").done);
    }

    @Test
    public void theLastOneForNow() {
        Item last = note("ChatGPT limits reset again: OpenAI calls it the last for now", "2026-12-29T07:37:00Z", "");
        Item done = note("OpenAI Resets Codex Usage Limits for Fifth Consecutive Day", "2026-12-30T03:56:00Z", "");
        assertTrue(at("2026-12-29T13:00:00Z", MOSCOW, TIMED, NIGHT, last).last);
        Forecast f = at("2026-12-30T07:00:00Z", MOSCOW, TIMED, NIGHT, last, done);
        check(f, "Сброс прошёл", "30 дек.", null, "пока последний");
        assertEquals(done.title, f.cameHeadline);
        assertEquals("OpenAI ещё раз сбросит лимиты — 29 декабря", f.headline); // a tap opens the Russian note
        assertFalse(at("2027-01-04T10:00:00Z", MOSCOW, NIGHT, last, done, note("OpenAI сбросит лимиты Codex 5 января в 03:00", "2027-01-04T09:00:00Z", "")).last);
    }

    private static Item changed(String title, String at, String changed, String text) {
        Item n = new Item();
        n.title = title;
        n.text = text;
        n.url = "https://example.com/";
        n.at = time(at);
        n.changed = time(changed);
        NoteReader.fill(n);
        return n;
    }

    /** The news of 1 January 2027, which version 1.1 took for the promise of one more reset. */
    @Test
    public void fiveDailyRoundsPromiseNoSixth() {
        Item soon = note("OpenAI анонсировала шестой сброс лимитов Codex за неделю — в ночь на 1 января", "2026-12-31T06:30:00Z", "");
        Item five = note("OpenAI Announces Full Codex Usage Reset After Five Daily Rounds", "2027-01-01T02:30:00Z", "");
        String rest = " 31 декабря по времени США состоится ещё один сброс лимитов. В Москве сброс может состояться уже в ночь на 1 января.";
        Item came = changed("OpenAI сбросила лимиты Codex к Новому году", "2026-12-31T07:47:00Z", "2027-01-01T04:18:00Z", "Обновлено 1 января в 07:18. В 04:10 (МСК) Тибо Соттио подтвердил , что полный сброс лимитов состоялся." + rest);
        Item not = changed("OpenAI сбросит лимиты Codex к Новому году", "2026-12-31T07:47:00Z", "2027-01-01T04:18:00Z", "Обновлено 1 января в 07:18. Тибо Соттио сообщил , что сброс ещё не состоялся." + rest);
        check(at("2026-12-31T10:00:00Z", "Europe/Prague", TIMED, NIGHT, soon), "Сброс обещан", "1 янв.", "≈ 01:00", "через 14 ч");
        check(at("2027-01-01T03:30:00Z", "Europe/Prague", TIMED, NIGHT, soon, five), "Был обещан", "1 янв.", null, "новый не обещан");
        Forecast f = at("2027-01-01T16:41:00Z", "Europe/Prague", TIMED, NIGHT, soon, came, five);
        check(f, "Сброс прошёл", "1 янв.", null, "новый не обещан");
        assertEquals(came.title, f.cameHeadline);
        assertEquals("Был обещан", at("2027-01-01T16:41:00Z", "Europe/Prague", TIMED, NIGHT, soon, not).label);
        check(at("2027-01-03T10:00:00Z", "Europe/Prague", TIMED, NIGHT, soon, came, five), "Сброс прошёл", "1 янв.", null, "новый не обещан");
    }

    /** A guess from daily resets is no news, so it rings no bell. */
    @Test
    public void aGuessIsNotTold() {
        Told told = new Told();
        assertEquals("[]", tell(told, "2026-12-29T23:05:00Z", TIMED));
    }

    @Test
    public void adviceIsNoNews() throws Exception {
        List<Item> items = Newsroom.load(address -> {
            if (!address.equals(Newsroom.GOOGLE)) throw new java.io.IOException();
            return "<rss>" + entry("Как я экономлю лимиты Codex") + entry("OpenAI сбросит лимиты: как это работает") + entry("OpenAI снова сбросит лимиты Codex") + entry("Погода на завтра") + "</rss>";
        }, new ArrayList<>(), 0, time("2026-12-28T10:00:00Z"), ZoneId.of(MOSCOW)).items;
        assertEquals(Arrays.asList("OpenAI сбросит лимиты: как это работает", "OpenAI снова сбросит лимиты Codex"), Arrays.asList(items.get(0).title, items.get(1).title));
        assertEquals(2, items.size());
    }

    private static String entry(String title) {
        return "<item><title>" + title + " - Paper</title><pubDate>Mon, 28 Dec 2026 08:00:00 GMT</pubDate><source url=\"https://paper.example\">Paper</source></item>";
    }

    @Test
    public void eachResetIsToldOnce() {
        Told told = new Told();
        told.first = true;
        assertEquals("[]", tell(told, "2026-12-27T15:00:00Z", TIMED)); // the news on file at the install is no news
        assertEquals("[]", tell(told, "2026-12-28T15:00:00Z", TIMED));
        assertEquals("[SOON]", tell(told, "2026-12-28T23:00:00Z", TIMED));
        assertEquals("[]", tell(told, "2026-12-28T23:30:00Z", TIMED));
        assertEquals("[PROMISED]", tell(told, "2026-12-29T06:00:00Z", TIMED, NIGHT));
        assertEquals("[]", tell(told, "2026-12-29T07:00:00Z", TIMED, NIGHT));
        assertEquals("[SOON]", tell(told, "2026-12-29T23:05:00Z", TIMED, NIGHT));
        Item done = note("OpenAI сбросила лимиты в пятый раз", "2026-12-30T06:00:00Z", ""), again = note("OpenAI Resets Codex Usage Limits for Fifth Consecutive Day", "2026-12-30T08:00:00Z", "");
        assertEquals("[CAME]", tell(told, "2026-12-30T07:00:00Z", TIMED, NIGHT, done));
        assertEquals("[]", tell(told, "2026-12-30T09:00:00Z", TIMED, NIGHT, done, again));
    }

    @Test
    public void aLatePromiseSaysItAll() {
        Told told = new Told();
        assertEquals("[PROMISED]", tell(told, "2026-12-28T23:20:00Z", TIMED)); // the hour before has begun: one message, not two
        assertEquals("[]", tell(told, "2026-12-28T23:40:00Z", TIMED));
    }

    private static String tell(Told told, String now, Item... items) {
        return told.next(at(now, MOSCOW, items), time(now)).toString();
    }

    @Test
    public void allColorsStayReadable() {
        for (int r = 0; r <= 255; r += 51) for (int g = 0; g <= 255; g += 51) for (int b = 0; b <= 255; b += 51) for (boolean night : new boolean[]{false, true}) for (int plate : new int[]{Palette.PLATE, 0xFFFFFFFF, 0xFFF5C518}) {
            Palette p = Palette.of(0xFF000000 | r << 16 | g << 8 | b, plate, night);
            String name = r + " " + g + " " + b + " " + night;
            assertTrue(name, Palette.contrast(p.ink, p.ground) >= 4.45 && Palette.contrast(p.soft, p.ground) >= 4.4 && Palette.contrast(p.soft, p.box) >= 4.4);
            assertTrue(name, Palette.contrast(p.onAccent, p.accent) >= 4.45 && Palette.contrast(p.accent, p.ground) >= 1.13 && Palette.contrast(p.box, p.ground) >= 1.13);
        }
    }
}

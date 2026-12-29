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
        n.reset = n.direct = true;
        n.events = NoteReader.read(n);
        n.daily = NoteReader.saysDaily(title + " " + text);
        n.open = NoteReader.saysOpen(text);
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
        check(at("2026-12-29T06:00:00Z", MOSCOW, TIMED), "Ждём сброс", "30 дек.", "≈ 03:00", "через 18 ч");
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
}

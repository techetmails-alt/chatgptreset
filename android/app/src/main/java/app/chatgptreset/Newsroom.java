package app.chatgptreset;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Gathers the headlines: Google News, two papers that give the whole text of a note, and Bing for direct addresses. */
final class Newsroom {
    /** Reads one address. The app uses the network, the tests use their own text. */
    interface Web {
        String get(String address) throws IOException;
    }

    static final class News {
        final List<Item> items;
        final long linksAt; // when direct addresses were last looked for

        News(List<Item> items, long linksAt) {
            this.items = items;
            this.linksAt = linksAt;
        }
    }

    static final String GOOGLE = "https://news.google.com/rss/search?hl=ru&gl=RU&ceid=RU:ru&q=" + encode("(ChatGPT OR Codex OR OpenAI) (лимиты OR лимитов OR лимит) when:30d");
    static final String BACKUP = "https://hn.algolia.com/api/v1/search_by_date?query=codex%20limits&tags=story&hitsPerPage=50";
    static final String[] BING = {
            "https://www.bing.com/news/search?setlang=ru&cc=ru&q=" + encode("сброс лимитов Codex"),
            "https://www.bing.com/news/search?setlang=ru&cc=ru&q=" + encode("лимиты ChatGPT")};
    static final String ROZETKED = "https://rozetked.me/search?q=" + encode("лимиты Codex");
    static final String GEEK = "https://the-geek.ru/wp-json/wp/v2/posts?search=" + encode("лимиты Codex") + "&per_page=4&_fields=link,title,date_gmt,modified_gmt,content";

    private static final Pattern ABOUT = NoteReader.re("chatgpt|codex|openai|gpt"), LIMITS = NoteReader.re("лимит|квот|сброс|сбрас|limit|quota|reset"),
            RESET = NoteReader.re("^(?!.*как работа).*(сброс|сбрас|обнул|восстанов|reset)");
    private static final Pattern HEAD = Pattern.compile("<h2[^>]*>\\s*<a\\s+href=\"(https://rozetked\\.me/[^\"]+)\"[^>]*>([\\s\\S]*?)</a>"),
            STAMP = Pattern.compile("data-datum=\"([0-9-]+) ([0-9:]+)\""), PARAGRAPH = Pattern.compile("<p class=\"__paragraph[^>]*>([\\s\\S]*?)</p>"),
            SOURCE = Pattern.compile("<source url=\"https?://([^\"/]+)"), PAPER = Pattern.compile("^https://(rozetked\\.me|the-geek\\.ru)/"),
            CARD = Pattern.compile("<[^<>]*data-title=\"([^\"]*)\"[^<>]*>"), CARD_URL = Pattern.compile("(?:data-)?url=\"(https://[^\"]+)\""),
            CODE = Pattern.compile("&#([0-9]{1,7});");
    private static final long DAY = NoteReader.DAY;
    private static final int MOST = 24;

    private Newsroom() { }

    /** Throws if no source answers. Then the news on file stays as it was. */
    static News load(Web web, List<Item> old, long linksAt, long now, ZoneId zone) throws IOException {
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            Future<List<Item>> google = pool.submit(() -> google(web.get(GOOGLE)));
            Future<List<Item>> rozetked = pool.submit(() -> rozetked(web.get(ROZETKED)));
            Future<List<Item>> geek = pool.submit(() -> geek(web.get(GEEK)));
            List<Item> papers = new ArrayList<>(), wide = result(google);
            for (Future<List<Item>> paper : Arrays.asList(rozetked, geek)) {
                List<Item> notes = result(paper);
                if (notes != null) papers.addAll(notes);
            }
            papers.removeIf(n -> n.title.isEmpty() || n.at <= 0 || n.url == null || !PAPER.matcher(n.url).find());
            if (wide == null && papers.isEmpty()) wide = backup(web.get(BACKUP));

            List<Item> got = new ArrayList<>(papers);
            got.addAll(wide != null ? wide : old); // where Google does not answer, its older headlines stay
            List<Item> items = pick(got, now, zone);
            linksAt = address(web, pool, items, old, linksAt, now);
            return new News(items, linksAt);
        } catch (JSONException e) {
            throw new IOException(e);
        } finally {
            pool.shutdownNow();
        }
    }

    private static List<Item> result(Future<List<Item>> f) {
        try {
            return f.get();
        } catch (Exception e) { // this source has no answer now, the others go on
            return null;
        }
    }

    private static List<Item> pick(List<Item> got, long now, ZoneId zone) {
        List<Item> all = new ArrayList<>(), items = new ArrayList<>();
        for (Item n : got) if (n.at > now - 30 * DAY && ABOUT.matcher(n.title).find() && LIMITS.matcher(n.title).find()) all.add(n);
        Set<String> seen = new HashSet<>();
        List<Item> single = new ArrayList<>();
        for (Item n : all) if (seen.add(key(n.title))) single.add(n); // the papers come first: they have the text
        single.sort(Comparator.comparingLong(n -> -n.at));
        for (Item n : single) n.reset = RESET.matcher(n.title).find();
        for (Item n : single) {
            boolean needed = !n.text.isEmpty() || n.title.length() <= 90;
            if (!needed) { // a very long headline goes if a short one says the same that day
                needed = true;
                for (Item o : single) if (o.title.length() <= 90 && o.reset == n.reset && Forecast.date(o.at, zone).equals(Forecast.date(n.at, zone))) needed = false;
            }
            if (needed && items.size() < MOST) items.add(n);
        }
        for (Item n : items) if (n.events == null) {
            n.events = n.reset ? NoteReader.read(n) : new ArrayList<>();
            n.daily = n.reset && NoteReader.saysDaily(n.title + " " + n.text);
            n.open = n.reset && NoteReader.saysOpen(n.text);
        }
        return items;
    }

    /**
     * Links of Google News stop at its sign-in and consent pages. So a row opens the address of the article itself, which Bing names,
     * or, where Bing does not know the article, a search for its headline on the site of the paper.
     */
    private static long address(Web web, ExecutorService pool, List<Item> items, List<Item> old, long linksAt, long now) {
        Map<String, String> known = new HashMap<>();
        Set<String> had = new HashSet<>();
        for (Item n : old) {
            had.add(n.title);
            if (n.direct) known.put(key(n.title), n.url);
        }
        boolean open = false, fresh = false;
        for (Item n : items) {
            open |= n.url == null || !n.direct && had.contains(n.title);
            fresh |= !had.contains(n.title);
        }
        if (open && (fresh || now - linksAt > 3 * NoteReader.HOUR)) {
            List<Future<Map<String, String>>> pages = new ArrayList<>();
            for (String page : BING) pages.add(pool.submit((Callable<Map<String, String>>) () -> bing(web.get(page))));
            for (Future<Map<String, String>> page : pages) try {
                known.putAll(page.get());
            } catch (Exception e) { // the rows keep their search
            }
            linksAt = now;
        }
        for (Item n : items) {
            String url = known.get(key(n.title));
            if (n.url != null && (n.direct || PAPER.matcher(n.url).find() || n.url.startsWith("https://news.ycombinator.com/"))) n.direct = true;
            else if (url != null) {
                n.url = url;
                n.direct = true;
            } else n.url = search(n);
        }
        return linksAt;
    }

    private static String search(Item n) {
        String[] words = n.title.split("\\s+");
        String text = String.join(" ", Arrays.asList(words).subList(0, Math.min(7, words.length)));
        return "https://duckduckgo.com/?q=" + encode(text + (n.home.isEmpty() ? "" : " site:" + n.home.replaceFirst("^www\\.", "")));
    }

    static List<Item> google(String xml) throws IOException {
        if (!xml.contains("<rss")) throw new IOException("no news feed");
        List<Item> all = new ArrayList<>();
        String[] parts = xml.split("<item>");
        for (int i = 1; i < parts.length; i++) {
            Item n = new Item();
            n.site = tag(parts[i], "source");
            n.title = tag(parts[i], "title");
            String tail = " - " + n.site;
            if (!n.site.isEmpty() && n.title.endsWith(tail)) n.title = n.title.substring(0, n.title.length() - tail.length());
            Matcher home = SOURCE.matcher(parts[i]);
            if (home.find()) n.home = home.group(1);
            try {
                n.at = ZonedDateTime.parse(tag(parts[i], "pubDate"), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
            } catch (RuntimeException e) {
                continue; // a headline with no date cannot be placed
            }
            all.add(n);
        }
        return all;
    }

    static List<Item> rozetked(String page) {
        List<Item> all = new ArrayList<>();
        String[] parts = page.split("post-in-list");
        for (int i = 1; i < parts.length; i++) {
            Matcher head = HEAD.matcher(parts[i]), stamp = STAMP.matcher(parts[i]), p = PARAGRAPH.matcher(parts[i]);
            if (!head.find() || !stamp.find()) continue;
            Item n = new Item();
            n.site = "Rozetked.me";
            n.url = head.group(1);
            n.title = bare(head.group(2));
            try {
                n.at = LocalDateTime.parse(stamp.group(1) + "T" + stamp.group(2)).toInstant(ZoneOffset.ofHours(3)).toEpochMilli();
            } catch (RuntimeException e) {
                continue;
            }
            StringBuilder text = new StringBuilder();
            while (p.find()) text.append(text.length() > 0 ? " " : "").append(bare(p.group(1)));
            n.text = text.toString();
            all.add(n);
        }
        return all;
    }

    static List<Item> geek(String json) throws JSONException {
        List<Item> all = new ArrayList<>();
        JSONArray list = new JSONArray(json);
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.getJSONObject(i);
            Item n = new Item();
            n.site = "The GEEK";
            n.url = o.getString("link");
            n.title = bare(o.getJSONObject("title").getString("rendered"));
            n.text = bare(o.getJSONObject("content").getString("rendered"));
            n.at = Instant.parse(o.getString("date_gmt") + "Z").toEpochMilli();
            n.changed = Instant.parse(o.getString("modified_gmt") + "Z").toEpochMilli();
            all.add(n);
        }
        return all;
    }

    private static List<Item> backup(String json) throws JSONException {
        List<Item> all = new ArrayList<>();
        JSONArray hits = new JSONObject(json).getJSONArray("hits");
        for (int i = 0; i < hits.length(); i++) {
            JSONObject o = hits.getJSONObject(i);
            Item n = new Item();
            n.site = "Hacker News";
            n.title = plain(o.optString("title"));
            n.url = "https://news.ycombinator.com/item?id=" + o.getString("objectID");
            n.at = o.getLong("created_at_i") * 1000;
            all.add(n);
        }
        return all;
    }

    private static Map<String, String> bing(String page) {
        Map<String, String> found = new HashMap<>();
        for (Matcher m = CARD.matcher(page); m.find(); ) {
            Matcher url = CARD_URL.matcher(m.group());
            if (url.find() && !m.group(1).isEmpty()) found.put(key(plain(m.group(1))), plain(url.group(1)));
        }
        return found;
    }

    /** Two headlines with the same letters are one. */
    private static String key(String title) {
        return title.toLowerCase(Locale.ROOT).replaceAll("[^a-zа-яё0-9]+", " ").trim();
    }

    private static String tag(String xml, String name) {
        Matcher m = Pattern.compile("<" + name + "(?: [^>]*)?>([\\s\\S]*?)</" + name + ">").matcher(xml);
        return m.find() ? plain(m.group(1)) : "";
    }

    private static String plain(String s) {
        return s.replace("<![CDATA[", "").replace("]]>", "").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&apos;", "'").replace("&nbsp;", " ").replace('\u00A0', ' ').replace("&amp;", "&").trim();
    }

    private static String bare(String html) {
        Matcher m = CODE.matcher(plain(html.replaceAll("<[^>]+>", " ")));
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            int c = Integer.parseInt(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(Character.isValidCodePoint(c) ? new String(Character.toChars(c)) : " "));
        }
        return m.appendTail(out).toString().replaceAll("[\\s\\u00A0\\u2009\\u202F]+", " ").trim();
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20").replace("%28", "(").replace("%29", ")");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

}

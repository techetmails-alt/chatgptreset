// When OpenAI resets the limits of ChatGPT and Codex: the day and hour that the news names, how long that is, the reset before it, the headlines.
const QUERY = "(ChatGPT OR Codex OR OpenAI) (лимиты OR лимитов OR лимит) when:30d";
const NEWS = "https://news.google.com/rss/search?hl=ru&gl=RU&ceid=RU:ru&q=" + encodeURIComponent(QUERY);
// The papers of the US often say first that a reset is promised, has come or is the last one.
const NEWS_EN = "https://news.google.com/rss/search?hl=en-US&gl=US&ceid=US:en&q=" + encodeURIComponent("(ChatGPT OR Codex OR OpenAI) (reset OR resets) (limits OR limit OR usage OR quota OR quotas) when:14d");
const BACKUP = "https://hn.algolia.com/api/v1/search_by_date?query=codex%20limits&tags=story&hitsPerPage=50";
const LINKS = ["https://www.bing.com/news/search?setlang=ru&cc=ru&q=%D1%81%D0%B1%D1%80%D0%BE%D1%81%20%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D0%BE%D0%B2%20Codex", "https://www.bing.com/news/search?setlang=ru&cc=ru&q=%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D1%8B%20ChatGPT", "https://www.bing.com/news/search?setlang=en&cc=us&q=ChatGPT%20Codex%20limits%20reset"];
// Two papers that give the whole text of a note, where the hour stands, with its own address.
const ROZETKED = "https://rozetked.me/search?q=%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D1%8B%20Codex";
const GEEK = "https://the-geek.ru/wp-json/wp/v2/posts?search=%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D1%8B%20Codex&per_page=4&_fields=link,title,date_gmt,modified_gmt,content";
const LANG = "ru", TIBO = "https://x.com/thsottiaux";   // he leads Codex and is the first to say that a reset comes
const ABOUT = /chatgpt|codex|openai|gpt/i, LIMITS = /лимит|квот|сброс|сбрас|limit|quota|reset/i, RESET = /сброс|сбрас|обнул|восстанов|reset/i;
// Advice and price lists change no limit. A headline that tells of a reset stays.
const ADVICE = /(?<![а-яё])(как (я|в|мы|не|работа[а-яё]*|экономить|сэкономить|обойти|получить|проверить|узнать|продлить|увеличить|настроить|использовать)|почему|зачем|на что потратить|что такое|что выросло|что предвещает|без лимитов|тарифы|цены|гайд|инструкци[а-яё]*|способ[а-яё]*|совет[а-яё]*|лайфхак[а-яё]*|обзор|сравнение)(?![а-яё])/i;
const TOLD = /сброс(ит|ят|ила|или|ится|ятся|ился)|сбрасыва|обнул|восстанов(ит|ила|ят|или)/i;
const M = Modifier, { Normal, SemiBold, Bold } = FontWeight, mid = Alignment.CenterVertically;
// The colors that the person sets: a ground and the plates on it. Ink, soft ink and box follow from the ground, so that all stays readable on any of them.
const GROUNDS = { "Красный": ["#910015", "#64040C"], "Синий": ["#1448A0"], "Голубой": ["#8CC8EE"], "Зелёный": ["#14603C"], "Мятный": ["#A6DEC4"], "Фиолетовый": ["#55309A"], "Розовый": ["#F0A6C0"], "Оранжевый": ["#E27A1C"], "Жёлтый": ["#F2CC45"], "Серый": ["#50545C"], "Чёрный": ["#0E0F12"], "Белый": ["#F6F6F4"] }, OWN = "Свой, по ползункам";
const PLATES = { "Тёмно-синий": "#00067E", "Чёрный": "#111216", "Белый": "#FFFFFF", "Красный": "#B00020", "Зелёный": "#0B5A35", "Жёлтый": "#F5C518", "Фиолетовый": "#4A1E9E" };
const rgbOf = hex => [1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16)), hexOf = c => "#" + c.map(x => Math.round(Math.min(255, Math.max(0, x))).toString(16).padStart(2, "0")).join("");
const BLACK = [0, 0, 0], WHITE = [255, 255, 255], blend = (a, b, part) => a.map((x, i) => x + (b[i] - x) * part), light = c => { const [r, g, b] = c.map(x => (x / 255 <= 0.04045 ? x / 255 / 12.92 : ((x / 255 + 0.055) / 1.055) ** 2.4)); return 0.2126 * r + 0.7152 * g + 0.0722 * b; };
const contrast = (a, b) => { const [x, y] = [light(a), light(b)].sort((p, q) => q - p); return (x + 0.05) / (y + 0.05); };
const inkOn = c => [WHITE, [17, 18, 22], BLACK].find(ink => contrast(c, ink) >= 4.5) ?? WHITE, fromHsv = (h, s, v) => [5, 3, 1].map(n => { const k = (n + h / 60) % 6; return 255 * v * (1 - s * Math.max(0, Math.min(k, 4 - k, 1))); });
const nightOf = c => { let part = 0.32, to = blend(c, BLACK, part); while (light(to) > 0.05) to = blend(c, BLACK, part += 0.04); return to; };
const shades = (ground, plate) => {
  const ink = inkOn(ground), step = (from, to, part, ok) => { let c = blend(from, to, part); while (!ok(c) && part < 1) c = blend(from, to, part += 0.04); return c; }, apart = least => c => contrast(c, ground) >= least;
  const [away, near] = ink === WHITE ? [BLACK, WHITE] : [WHITE, BLACK], dark = step(ground, away, 0.19, apart(1.16)), box = apart(1.16)(dark) ? dark : step(ground, near, 0.06, apart(1.16));   // the box goes away from the ink where it can
  const accent = apart(1.15)(plate) ? plate : step(plate, near, 0.1, apart(1.3));
  return { ground, ink, box, accent, soft: step(ground, ink, 0.78, c => contrast(c, ground) >= 4.5 && contrast(c, box) >= 4.5), onAccent: inkOn(accent) };
};
const settingsOf = ctx => ctx.settings ?? Object.fromEntries(Object.entries(widget.settings).map(([k, s]) => [k, s.default]));
const paletteOf = ctx => {
  const { ground, hue, full, bright, plates } = settingsOf(ctx), [day, night] = (GROUNDS[ground] ?? [hexOf(fromHsv(hue, full / 100, bright / 100))]).map(rgbOf);
  const a = shades(day, rgbOf(PLATES[plates])), b = shades(night ?? nightOf(day), rgbOf(PLATES[plates]));
  return Object.fromEntries(Object.keys(a).map(k => [k, ColorProvider(hexOf(a[k]), hexOf(b[k]))]));
};
const edge = ctx => (ctx.width < 150 || ctx.height < 130 ? 16 : 20);
const say = (text, size, weight, color, m = M, more) => Text(String(text), m, { fontSize: size, fontWeight: weight, color, letterSpacing: 0, maxLines: 1, overflow: TextOverflow.Ellipsis, ...(more?.maxLines > 1 && size < 20 ? { lineHeight: size * 1.3 } : {}), ...more });
const heroSize = (value, room, most = 34) => [48, 34, 28].find(s => s <= most && [...String(value)].reduce((w, c) => w + (/[a-z .,:]/.test(c) ? 0.52 : c > '\u2E7F' ? 1 : 0.6), 0) * s <= room * 0.92) ?? 20;
const DAY = 86400000;
const dayAt = (year, month, day) => Date.UTC(year, month - 1, day) / DAY;
const FORMATS = new Map(), formatOf = (locale, options) => { const key = locale + JSON.stringify(options); if (!FORMATS.has(key)) FORMATS.set(key, new Intl.DateTimeFormat(locale, options)); return FORMATS.get(key); };
const dayOf = (when, zone) => {
  if (typeof when === "string" && /^\d{4}-\d{2}-\d{2}([T ][\d:.]+)?$/.test(when)) return dayAt(+when.slice(0, 4), +when.slice(5, 7), +when.slice(8, 10));
  if (typeof when === "number" && Math.abs(when) < 1e7) return when;
  const date = new Date(typeof when === "number" && when >= 1e9 && when < 4e9 ? when * 1000 : when ?? NaN), p = {};
  if (isNaN(date)) return NaN;
  for (const { type, value } of formatOf("en-US", { timeZone: zone, year: "numeric", month: "numeric", day: "numeric" }).formatToParts(date)) p[type] = +value;
  return dayAt(p.year, p.month, p.day);
};
const sayDay = (day, locale, options = { weekday: "short", month: "short", day: "numeric" }) => formatOf(locale, { ...options, timeZone: "UTC" }).format(new Date(day * DAY));
const midnights = (now, n = 3) => Array.from({ length: n }, (_, i) => { const d = new Date(now); return { at: new Date(d.getFullYear(), d.getMonth(), d.getDate() + i + 1).getTime() + 1000, state: {} }; });
const brief = label => { const word = label.replace(/^Сброс | сброс$/, ""); return word[0].toUpperCase() + word.slice(1); };   // "Сброс обещан" is "Обещан" in a narrow room
const plural = (n, one, few, many) => n + " " + (n % 10 === 1 && n % 100 !== 11 ? one : n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 12 || n % 100 > 14) ? few : many);
const dateOf = day => sayDay(day, LANG, { month: "short", day: "numeric" });
const plain = s => String(s ?? "").replace(/<!\[CDATA\[|\]\]>/g, "").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&#39;|&apos;/g, "'").replace(/&nbsp;|\u00A0/g, " ").replace(/&amp;/g, "&").trim();
const part = (xml, tag) => plain((xml.match(new RegExp("<" + tag + "(?: [^>]*)?>([\\s\\S]*?)</" + tag + ">")) || [])[1]);
async function fromNews(address) {
  const r = await fetch(address);
  if (!r.ok) throw new Error("news " + r.status);
  const xml = await r.text();
  if (!xml.includes("<rss")) throw new Error("news form");
  return xml.split("<item>").slice(1).map(x => {
    const site = part(x, "source"), full = part(x, "title"), tail = " - " + site;
    return { title: site && full.endsWith(tail) ? full.slice(0, -tail.length) : full, site, home: (x.match(/<source url="https?:\/\/([^"\/]+)/) || [])[1] ?? "", at: Date.parse(part(x, "pubDate")) };
  });
}
const bare = html => plain(html.replace(/<[^>]+>/g, " ")).replace(/&#(\d+);/g, (_, c) => String.fromCodePoint(+c)).replace(/\s+/g, " ").trim();
async function fromPapers() {
  const get = async (address, read) => { try { const r = await fetch(address); return r.ok ? read(await r.text()) : []; } catch (e) { console.log("paper", e.message); return []; } };   // the headlines of Google go on without it
  const [a, b] = await Promise.all([
    get(ROZETKED, page => page.split("post-in-list").slice(1).map(x => {
      const head = x.match(/<h2[^>]*>\s*<a\s+href="(https:\/\/rozetked\.me\/[^"]+)"[^>]*>([\s\S]*?)<\/a>/) || [], when = (x.match(/data-datum="([\d-]+) ([\d:]+)"/) || []);
      return { title: bare(head[2] ?? ""), site: "Rozetked.me", url: head[1], at: Date.parse(when[1] + "T" + when[2] + "+03:00"), text: [...x.matchAll(/<p class="__paragraph[^>]*>([\s\S]*?)<\/p>/g)].map(m => bare(m[1])).join(" ") };
    })),
    get(GEEK, page => JSON.parse(page).map(x => ({ title: bare(x.title.rendered), site: "The GEEK", url: String(x.link), at: Date.parse(x.date_gmt + "Z"), changed: Date.parse(x.modified_gmt + "Z"), text: bare(x.content.rendered) }))),
  ]);
  return [...a, ...b].filter(n => n.title && n.at > 0 && /^https:\/\/(rozetked\.me|the-geek\.ru)\//.test(n.url));
}
// Links of Google News stop at its sign-in and consent pages. So a row opens the address of the article itself, which Bing names,
// or, where Bing does not know the article, a search for its headline on the site of the paper.
const plainKey = title => title.toLowerCase().replace(/[^a-zа-яё0-9]+/g, " ").trim();
async function directLinks() {
  const found = {};
  await Promise.all(LINKS.map(async address => {
    try {
      const r = await fetch(address);
      if (!r.ok) return;
      for (const [tag] of (await r.text()).matchAll(/<[^<>]*data-title="[^"]*"[^<>]*>/g)) {
        const title = (tag.match(/data-title="([^"]*)"/) || [])[1], url = (tag.match(/(?:data-)?url="(https:\/\/[^"]+)"/) || [])[1];
        if (title && url) found[plainKey(plain(title))] = plain(url);
      }
    } catch (e) { console.log("links", e.message); }   // the rows keep their search
  }));
  return found;
}
const searchOf = n => "https://duckduckgo.com/?q=" + encodeURIComponent(n.title.split(/\s+/).slice(0, 7).join(" ") + (n.home ? " site:" + n.home.replace(/^www\./, "") : ""));
async function fromBackup() {
  const r = await fetch(BACKUP);
  if (!r.ok) throw new Error("backup " + r.status);
  return (await r.json()).hits.map(h => ({ title: plain(h.title), site: "Hacker News", url: "https://news.ycombinator.com/item?id=" + h.objectID, at: h.created_at_i * 1000 }));
}
// The resets that a note names: "28 декабря в 03:00 мск", "29 декабря в три часа ночи", "ночью с 29 на 30 число", "29 декабря по времени США".
// Hours in Russian news are Moscow time (UTC+3). d: midnight in Moscow, c: the hour or null, k: how exact, p: when it was written, done: the note says that it has come.
const MONTHS = ["января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря"], NAME = MONTHS.join("|"), HOUR = 3600000, MSK = 3 * HOUR;
const HOURS = [["двенадцат", 12], ["одиннадцат", 11], ["десят", 10], ["девят", 9], ["вос", 8], ["сем", 7], ["шест", 6], ["пят", 5], ["четыр", 4], ["тр", 3], ["дв", 2]];
const DONE = /сбросил[аи]|обнулил[аи]|восстановил[аи]|обнуляет|обнуляют|сброшены|обнулены/i, LAST = /пока последн|последн[а-яё]+ (на|в) (ближайш|эт|праздн|год)|(станет|будет|стал|назвал[аи]?) ([а-яё]+ ){0,3}последним|больше сбросов (не|пока)/i, CAME = /(?<!не )(состоял|случил|заверш|прош[её]л|сбросила|обнулила|восстановила|о восстановлении|восстановлен)/i, DAILY = /ежедневн|кажд(ый|ые) (день|сутки)/i, NO_MORE = /(после|заверш|законч|прекра|останов)[^.]{0,40}ежедневн|ежедневн[^.]{0,40}(заверш|законч|прекра|останов|больше не)/i;
const ON = /сброс|сбрас|ресет|обнул|восстан|лимит|квот|обновлени|раскат|произойд|состоя/i, sentences = text => text.split(/(?<=[.!?])\s+/).filter(x => !/^(обновлено|опубликовано)/i.test(x));
const nearest = (n, month, near) => { const y = new Date(near + MSK).getUTCFullYear(), m = new Date(near + MSK).getUTCMonth(), all = month >= 0 ? [y - 1, y, y + 1].map(x => Date.UTC(x, month, n)) : [m - 1, m, m + 1].map(x => Date.UTC(y, x, n)); return all.map(x => x - MSK).sort((a, b) => Math.abs(a - near) - Math.abs(b - near))[0]; };
const clockOf = m => {
  if (m[1]) return m[1] * HOUR + m[2] * 60000;
  if (!m[4]) return 0;   // midnight
  const word = (m[3] ?? "").toLowerCase(), h = +word || (HOURS.find(([stem]) => word.startsWith(stem)) ?? [0, 1])[1];
  return (/дня|вечера/i.test(m[4]) ? h % 12 + 12 : /ночи/i.test(m[4]) ? h % 12 : h) * HOUR;
};
const eventsIn = (s, p, title) => {
  const found = [], monthOf = x => MONTHS.indexOf(x.toLowerCase()), days = [...s.matchAll(new RegExp("(?<!\\d)(\\d{1,2})\\s+(" + NAME + ")", "gi"))].map(m => ({ from: m.index, to: m.index + m[0].length, d: nearest(+m[1], monthOf(m[2]), p) }));
  for (const m of s.matchAll(/(?<![\d:])([01]?\d|2[0-3]):([0-5]\d)(?!\d)|(?<![а-яё])полу?ноч[ьи]|(?<![а-яё\d])(?:(\d{1,2}|[а-яё]+)\s+)?час[а-яё]*\s+(ночи|утра|дня|вечера)/gi)) {
    const to = m.index + m[0].length, gap = x => Math.max(x.from - to, m.index - x.to), day = days.filter(x => gap(x) <= 32).sort((a, b) => gap(a) - gap(b))[0], after = s.slice(to, to + 35).split(/[,;.]/)[0];
    let c = clockOf(m), d = day?.d;
    if (/тихоокеан|\bP[SD]?T\b/.test(after) && !/мск|моск/i.test(after)) { const month = new Date(p).getUTCMonth(); c += (month > 2 && month < 10 ? 10 : 11) * HOUR; }   // the hour of California
    if (!day) { if (!title) continue; d = nearest(new Date(p + MSK).getUTCDate(), new Date(p + MSK).getUTCMonth(), p); if (d + c <= p) d += DAY; } else day.used = true;
    found.push({ d: d + Math.floor(c / DAY) * DAY, c: c % DAY, k: "timed" });
  }
  for (const m of s.matchAll(new RegExp("ноч[а-яё]*[^.;]{0,30}?(?:с\\s+\\d{1,2}(?:\\s+[а-яё]+)?\\s+)?(?<![а-яё])на\\s+(\\d{1,2})\\s+(" + NAME + "|числ)|утр[а-яё]*\\s+(\\d{1,2})\\s+(" + NAME + ")", "gi"))) {
    const d = nearest(+(m[1] ?? m[3]), monthOf(m[2] ?? m[4]), p); days.forEach(x => { if (x.d === d) x.used = true; }); found.push({ d, c: null, k: "night" });
  }
  for (const x of days) if (!x.used) { if (/^[^.;]{0,20}(времени США|американск|тихоокеан)/i.test(s.slice(x.to))) found.push({ d: x.d, c: null, k: "us" }); else if (title) found.push({ d: x.d, c: null, k: "date" }); }
  return found;
};
const eventsOf = n => {
  const p = n.changed ?? n.at, lines = sentences(n.text ?? ""), found = [];
  lines.forEach((s, i) => { if (ON.test(s)) { const came = CAME.test(s) || (CAME.test(lines[i + 1] ?? "") && !/предыдущ|перв|втор|трет/i.test(lines[i + 1])); found.push(...eventsIn(s, p, false).map(e => ({ ...e, done: came && e.d + (e.c ?? 0) <= p }))); } });
  if (!found.length) found.push(...eventsIn(n.title, n.at, true).map(e => ({ ...e, done: DONE.test(n.title) && e.d + (e.c ?? 0) <= n.at })));
  return found.slice(0, 6).map(e => ({ ...e, p }));
};
// "Обновлено 1 января в 07:18. В 04:10 Тибо подтвердил, что сброс состоялся": by the hour of the update a reset had come, though the note names no date for it.
const STARTED = /(запустил|пров[её]л|начал)[аи]?\s[^.]*(сброс|сбрас|ресет)/i, STAMPED = new RegExp("^обновлено\\s+(\\d{1,2})\\s+(" + NAME + ")[^\\d]{1,12}(\\d{1,2}):(\\d{2})", "i");
const cameBy = n => { const p = n.changed ?? n.at, lines = (n.text ?? "").split(/(?<=[.!?])\s+/); return lines.map((s, i) => { const m = s.match(STAMPED), said = lines[i + 1] ?? ""; return m && ON.test(said) && (CAME.test(said) || STARTED.test(said)) && !eventsIn(said, p, false).length ? nearest(+m[1], MONTHS.indexOf(m[2].toLowerCase()), p) + m[3] * HOUR + m[4] * 60000 : 0; }).sort((a, b) => b - a)[0] || null; };
// English headlines: a reset of OpenAI that is promised, has come, or is the last one. "by 7 P.M. ET on Dec. 26", "before December 12, 12:00 UTC+8", "tomorrow".
const WHO = /\b(chatgpt|codex|openai|gpt|tibo|(th)?sottiaux)\b/i, GUIDE = /\b(how|why|when do|what|guide|explained|settings|math|pricing|password)\b|\?/i, EN_MONTHS = "jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec";
const EN_DATE = new RegExp("(?<!\\w)(by |before |until )?(?:(" + EN_MONTHS + ")[a-z]*\\.?\\s+(\\d{1,2})(?![\\d:])|(\\d{1,2})\\s+(" + EN_MONTHS + ")[a-z]*(?!\\w))", "i");
const PLAN = new RegExp("\\b(to|will|may|might|could)\\s+(\\w+\\s+){0,2}reset\\b|\\b(plan|schedule|announce|promise|tease|prepare|confirm)(s|d|ed)?\\b.*\\bresets?\\b|\\bresets?\\b.*\\b(coming|tomorrow|soon|scheduled|planned|(by|before)\\s+(\\d|" + EN_MONTHS + "))|\\b(another|new|second|third|fourth|fifth|next)\\s+(\\w+\\s+){0,2}reset\\b", "i");
const CAME_EN = /\b(have|has|had|were|was|been|are)\s+(just\s+|now\s+)?reset\b|\bopenai(\s+(codex|team|lead))*\s+(just\s+|again\s+|quietly\s+)?resets?\b|\b(limits?|quotas?)\s+(just\s+)?reset\b/i;
const LAST_EN = /\b(last|final)\s+(one\s+|reset\s+)?(for now|of the (year|holidays?|season))\b|\b(the|its)\s+(last|final)\s+(holiday\s+|usage\s+|limits?\s+)?(one|reset)\b|\bno (more|further) resets\b/i;
const NO_MORE_EN = /\b(after|following|ends?|ended|stops?|last|final|two|three|four|five|six|seven|\d+)\s+(\w+\s+){0,3}daily\b/i, AHEAD = /\b(will|may|might|could|plans?|coming|soon|tomorrow|another|next|new(?! year)|again|teases?|promises?|to\s+(\w+\s+){0,2}reset)\b/i;   // "after five daily rounds"; words that look ahead
const EN_CLOCK = /(?<![\d:])(\d{1,2})(?::(\d{2}))?\s*(?:([ap])\.?m\.?)?\s*\(?(UTC|GMT|E[SD]?T|Eastern|P[SD]?T|Pacific|C[SD]T|CET|Beijing|MSK|Moscow)\b([+-]\d{1,2})?/i;
const ZONE = { u: 0, g: 0, e: -5, p: -8, c: -6, b: 8, m: 3 };
const readEnglish = n => {
  const all = GUIDE.test(n.title) ? [] : n.title.split(/[;:,]\s+/).filter(x => /\bresets?\b/i.test(x)), ours = all.some(x => WHO.test(x)), plan = ours && all.some(x => PLAN.test(x));
  const m = n.title.match(EN_DATE), c = n.title.match(EN_CLOCK), summer = [3, 4, 5, 6, 7, 8, 9].includes(new Date(n.at).getUTCMonth()), today = Math.floor((n.at - 8 * HOUR) / DAY) * DAY - MSK, ev = [];   // today: the day in California
  const d = m ? nearest(+(m[3] ?? m[4]), EN_MONTHS.split("|").indexOf((m[2] ?? m[5]).toLowerCase()), n.at) : /\btomorrow\b/i.test(n.title) ? today + DAY : null;
  if (c && +c[1] < 24) {
    const cet = /^cet/i.test(c[4]), off = (cet ? 1 : ZONE[c[4][0].toLowerCase()]) + +(c[5] ?? 0) + (summer && (cet || /^[ecp]/i.test(c[4])) ? 1 : 0), clock = ((c[3] ? c[1] % 12 + (/p/i.test(c[3]) ? 12 : 0) : +c[1]) - off) * HOUR + (c[2] ?? 0) * 60000;
    let at = (d ?? today) + MSK + clock; if (d === null && at <= n.at) at += DAY;
    const day = Math.floor((at + MSK) / DAY) * DAY - MSK; ev.push({ d: day, c: at - day, k: "timed" });
  } else if (d !== null) ev.push({ d, c: null, k: m?.[1] ? "date" : "us" });
  const done = ours && all.some(x => !PLAN.test(x) && CAME_EN.test(x)) && !(ev[0] && !plan && ev[0].d > n.at), last = ours && LAST_EN.test(n.title), daily = plan && /\b(daily|every day|each day)\b/i.test(n.title) && !NO_MORE_EN.test(n.title), soon = plan || (ours && ev.length > 0 && !done);
  return { reset: soon || done || last, done, last, daily, soon, open: false, ev: soon ? ev.map(e => ({ ...e, done: false, p: n.at })) : [] };
};
// What a note says on resets, by its language.
const readNote = n => {
  if (!/[а-яё]/i.test(n.title)) return { en: true, ...readEnglish(n) };
  const reset = RESET.test(n.title), done = reset && DONE.test(n.title), said = n.title + " " + (n.text ?? "");
  return reset ? { reset, done, last: LAST.test(said), daily: DAILY.test(said) && !NO_MORE.test(said), by: cameBy(n), soon: !done, open: isOpen(n.text), ev: eventsOf(n) } : { reset };
};
const isOpen = text => sentences(text ?? "").some(s => /сброс|ресет/i.test(s) && /неизвестн|не планиру/i.test(s) && !/врем|час/i.test(s));   // "whether there will be another one is not known"
const HALF = HOUR / 2;   // the wait goes down by half hours: "через 13,5 ч"
const wait = ms => (ms < HALF / 2 ? "вот-вот" : ms < 1.5 * HALF ? "через 30 мин" : ms < 2.5 * HALF ? "через час" : ms < 36 * HOUR ? "через " + String(Math.round(ms / HALF) / 2).replace(".", ",") + " ч" : "через " + plural(Math.round(ms / DAY), "день", "дня", "дней"));
// What each size says: the promised reset, else, as a guess, the next one while they are daily, else the last one.
const facts = ctx => {
  const now = ctx.now, zone = ctx.timeZone, every = ctx.state.items.map(n => ({ ...n, day: dayOf(n.at, zone) })), all = every.filter(n => !n.mute), news = every.filter(n => n.reset && n.at <= now);
  const named = news.flatMap(n => (n.ev ?? []).map(e => ({ ...e, n }))), usual = named.filter(e => e.k === "timed" && now - e.d < 14 * DAY).sort((a, b) => b.d + b.c - a.d - a.c)[0]?.c ?? null;
  // With no hour in the news the usual one stands in. A day by the clock of the US ends at 11:00 in Moscow. So does a bare date whose usual hour had passed when it was written.
  const place = e => {
    if (e.k === "timed") return { ...e, at: e.d + e.c, end: e.d + e.c, hour: true };
    if (usual === null) { const [at, end] = { night: [3, 9], us: [15, 35], date: [12, 24] }[e.k]; return { ...e, at: e.d + at * HOUR, end: e.d + end * HOUR }; }
    let at = e.d + usual;
    if (e.k === "us" && usual < 11 * HOUR) at += DAY;
    if (e.k === "night" && usual >= 12 * HOUR) at -= DAY;
    if (e.k === "date" && !e.done && at <= e.p) at += DAY;
    return { ...e, at, end: at, hour: true, usual: true };
  };
  // News on the same reset, less than 12 hours apart, is 1 reset. The most exact one names it, any of them can say that it has come.
  const slots = [], rank = e => ["timed", "night", "us", "date"].indexOf(e.k);
  for (const e of named.map(place).sort((a, b) => a.at - b.at)) { const slot = slots[slots.length - 1]; if (slot && e.at - slot.from < 12 * HOUR) slot.of.push(e); else slots.push({ from: e.at, of: [e] }); }
  const resets = slots.map(({ of }) => { of.sort((a, b) => rank(a) - rank(b) || !!a.n.en - !!b.n.en || b.n.direct - a.n.direct || b.p - a.p); return { ...of[0], n: (of.find(e => !e.n.en) ?? of[0]).n, done: of.some(e => e.done) }; });   // a tap opens a Russian note where there is one
  for (const n of news) { const by = n.by ?? (n.done ? n.at : Infinity); if (by > now) continue; const it = resets.filter(e => e.at <= by + HOUR && by - e.at < 36 * HOUR).sort((a, b) => b.at - a.at)[0]; if (it) it.done = true; else resets.push({ n, at: by, end: by, done: true }); }
  resets.sort((a, b) => a.end - b.end);
  const last = resets.filter(e => e.end <= now).pop(), next = resets.find(e => e.end > now), daily = news.find(n => n.daily && now - n.at < 3 * DAY);
  const final = news.find(n => n.last && now - n.at < 14 * DAY), isFinal = e => !!final && e.at - final.at < 36 * HOUR;   // "the last one for now", until a later reset comes up
  const value = e => dateOf(dayOf(e.at, zone)), hour = e => (e.hour ? "≈ " + formatOf(LANG, { hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: zone }).format(new Date(e.at)) : null);
  const past = last && !last.usual ? hour(last) : null, before = last ? { value: value(last), hour: past, done: last.done } : null;   // the usual hour is a guess for what comes, no fact on what was
  const coming = (label, e) => { const left = dayOf(e.at, zone) - dayOf(now, zone), soon = e.hour ? wait(e.at - now) : left <= 0 ? "сегодня" : left === 1 ? "завтра" : "через " + plural(left, "день", "дня", "дней");
    return { all, label, value: value(e), hour: hour(e), usual: !!e.usual, sub: "час не назван", notes: e.usual ? [soon + " · обычное время", soon] : [soon], before, url: e.n.url, at: e.end, final: isFinal(e) }; };
  if (next) return coming("Сброс обещан", next);
  if (daily && usual !== null && !news.some(n => (n.open || n.last) && n.at >= daily.at)) { const first = nearest(new Date(now + MSK).getUTCDate(), new Date(now + MSK).getUTCMonth(), now) + usual; const at = first > now ? first : first + DAY; return coming("Возможен сброс", { n: daily, at, end: at, hour: true, usual: true }); }
  const fresh = news.find(n => n.soon || n.done);
  if (fresh && !fresh.done && now - fresh.at < 2 * DAY && (!last || fresh.at > last.end + (fresh.en && !AHEAD.test(fresh.title) ? 12 * HOUR : 0)) && !fresh.ev?.length && !fresh.open && !fresh.last) return { all, label: "Сброс обещан", value: fresh.daily ? "Ежедневно" : "Скоро", hour: null, sub: "час не назван", notes: [], before, url: fresh.url };
  if (last) return { all, label: last.done ? "Сброс прошёл" : "Был обещан", value: value(last), hour: past, sub: "час не назван", notes: isFinal(last) ? ["пока последний", "последний"] : ["новый не обещан", "нового нет"], final: isFinal(last), before: null, url: last.n.url };
  return { all, label: "Сброс ChatGPT", value: ctx.state.loaded ? "Не обещан" : "Загрузка", hour: null, sub: ctx.state.loaded ? "за 30 дней" : "новостей", notes: [], before: null, url: all[0]?.url };
};
widget = {
  initialState: { items: [], loaded: 0 }, refreshMinutes: 30,
  settings: {
    ground: { title: "Цвет виджета", type: "list", choices: [...Object.keys(GROUNDS), OWN], default: "Красный" },
    hue: { title: "Свой: оттенок", type: "slider", min: 0, max: 360, step: 5, default: 210 },
    full: { title: "Свой: насыщенность, %", type: "slider", min: 0, max: 100, step: 5, default: 80 },
    bright: { title: "Свой: яркость, %", type: "slider", min: 0, max: 100, step: 5, default: 60 },
    plates: { title: "Цвет плашек", type: "list", choices: Object.keys(PLATES), default: "Тёмно-синий" },
  },
  leftOut: { small: ["refresh"], tall: ["refresh"], wide: ["refresh"] },
  async load(ctx) {
    const none = e => { console.log("news", e.message); return null; }, [google, english, papers] = await Promise.all([fromNews(NEWS).catch(none), fromNews(NEWS_EN).catch(none), fromPapers()]), own = new Set(papers.map(n => plainKey(n.title)));
    const got = [...papers, ...(google ?? (papers.length || english ? [] : await fromBackup())).filter(n => !own.has(plainKey(n.title))), ...(english ?? []).map(n => ({ ...n, us: true }))];
    const seen = new Set(), dayIn = n => dayOf(n.at, ctx.timeZone);
    const notes = got.filter(n => n.title && n.at > ctx.now - 30 * DAY && (n.us || (ABOUT.test(n.title) && LIMITS.test(n.title) && (!ADVICE.test(n.title) || TOLD.test(n.title)))))
      .sort((a, b) => b.at - a.at).filter(n => { const key = plainKey(n.title); return !seen.has(key) && seen.add(key); })
      .map(({ text, changed, us, ...n }) => ({ ...n, title: n.title.slice(0, 200), site: n.site.slice(0, 40), us, long: !text && n.title.length > 90, ...readNote({ ...n, text, changed }) })).filter(n => !n.us || (n.en && n.reset));
    const ours = notes.filter(n => !n.us).filter((n, i, all) => !n.long || !all.some(o => o.title.length <= 90 && o.reset === n.reset && dayIn(o) === dayIn(n))).slice(0, 24);   // a very long headline goes if a short one says the same that day
    // Of the English ones the list shows 1 a day, if it says that a reset has come or is the last one, or if no Russian one tells of a reset that day. The date uses them all.
    const days = new Set(), theirs = notes.filter(n => n.us).slice(0, 12).sort((a, b) => b.last - a.last || b.done - a.done || b.at - a.at)
      .map(n => { const day = dayIn(n), mute = days.has(day) || !(n.last || n.done || !ours.some(o => o.reset && dayIn(o) === day)); if (!mute) days.add(day); return { ...n, mute }; });
    const items = [...ours, ...theirs].sort((a, b) => b.at - a.at).map(({ us, long, ...n }) => n);
    const known = Object.fromEntries(ctx.state.items.filter(n => n.direct).map(n => [plainKey(n.title), n.url])), had = new Set(ctx.state.items.map(n => n.title));
    if (items.some(n => !n.url) && (items.some(n => !had.has(n.title)) || ctx.now - (ctx.state.linksAt ?? 0) > 3 * HOUR)) { Object.assign(known, await directLinks()); ctx.state.linksAt = ctx.now; }
    ctx.state.items = items.map(({ home, ...n }) => { const url = n.url ?? known[plainKey(n.title)]; return { ...n, direct: !!url, url: url ?? searchOf({ ...n, home }) }; });
    ctx.state.loaded = ctx.now;
  },
  timeline(ctx) {   // each half hour of the wait, the moment itself, the next midnight
    const f = facts(ctx), halves = f.at && f.hour ? Array.from({ length: 72 }, (_, k) => ({ at: f.at - (k + 0.5) * HALF + 1000, state: {} })).filter(e => e.at > ctx.now).slice(-5) : [];
    return [...halves, ...midnights(ctx.now, 1), ...(f.at ? [{ at: f.at + 60000, state: {} }] : [])].filter(e => e.at > ctx.now).sort((a, b) => a.at - b.at).filter((e, i, all) => !i || e.at > all[i - 1].at);
  },
  actions: { async refresh(ctx) { await widget.load(ctx); } },
  lockScreen: {
    circular: ctx => { const f = facts(ctx), dated = /\d/.test(f.value), [a, b] = dated ? f.value.split(" ") : ["Сброс", f.value === "Скоро" ? "скоро" : ctx.state.loaded && !f.url ? "нет" : null];
      return Box(M.fillMaxSize().padding(8).semantics({ contentDescription: "ChatGPT. " + f.label + ": " + f.value + " " + (f.hour ?? "") }), { contentAlignment: Alignment.Center },
        Column({ horizontalAlignment: Alignment.CenterHorizontally }, ctx.height >= 66 ? Icon("arrowClockwise", M.size(12)) : null, Text(a, { fontSize: dated ? 18 : 11, fontWeight: 700, lineHeight: dated ? 20 : 14, maxLines: 1 }), b ? Text(b, { fontSize: 11, lineHeight: 13, maxLines: 1 }) : null)); },
    rectangular: ctx => { const f = facts(ctx), slim = ctx.width < 150;
      return Column(M.fillMaxSize().padding({ start: 18, end: 10, vertical: 6 }), { verticalArrangement: Arrangement.Center },
        Text(slim ? brief(f.label) : f.label, { fontSize: 12, maxLines: 1 }), Text(f.value + (f.hour && !slim ? ", " + f.hour.slice(2) : ""), { fontSize: 15, fontWeight: 700, maxLines: 1 })); },
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, E = edge(ctx), w = W - 2 * E, flat = H < 160, small = ctx.size === "small", wide = ctx.size === "wide", f = facts(ctx), K = paletteOf(ctx), fs = ctx.fontScale;
    const long = text => [...text].reduce((a, c) => a + (/[A-ZА-ЯЁШЩЖМЮ%@]/.test(c) ? 0.72 : /[шщжмюыфmw]/.test(c) ? 0.8 : /[ .,:;()ilj|«»-]/.test(c) ? 0.36 : 0.57), 0) * 13 * ctx.fontScale;
    const refresh = IconButton(M.size(20).requiredSize(32), { onClick: action("refresh") }, Icon("arrowClockwise", M.size(20), { tint: K.soft, contentDescription: "Обновить" }));
    const big = (room, most) => say(f.value, heroSize(f.value, room, most), Bold, K.ink);
    // The hour stands out in white on a dark blue plate. With none, the words say so.
    const plate = (text, side, top) => Box(M.background(K.accent, RoundedCornerShape(8)).padding({ horizontal: side, vertical: top }), text);
    const time = room => (f.hour ? plate(say(f.hour, 20, Bold, K.onAccent), 8, H < 190 ? 1 : 2) : say(room < 110 ? "без часа" : f.sub, 13, Normal, K.soft));
    const times = f.usual && w >= 130 * fs ? Row({ verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(6) }, plate(say(f.hour, 17, Bold, K.onAccent), 6, 2), say("обычно", 13, Normal, K.soft)) : null, label = say(long(f.label) <= (flat || (wide && H < 190) ? w * 0.52 : w) * 0.96 ? f.label : brief(f.label), 13, SemiBold, K.soft);   // an hour that the news does not name is the usual one, and says so
    const was = f.before ? (f.before.done ? "прошёл " : "обещали ") + f.before.value : null;
    // The way to the first word on a reset, on a plate of its own.
    const tibo = (high, room = w, m = M.fillMaxWidth(), words = "Посты Тибо", size = room < 130 * fs ? 13 : 15) => Row(m.height(high).background(K.accent, CircleShape).clickable(openUrl(TIBO)).semantics({ contentDescription: "Посты Тибо в X" }), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(4, Alignment.CenterHorizontally) }, say(words, size, SemiBold, K.onAccent), room < 110 * fs && words.length > 4 ? null : Icon("arrowUpRight", M.size(16), { tint: K.onAccent }));
    // The headlines, each a link and each whole. A row on a reset has a dark blue mark, or its date on a dark blue plate.
    // Rows are as high as their titles need. Each screen of the list ends on a whole row: its rows share the spare room.
    const note = (room, most = 13) => { const size = f.hour || most < 15 ? most : 15, t = f.notes.find(t => long(t) * size / 13 <= room * 0.94) ?? f.notes[f.notes.length - 1]; return t ? say(t, long(t) * size / 13 <= room * 0.94 ? size : 13, size > 13 ? SemiBold : Normal, K.ink) : null; };   // how long it is until then
    // Where the first screen has no room for that link, it leads the second.
    const list = (room, first, tooled) => {
      const beside = wide, mark = !beside && w >= 200, tw = w - (beside ? 54 : mark ? 16 : 0), pages = [];
      const need = n => { let lines = 1, x = 0; for (const word of n.title.split(/\s+/)) { const c = long(word); if (c > tw) return Infinity; if (x + c > tw) { lines++; x = 0; } x += c + 5 * ctx.fontScale; } return beside ? Math.max(2, lines) * 17 * ctx.fontScale + 12 : (lines * 17 + 20) * ctx.fontScale + (mark ? 8 : 9); };
      if (tooled) pages.push({ rows: [[null, 48]], sum: 48 });
      for (const n of f.all) { const high = need(n), page = pages[pages.length - 1]; if (high === Infinity) continue; if (page && page.sum + high <= room) { page.rows.push([n, high]); page.sum += high; } else pages.push({ rows: [[n, high]], sum: high }); }
      const rows = pages.flatMap(g => g.rows.map(([n, high]) => ({ n, part: g.sum > room ? 0 : (high + (room - g.sum) / g.rows.length) / room })));
      if (!f.all.length && !first) return Box(M.weight(1).fillMaxWidth().background(K.box, RoundedCornerShape(16)).padding(12), { contentAlignment: Alignment.Center }, say(ctx.state.loaded ? "Новостей нет" : "Новости", 13, SemiBold, K.soft));
      const meta = n => [dateOf(n.day) + " · " + n.site].find(t => long(t) < tw - (mark ? 0 : 12)) ?? dateOf(n.day);
      return LazyColumn(M.weight(1), first ? item({ key: "first" }, first) : null, items(rows, { key: r => r.n?.url ?? "tibo" }, ({ n, part }) => !n ? Box(part ? M.fillMaxWidth().fillParentMaxHeight(part) : M.fillMaxWidth(), { contentAlignment: Alignment.Center }, tibo(40)) :
        Row((part ? M.fillMaxWidth().fillParentMaxHeight(part) : M.fillMaxWidth()).clickable(openUrl(n.url)), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(10) },
          beside ? Column(M.width(44).background(n.reset ? K.accent : K.box, RoundedCornerShape(8)).padding({ start: 6, vertical: 2 }), { verticalArrangement: Arrangement.spacedBy(4) }, dateOf(n.day).split(" ").map((t, i) => say(t, 13, i ? Normal : Bold, n.reset ? K.onAccent : K.soft))) : null,
          mark ? Box(M.size(6, 36).background(n.reset ? K.accent : K.soft, CircleShape)) : null,
          Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(4) }, say(n.title, 13, SemiBold, K.ink, M, { maxLines: 12 }), beside ? null : n.reset && !mark ? plate(say(meta(n), 13, Normal, K.onAccent), 6, 2) : say(meta(n), 13, Normal, K.soft)))));
    };
    // The day opens the news that names it. A reset that is over can do without the word on its hour.
    const open = f.url ? M.fillMaxSize().clickable(openUrl(f.url)) : M.fillMaxSize(), gap = { verticalArrangement: Arrangement.spacedBy(4) }, over = !f.hour && !f.at && f.notes.length > 0; let body;
    if (flat || (wide && (H < 190 || w < 290))) { const cw = w * 0.42; body = Row(open.padding(E), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(16) },
      Column(M.weight(1), gap, label, big(w * 0.5, 34)), Column(M.width(cw), gap, over ? null : time(cw), over || H - 2 * E > 48 * fs + 44 ? note(cw, 17) : null, Spacer(M.height(2)), tibo(32, cw))); }
    else if (small) {
      // Words, hour and button go one under the other. Where a low widget has no room for that, the wait moves beside the hour: the button stays in sight.
      const free = (most, bare) => H - 2 * E - 12 - (19.5 + heroSize(f.value, w, most) * 1.17 + (bare ? 0 : f.hour ? 31.5 : 19.5) + (f.notes.length ? (most / 2) * 1.17 + 4 : 0)) * fs, most = H < 190 || (f.hour && free(34) < 34) ? 28 : 34, bare = over && free(most) < 40;
      const tight = f.hour ? H - E - 34 - (35.1 + heroSize(f.value, w, 28) * 1.17) * fs : 0, low = free(most, bare) < 34 && tight >= 32, high = Math.min(64, w * 0.42, low ? tight : free(most, bare)), B = low ? 16 : E;
      const left = f.notes[f.notes.length - 1] ?? "", spare = w - long(f.hour ?? "") * 17 / 13 - 20 * fs, beside = [left, left.replace("через", "ещё"), left.replace("через ", "")].find(t => long(t) <= spare * 0.94);
      body = Column(M.padding({ start: E, top: E, end: E, bottom: B }), list(H - E - B, Column(f.url ? M.fillMaxWidth().fillParentMaxHeight(1).clickable(openUrl(f.url)) : M.fillMaxWidth().fillParentMaxHeight(1), gap, label, big(w, most),
        ...(low ? [Row({ verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(6) }, plate(say(f.hour, 17, Bold, K.onAccent), 6, 1), beside ? say(beside, 13, SemiBold, K.ink) : null)] : [bare ? null : times ?? time(w), note(w, most / 2)]), Spacer(M.weight(1)), high < 32 ? null : tibo(high)), high < 32)); }
    else if (wide) { const slim = w < 330, soon = f.notes[f.notes.length - 1], top = [...(f.usual ? [soon + " · обычно", soon] : f.notes)].map(t => f.label + " · " + t).find(t => soon && long(t) <= (w - (slim ? 96 : 128)) * 0.94) ?? f.label; body = Column(M.padding(E),
      Row(M.fillMaxWidth(), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(12) },
        Column(M.weight(1), gap, say(top, 13, SemiBold, K.soft), Row({ verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(10) }, big(w * 0.4, 28), slim && f.hour ? plate(say(f.hour, 17, Bold, K.onAccent), 6, 2) : time(slim ? 100 : w))),
        tibo(40, w, M.width(84), "Тибо"), slim ? null : refresh),
      Spacer(M.height(8)), list(H - 2 * E - 8 - 52 * fs)); }
    else { const roomy = w > 200, side = w >= 325 && f.hour, bar = roomy ? 44 : 36;
      const head = roomy ? Column(gap, Row(M.fillMaxWidth(), { verticalAlignment: mid }, say(f.label + (w > 300 ? (f.final && f.at ? " · пока последний" : " · ChatGPT") : ""), 13, SemiBold, K.soft, M.weight(1)), refresh),
          Row({ verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(12) }, big(w * 0.55, 34), time(w), side ? Column(gap, note(100), f.usual ? say("обычно", 13, Normal, K.soft) : null) : null), side ? null : note(w))
        : Column(gap, label, big(w, 34), over ? null : times ?? time(w), note(w, 17));
      const past = f.before && (roomy || (H >= 480 && w >= 130)) ? Row(M.fillMaxWidth().padding({ top: 10 }).background(K.box, RoundedCornerShape(16)).padding({ horizontal: 12, vertical: 10 }), { horizontalArrangement: Arrangement.SpaceBetween },
        say(w > 300 ? (f.before.done ? "Прошлый сброс прошёл" : "Прошлый был обещан") : roomy ? (f.before.done ? "Прошёл" : "Обещали") : was, 13, Normal, K.soft), roomy ? say(f.before.value + (f.before.hour ? ", " + f.before.hour.slice(2) : ""), 13, SemiBold, K.ink) : null) : null;
      body = Column(M.padding(E), head, past, Box(M.padding({ top: 10 }), tibo(bar)), Spacer(M.height(8)), list(H - 2 * E - bar - 18 - ((roomy ? 66 : over ? 75 : times ? 87 : 90) + (side || !f.notes.length ? 0 : roomy ? 20 : 25) + (past ? 17 : 0)) * fs - (past ? 30 : 0))); }
    return Surface({ color: K.ground, contentColor: K.ink }, body);
  },
};

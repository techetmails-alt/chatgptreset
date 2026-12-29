// When OpenAI resets the limits of ChatGPT and Codex: the day and hour that the news names, how long that is, the reset before it, the headlines.
const QUERY = "(ChatGPT OR Codex OR OpenAI) (лимиты OR лимитов OR лимит) when:30d";
const NEWS = "https://news.google.com/rss/search?hl=ru&gl=RU&ceid=RU:ru&q=" + encodeURIComponent(QUERY);
const BACKUP = "https://hn.algolia.com/api/v1/search_by_date?query=codex%20limits&tags=story&hitsPerPage=50";
const LINKS = ["https://www.bing.com/news/search?setlang=ru&cc=ru&q=%D1%81%D0%B1%D1%80%D0%BE%D1%81%20%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D0%BE%D0%B2%20Codex", "https://www.bing.com/news/search?setlang=ru&cc=ru&q=%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D1%8B%20ChatGPT"];
// Two papers that give the whole text of a note, where the hour stands, with its own address.
const ROZETKED = "https://rozetked.me/search?q=%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D1%8B%20Codex";
const GEEK = "https://the-geek.ru/wp-json/wp/v2/posts?search=%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D1%8B%20Codex&per_page=4&_fields=link,title,date_gmt,modified_gmt,content";
const LANG = "ru";
const ABOUT = /chatgpt|codex|openai|gpt/i, LIMITS = /лимит|квот|сброс|сбрас|limit|quota|reset/i, RESET = /^(?!.*как работа).*(сброс|сбрас|обнул|восстанов|reset)/i;

const M = Modifier, { Normal, SemiBold, Bold } = FontWeight, mid = Alignment.CenterVertically;
const K = { ground: ColorProvider("#910015", "#64040C"), ink: ColorProvider("#FFFFFF", "#FFFFFF"), soft: ColorProvider("#EAC7CC", "#D5B9BC"), box: ColorProvider("#76000F", "#4B0107"), accent: ColorProvider("#00067E", "#00067E"), onAccent: ColorProvider("#FFFFFF", "#FFFFFF"), track: ColorProvider("#AE2C3E", "#90454C") };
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

const plural = (n, one, few, many) => n + " " + (n % 10 === 1 && n % 100 !== 11 ? one : n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 12 || n % 100 > 14) ? few : many);
const dateOf = day => sayDay(day, LANG, { month: "short", day: "numeric" });

const plain = s => String(s ?? "").replace(/<!\[CDATA\[|\]\]>/g, "").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&#39;|&apos;/g, "'").replace(/&nbsp;|\u00A0/g, " ").replace(/&amp;/g, "&").trim();
const part = (xml, tag) => plain((xml.match(new RegExp("<" + tag + "(?: [^>]*)?>([\\s\\S]*?)</" + tag + ">")) || [])[1]);

async function fromNews() {
  const r = await fetch(NEWS);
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
const DONE = /сбросила|обнулила|восстановила|обнуляет|обнуляют/i, CAME = /состоял|случил|заверш|прош[её]л|сбросила|обнулила|восстановила|о восстановлении|восстановлен/i, DAILY = /ежедневн|кажд(ый|ые) (день|сутки)/i;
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
const isOpen = text => sentences(text ?? "").some(s => /сброс|ресет/i.test(s) && /неизвестн|не планиру/i.test(s) && !/врем|час/i.test(s));   // "whether there will be another one is not known"

const HALF = HOUR / 2;   // the wait goes down by half hours: "через 13,5 ч"
const wait = ms => (ms < HALF / 2 ? "вот-вот" : ms < 1.5 * HALF ? "через 30 мин" : ms < 2.5 * HALF ? "через час" : ms < 36 * HOUR ? "через " + String(Math.round(ms / HALF) / 2).replace(".", ",") + " ч" : "через " + plural(Math.round(ms / DAY), "день", "дня", "дней"));

// What each size says: the promised reset, else the one to expect while they are daily, else the last one.
const facts = ctx => {
  const now = ctx.now, zone = ctx.timeZone, all = ctx.state.items.map(n => ({ ...n, day: dayOf(n.at, zone) })), news = all.filter(n => n.reset && n.at <= now);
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
  const resets = slots.map(({ of }) => ({ ...of.sort((a, b) => rank(a) - rank(b) || b.n.direct - a.n.direct || b.p - a.p)[0], done: of.some(e => e.done) }));
  for (const n of news.filter(n => DONE.test(n.title))) { const it = resets.filter(e => e.at <= n.at + HOUR && n.at - e.at < 36 * HOUR).sort((a, b) => b.at - a.at)[0]; if (it) it.done = true; else resets.push({ n, at: n.at, end: n.at, done: true }); }
  resets.sort((a, b) => a.end - b.end);
  const last = resets.filter(e => e.end <= now).pop(), next = resets.find(e => e.end > now), daily = news.find(n => n.daily && now - n.at < 3 * DAY);
  const value = e => dateOf(dayOf(e.at, zone)), hour = e => (e.hour ? "≈ " + formatOf(LANG, { hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: zone }).format(new Date(e.at)) : null);
  const past = last && !last.usual ? hour(last) : null, before = last ? { value: value(last), hour: past, done: last.done } : null;   // the usual hour is a guess for what comes, no fact on what was
  const coming = (label, e) => { const left = dayOf(e.at, zone) - dayOf(now, zone), soon = e.hour ? wait(e.at - now) : left <= 0 ? "сегодня" : left === 1 ? "завтра" : "через " + plural(left, "день", "дня", "дней");
    return { all, label, value: value(e), hour: hour(e), usual: !!e.usual, sub: "час не назван", notes: e.usual ? [soon + " · обычное время", soon] : [soon], before, url: e.n.url, at: e.end }; };
  if (next) return coming("Сброс обещан", next);
  if (daily && usual !== null && !news.some(n => n.open && n.at >= daily.at)) { const first = nearest(new Date(now + MSK).getUTCDate(), new Date(now + MSK).getUTCMonth(), now) + usual; const at = first > now ? first : first + DAY; return coming("Ждём сброс", { n: daily, at, end: at, hour: true, usual: true }); }
  const fresh = news[0];
  if (fresh && now - fresh.at < 2 * DAY && (!last || fresh.at > last.end) && !fresh.ev?.length && !fresh.open && !DONE.test(fresh.title)) return { all, label: "Сброс обещан", value: fresh.daily ? "Ежедневно" : "Скоро", hour: null, sub: "час не назван", notes: [], before, url: fresh.url };
  if (last) return { all, label: last.done ? "Сброс прошёл" : "Был обещан", value: value(last), hour: past, sub: "час не назван", notes: ["новый не обещан", "нового нет"], before: null, url: last.n.url };
  return { all, label: "Сброс ChatGPT", value: ctx.state.loaded ? "Не обещан" : "Загрузка", hour: null, sub: ctx.state.loaded ? "за 30 дней" : "новостей", notes: [], before: null, url: all[0]?.url };
};

widget = {
  initialState: { items: [], loaded: 0 }, refreshMinutes: 30, leftOut: { small: ["refresh"], tall: ["refresh"], wide: ["refresh"] },
  async load(ctx) {
    const [google, papers] = await Promise.all([fromNews().catch(e => null), fromPapers()]), own = new Set(papers.map(n => plainKey(n.title)));
    const got = [...papers, ...(google ?? (papers.length ? [] : await fromBackup())).filter(n => !own.has(plainKey(n.title)))];
    const seen = new Set();
    const items = got.filter(n => n.title && n.at > ctx.now - 30 * DAY && ABOUT.test(n.title) && LIMITS.test(n.title))
      .sort((a, b) => b.at - a.at).filter(n => { const key = plainKey(n.title); return !seen.has(key) && seen.add(key); })
      .map(n => ({ ...n, title: n.title.slice(0, 200), site: n.site.slice(0, 40), reset: RESET.test(n.title) }))
      .filter((n, i, all) => n.text || n.title.length <= 90 || !all.some(o => o.title.length <= 90 && o.reset === n.reset && dayOf(o.at, ctx.timeZone) === dayOf(n.at, ctx.timeZone)))   // a very long headline goes if a short one says the same that day
      .slice(0, 24).map(({ text, changed, ...n }) => (n.reset ? { ...n, ev: eventsOf({ ...n, text, changed }), daily: DAILY.test(n.title + " " + (text ?? "")), open: isOpen(text) } : n));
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
        Text(f.label, { fontSize: 12, maxLines: 1 }), Text(f.value + (f.hour && !slim ? ", " + f.hour.slice(2) : ""), { fontSize: 15, fontWeight: 700, maxLines: 1 })); },
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, E = edge(ctx), w = W - 2 * E, flat = H < 160, small = ctx.size === "small", wide = ctx.size === "wide", f = facts(ctx);
    const refresh = IconButton(M.size(20).requiredSize(32), { onClick: action("refresh") }, Icon("arrowClockwise", M.size(20), { tint: K.soft, contentDescription: "Обновить" }));
    const big = (room, most) => say(f.value, heroSize(f.value, room, most), Bold, K.ink);

    // The hour stands out in white on a dark blue plate. With none, the words say so.
    const plate = (text, side, top) => Box(M.background(K.accent, RoundedCornerShape(8)).padding({ horizontal: side, vertical: top }), text);
    const time = room => (f.hour ? plate(say(f.hour, 20, Bold, K.onAccent), 8, H < 190 ? 1 : 2) : say(room < 110 ? "без часа" : f.sub, 13, Normal, K.soft));
    const label = say(f.label, 13, SemiBold, K.soft);
    const was = f.before ? (f.before.done ? "прошёл " : "обещали ") + f.before.value : null;
    // The headlines, each a link and each whole. A row on a reset has a dark blue mark, or its date on a dark blue plate.
    // Rows are as high as their titles need. Each screen of the list ends on a whole row: its rows share the spare room.
    const long = text => [...text].reduce((a, c) => a + (/[A-ZА-ЯЁШЩЖМЮ%@]/.test(c) ? 0.72 : /[шщжмюыфmw]/.test(c) ? 0.8 : /[ .,:;()ilj|«»-]/.test(c) ? 0.36 : 0.57), 0) * 13 * ctx.fontScale;
    const note = (room, size = 13) => { const t = f.notes.find(t => long(t) * size / 13 <= room) ?? f.notes[f.notes.length - 1]; return t ? say(t, long(t) * size / 13 <= room ? size : 13, size > 13 ? SemiBold : Normal, K.ink) : null; };   // how long it is until then
    const list = (room, first) => {
      const beside = wide, mark = !beside && w >= 200, tw = w - (beside ? 54 : mark ? 16 : 0), pages = [];
      const need = n => { let lines = 1, x = 0; for (const word of n.title.split(/\s+/)) { const c = long(word); if (c > tw) return Infinity; if (x + c > tw) { lines++; x = 0; } x += c + 5 * ctx.fontScale; } return beside ? Math.max(2, lines) * 17 * ctx.fontScale + 12 : (lines * 17 + 20) * ctx.fontScale + (mark ? 8 : 13); };
      for (const n of f.all) { const high = need(n), page = pages[pages.length - 1]; if (high === Infinity) continue; if (page && page.sum + high <= room) { page.rows.push([n, high]); page.sum += high; } else pages.push({ rows: [[n, high]], sum: high }); }
      const rows = pages.flatMap(g => g.rows.map(([n, high]) => ({ n, part: g.sum > room ? 0 : (high + (room - g.sum) / g.rows.length) / room })));
      if (!rows.length && !first) return Box(M.weight(1).fillMaxWidth().background(K.box, RoundedCornerShape(16)).padding(12), { contentAlignment: Alignment.Center }, say(ctx.state.loaded ? "Новостей нет" : "Новости", 13, SemiBold, K.soft));
      const meta = n => [dateOf(n.day) + " · " + n.site].find(t => long(t) < tw - (mark ? 0 : 12)) ?? dateOf(n.day);
      return LazyColumn(M.weight(1), first ? item({ key: "first" }, first) : null, items(rows, { key: r => r.n.url }, ({ n, part }) =>
        Row((part ? M.fillMaxWidth().fillParentMaxHeight(part) : M.fillMaxWidth()).clickable(openUrl(n.url)), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(10) },
          beside ? Column(M.width(44).background(n.reset ? K.accent : K.box, RoundedCornerShape(8)).padding({ start: 6, vertical: 2 }), { verticalArrangement: Arrangement.spacedBy(4) }, dateOf(n.day).split(" ").map((t, i) => say(t, 13, i ? Normal : Bold, n.reset ? K.onAccent : K.soft))) : null,
          mark ? Box(M.size(6, 36).background(n.reset ? K.accent : K.soft, CircleShape)) : null,
          Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(4) }, say(n.title, 13, SemiBold, K.ink, M, { maxLines: 12 }), beside ? null : n.reset && !mark ? plate(say(meta(n), 13, Normal, K.onAccent), 6, 2) : say(meta(n), 13, Normal, K.soft)))));
    };

    const open = f.url ? M.fillMaxSize().clickable(openUrl(f.url)) : M.fillMaxSize(), gap = { verticalArrangement: Arrangement.spacedBy(4) };   // the day opens the news that names it
    let body;
    if (flat || (wide && (H < 190 || w < 290))) body = Row(open.padding(E), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(16) },
      Column(M.weight(1), gap, label, big(w * 0.5, 34)), Column(M.width(w * 0.42), gap, time(w * 0.42), H >= 130 ? note(w * 0.42, 17) : null, say("ChatGPT", 13, Normal, K.soft)));
    else if (small) { const roomy = H - 2 * E >= 150 * ctx.fontScale, extra = f.usual ? "обычное время" : was;
      body = Column(M.padding(E), list(H - 2 * E, Column((f.url ? M.fillMaxWidth().fillParentMaxHeight(1).clickable(openUrl(f.url)) : M.fillMaxWidth().fillParentMaxHeight(1)),
        label, Spacer(M.height(4)), big(w, H < 190 ? 28 : 34), Spacer(M.height(4)), time(w), Spacer(M.height(4)), note(w, H < 190 ? 13 : 17), Spacer(M.weight(1)), Column(gap, roomy && w >= 118 && extra ? say(extra, 13, Normal, K.soft) : null, say(w < 118 ? "ChatGPT" : "Лимиты ChatGPT", 13, Normal, K.soft))))); }
    else if (wide) body = Column(M.padding(E),
      Row(M.fillMaxWidth(), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(12) }, big(w * 0.4, 28), f.usual ? Column(gap, time(w), say("обычно", 17, Normal, K.soft)) : time(w),
        Column(M.weight(1), { ...gap, horizontalAlignment: Alignment.End }, label, note(90)), refresh),
      Spacer(M.height(8)), list(H - 2 * E - (f.usual ? 60 : 44)));
    else { const roomy = w > 200, side = w >= 325 && f.hour;
      const head = roomy ? Column(gap, Row(M.fillMaxWidth(), { verticalAlignment: mid }, say(f.label + (w > 300 ? " · ChatGPT" : ""), 13, SemiBold, K.soft, M.weight(1)), refresh),
          Row({ verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(12) }, big(w * 0.55, 34), time(w), side ? Column(gap, note(100), f.usual ? say("обычно", 13, Normal, K.soft) : null) : null), side ? null : note(w))
        : Column(gap, label, big(w, 34), time(w), note(w, 17), f.usual ? say(w < 130 * ctx.fontScale ? "обычно" : "обычное время", 17, Normal, K.soft) : null);
      const past = f.before && (roomy || (H >= 480 && w >= 130)) ? Row(M.fillMaxWidth().padding({ top: 10 }).background(K.box, RoundedCornerShape(16)).padding({ horizontal: 12, vertical: 10 }), { horizontalArrangement: Arrangement.SpaceBetween },
        say(w > 300 ? (f.before.done ? "Прошлый сброс прошёл" : "Прошлый был обещан") : roomy ? (f.before.done ? "Прошёл" : "Обещали") : was, 13, Normal, K.soft), roomy ? say(f.before.value + (f.before.hour ? ", " + f.before.hour.slice(2) : ""), 13, SemiBold, K.ink) : null) : null;
      body = Column(M.padding(E), head, past, Spacer(M.height(8)), list(H - 2 * E - ((roomy ? 66 : 94) + (side || !f.notes.length ? 0 : roomy ? 20 : f.usual ? 50 : 25) + (past ? 17 : 0)) * ctx.fontScale - (past ? 30 : 0) - 8)); }
    return Surface({ color: K.ground, contentColor: K.ink }, body);
  },
};

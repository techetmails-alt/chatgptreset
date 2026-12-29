// When OpenAI resets the limits of ChatGPT and Codex: the day and hour that the headlines name, the reset before it, the headlines.
const QUERY = "(ChatGPT OR Codex OR OpenAI) (лимиты OR лимитов OR лимит) when:30d";
const NEWS = "https://news.google.com/rss/search?hl=ru&gl=RU&ceid=RU:ru&q=" + encodeURIComponent(QUERY);
const BACKUP = "https://hn.algolia.com/api/v1/search_by_date?query=codex%20limits&tags=story&hitsPerPage=50";
const LINKS = ["https://www.bing.com/news/search?setlang=ru&cc=ru&q=%D1%81%D0%B1%D1%80%D0%BE%D1%81%20%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D0%BE%D0%B2%20Codex", "https://www.bing.com/news/search?setlang=ru&cc=ru&q=%D0%BB%D0%B8%D0%BC%D0%B8%D1%82%D1%8B%20ChatGPT"];
const LANG = "ru";
const ABOUT = /chatgpt|codex|openai|gpt/i, LIMITS = /лимит|квот|сброс|сбрас|limit|quota|reset/i, RESET = /^(?!.*как работа).*(сброс|сбрас|обнул|восстанов|reset)/i;

const M = Modifier, { Normal, SemiBold, Bold } = FontWeight, mid = Alignment.CenterVertically;
const K = { ground: ColorProvider("#9E0117", "#69040D"), ink: ColorProvider("#FFFFFF", "#FFFFFF"), soft: ColorProvider("#EAC7CC", "#D5B9BC"), box: ColorProvider("#810010", "#4F0107"), accent: ColorProvider("#FFD57B", "#FFD57B"), onAccent: ColorProvider("#69040D", "#69040D"), track: ColorProvider("#AE2C3E", "#90454C") };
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
const searchOf = n => "https://duckduckgo.com/?q=" + encodeURIComponent(n.title.split(/\s+/).slice(0, 9).join(" ") + (n.home ? " site:" + n.home.replace(/^www\./, "") : ""));

async function fromBackup() {
  const r = await fetch(BACKUP);
  if (!r.ok) throw new Error("backup " + r.status);
  return (await r.json()).hits.map(h => ({ title: plain(h.title), site: "Hacker News", url: "https://news.ycombinator.com/item?id=" + h.objectID, at: h.created_at_i * 1000 }));
}

// The day and hour of a reset, out of its headline: "28 декабря в 03:00 мск", "до 03:00 21 декабря", "к утру 27 декабря". Hours in Russian news are Moscow time (UTC+3).
const MONTHS = ["января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря"], HOUR = 3600000, MSK = 3 * HOUR;
const DONE = /сбросила|обнулила|восстановила|обнуляет|обнуляют/i, DAILY = /ежедневн|кажд(ый|ые) (день|сутки)/i;
const eventOf = n => {
  const d = n.title.match(new RegExp("(\\d{1,2}) (" + MONTHS.join("|") + ")", "i")), t = n.title.match(/(?:^|\D)([01]?\d|2[0-3]):([0-5]\d)(?!\d)/), clock = t ? t[1] * HOUR + t[2] * 60000 : null;
  if (d) {
    const year = new Date(n.at + MSK).getUTCFullYear(), day = [year - 1, year, year + 1].map(y => Date.UTC(y, MONTHS.indexOf(d[2].toLowerCase()), +d[1])).sort((a, b) => Math.abs(a - n.at) - Math.abs(b - n.at))[0];
    return { n, timed: !!t, clock, at: day - MSK + (clock ?? 12 * HOUR), end: day - MSK + (clock ?? DAY) };   // with no hour it can come until the end of that day
  }
  if (t) { const day = Math.floor((n.at + MSK) / DAY) * DAY - MSK + clock, at = day > n.at ? day : day + DAY; return { n, timed: true, clock, at, end: at }; }
  return DONE.test(n.title) ? { n, timed: false, clock: null, at: n.at, end: n.at } : null;
};

// What each size says: the promised reset, else the one to expect while they are daily, else the last one.
const facts = ctx => {
  const now = ctx.now, zone = ctx.timeZone, all = ctx.state.items.map(n => ({ ...n, day: dayOf(n.at, zone) })), news = all.filter(n => n.reset && n.at <= now), events = news.map(eventOf).filter(Boolean);
  const day = e => dateOf(dayOf(e.at, zone)), hour = e => (e.timed ? "≈ " + formatOf(LANG, { hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: zone }).format(new Date(e.at)) : null);
  const best = (list, sign) => list.sort((a, b) => sign * (a.end - b.end) || b.timed - a.timed || b.n.direct - a.n.direct)[0];
  const last = best(events.filter(e => e.end <= now), -1), next = best(events.filter(e => e.end > now), 1), daily = news.find(n => DAILY.test(n.title) && now - n.at < 3 * DAY), known = best(events.filter(e => e.timed && now - e.at < 7 * DAY), -1);
  const before = last ? { value: day(last), hour: hour(last) } : null, say = (label, e, before) => ({ all, label, value: day(e), hour: hour(e), sub: "час не назван", before, url: e.n.url, at: e.end });
  if (next) return say("Сброс обещан", next, before);
  if (daily && known) { const at = known.at + Math.ceil((now + 1 - known.at) / DAY) * DAY; return say("Ждём сброс", { n: daily, timed: true, at, end: at }, before); }
  const fresh = news[0];
  if (fresh && now - fresh.at < 2 * DAY && (!last || fresh.at > last.end) && !eventOf(fresh)) return { all, label: "Сброс обещан", value: daily ? "Ежедневно" : "Скоро", hour: null, sub: "час не назван", before, url: fresh.url };
  if (last) return { ...say("Сброс был", last, null), at: null };
  return { all, label: "Сброс ChatGPT", value: ctx.state.loaded ? "Не обещан" : "Загрузка", hour: null, sub: ctx.state.loaded ? "за 30 дней" : "новостей", before: null, url: all[0]?.url };
};

widget = {
  initialState: { items: [], loaded: 0 }, refreshMinutes: 30, leftOut: { small: ["refresh"], tall: ["refresh"], wide: ["refresh"] },
  async load(ctx) {
    let got;
    try { got = await fromNews(); } catch (e) { got = await fromBackup(); }
    const seen = new Set();
    const items = got.filter(n => n.title && n.at > ctx.now - 30 * DAY && ABOUT.test(n.title) && LIMITS.test(n.title))
      .sort((a, b) => b.at - a.at).filter(n => { const key = n.title.toLowerCase(); return !seen.has(key) && seen.add(key); })
      .slice(0, 40).map(n => ({ ...n, title: n.title.slice(0, 200), site: n.site.slice(0, 40), reset: RESET.test(n.title) }))
      .filter((n, i, all) => n.title.length <= 90 || !all.some(o => o.title.length <= 90 && o.reset === n.reset && dayOf(o.at, ctx.timeZone) === dayOf(n.at, ctx.timeZone)));   // a very long headline goes if a short one says the same that day
    const known = Object.fromEntries(ctx.state.items.filter(n => n.direct).map(n => [plainKey(n.title), n.url])), had = new Set(ctx.state.items.map(n => n.title));
    if (items.some(n => !n.url) && (items.some(n => !had.has(n.title)) || ctx.now - (ctx.state.linksAt ?? 0) > 3 * HOUR)) { Object.assign(known, await directLinks()); ctx.state.linksAt = ctx.now; }
    ctx.state.items = items.map(({ home, ...n }) => { const url = n.url ?? known[plainKey(n.title)]; return { ...n, direct: !!url, url: url ?? searchOf({ ...n, home }) }; });
    ctx.state.loaded = ctx.now;
  },
  timeline(ctx) { const next = facts(ctx).at, turns = next ? [0, 1, 2].map(i => ({ at: next + i * DAY + 60000, state: {} })) : [];
    return [...midnights(ctx.now), ...turns].filter(e => e.at > ctx.now).sort((a, b) => a.at - b.at).filter((e, i, all) => !i || e.at > all[i - 1].at).slice(0, 4); },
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

    // The hour stands out in amber. With none, the words say so.
    const time = room => (f.hour ? say(f.hour, 20, Bold, K.accent) : say(room < 110 ? "без часа" : f.sub, 13, Normal, K.soft));
    const label = say(f.label, 13, SemiBold, K.soft);
    const was = f.before ? "был " + f.before.value : "ChatGPT, Codex";
    // The headlines, each a link and each whole. The mark of a row on a reset is amber.
    // Rows are as high as their titles need. Each screen of the list ends on a whole row: its rows share the spare room.
    const long = text => [...text].reduce((a, c) => a + (/[A-ZА-ЯЁШЩЖМЮ%@]/.test(c) ? 0.72 : /[шщжмюыфmw]/.test(c) ? 0.8 : /[ .,:;()ilj|«»-]/.test(c) ? 0.36 : 0.57), 0) * 13 * ctx.fontScale;
    const list = (room, first) => {
      const beside = wide, mark = !beside && w >= 200, tw = w - (beside ? 46 : mark ? 16 : 0), pages = [];
      const need = n => { let lines = 1, x = 0; for (const word of n.title.split(/\s+/)) { const c = long(word); if (c > tw) return Infinity; if (x + c > tw) { lines++; x = 0; } x += c + 5 * ctx.fontScale; } return beside ? Math.max(2, lines) * 17 * ctx.fontScale + 8 : (lines * 17 + 20) * ctx.fontScale + 8; };
      for (const n of f.all) { const high = need(n), page = pages[pages.length - 1]; if (high === Infinity) continue; if (page && page.sum + high <= room) { page.rows.push([n, high]); page.sum += high; } else pages.push({ rows: [[n, high]], sum: high }); }
      const rows = pages.flatMap(g => g.rows.map(([n, high]) => ({ n, part: g.sum > room ? 0 : (high + (room - g.sum) / g.rows.length) / room })));
      if (!rows.length && !first) return Box(M.weight(1).fillMaxWidth().background(K.box, RoundedCornerShape(16)).padding(12), { contentAlignment: Alignment.Center }, say(ctx.state.loaded ? "Новостей нет" : "Новости", 13, SemiBold, K.soft));
      const meta = n => [dateOf(n.day) + " · " + n.site].find(t => long(t) < tw) ?? dateOf(n.day);
      return LazyColumn(M.weight(1), first ? item({ key: "first" }, first) : null, items(rows, { key: r => r.n.url }, ({ n, part }) =>
        Row((part ? M.fillMaxWidth().fillParentMaxHeight(part) : M.fillMaxWidth()).clickable(openUrl(n.url)), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(10) },
          beside ? Column(M.width(36), { verticalArrangement: Arrangement.spacedBy(4) }, dateOf(n.day).split(" ").map((t, i) => say(t, 13, i ? Normal : Bold, n.reset ? K.accent : K.soft))) : null,
          mark ? Box(M.size(6, 36).background(n.reset ? K.accent : K.soft, CircleShape)) : null,
          Column(M.weight(1), { verticalArrangement: Arrangement.spacedBy(4) }, say(n.title, 13, SemiBold, K.ink, M, { maxLines: 12 }), beside ? null : say(meta(n), 13, Normal, n.reset ? K.accent : K.soft)))));
    };

    const open = f.url ? M.fillMaxSize().clickable(openUrl(f.url)) : M.fillMaxSize(), gap = { verticalArrangement: Arrangement.spacedBy(4) };   // the day opens the news that names it
    let body;
    if (flat || (wide && (H < 190 || w < 290))) body = Row(open.padding(E), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(16) },
      Column(M.weight(1), gap, label, big(w * 0.5, 34)), Column(M.width(w * 0.42), gap, time(w * 0.42), say(w * 0.42 < 110 ? "ChatGPT" : was, 13, Normal, K.soft)));
    else if (small) body = Column(M.padding(E), list(H - 2 * E, Column((f.url ? M.fillMaxWidth().fillParentMaxHeight(1).clickable(openUrl(f.url)) : M.fillMaxWidth().fillParentMaxHeight(1)),
      label, Spacer(M.height(4)), big(w, 34), Spacer(M.height(4)), time(w), Spacer(M.weight(1)), Column(gap, f.before ? say(w < 118 ? was : "прошлый " + f.before.value, 13, Normal, K.soft) : null, say(w < 118 ? "ChatGPT" : "Лимиты ChatGPT", 13, Normal, K.soft)))));
    else if (wide) body = Column(M.padding(E),
      Row(M.fillMaxWidth(), { verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(12) }, big(w * 0.4, 28), time(w),
        Column(M.weight(1), { ...gap, horizontalAlignment: Alignment.End }, label, say(was, 13, Normal, K.soft)), refresh),
      Spacer(M.height(8)), list(H - 2 * E - 44));
    else { const roomy = w > 200;
      const head = roomy ? Column(gap, Row(M.fillMaxWidth(), { verticalAlignment: mid }, say(f.label + (w > 300 ? " · лимиты ChatGPT" : ""), 13, SemiBold, K.soft, M.weight(1)), refresh), Row({ verticalAlignment: mid, horizontalArrangement: Arrangement.spacedBy(12) }, big(w * 0.55, 34), time(w)))
        : Column(gap, label, big(w, 34), time(w));
      const past = f.before && (roomy || H >= 480) ? Row(M.fillMaxWidth().padding({ top: 10 }).background(K.box, RoundedCornerShape(16)).padding({ horizontal: 12, vertical: 10 }), { horizontalArrangement: Arrangement.SpaceBetween },
        say(roomy ? "Прошлый сброс" : was, 13, Normal, K.soft), roomy ? say(f.before.value + (f.before.hour ? ", " + f.before.hour.slice(2) : ""), 13, SemiBold, K.ink) : null) : null;
      body = Column(M.padding(E), head, past, Spacer(M.height(8)), list(H - 2 * E - ((roomy ? 66 : 90) + (past ? 17 : 0)) * ctx.fontScale - (past ? 30 : 0) - 8)); }
    return Surface({ color: K.ground, contentColor: K.ink }, body);
  },
};

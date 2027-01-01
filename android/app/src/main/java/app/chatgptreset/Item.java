package app.chatgptreset;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One headline, and the resets that its note names. */
final class Item {
    String title = "", site = "", home = "", text = "";
    String url;                 // null until an address is known
    long at, changed;           // when it was written, when it was last changed (0: unknown)
    long by;                    // an update of the note says that a reset had come by then (0: none does)
    boolean reset, daily, open; // on a reset; says "every day"; says that nobody knows if there will be another one
    boolean soon, done, last;   // a reset is promised; it has come; it is the last one for now
    boolean en, mute;           // in English; it counts for the date, but the list does not show it
    boolean direct;             // the address is that of the article itself, not of a search
    List<Event> events;         // null until the text has been read

    /** A reset that a note names. Times are ms since 1970, the day is its midnight in Moscow. */
    static final class Event {
        enum Kind { TIMED, NIGHT, US, DATE } // from the most exact to the least

        final long day, clock;  // clock: ms after that midnight, or -1
        final Kind kind;
        boolean done;           // the note says that it has come
        long written;

        Event(long day, long clock, Kind kind) {
            this.day = day;
            this.clock = clock;
            this.kind = kind;
        }
    }

    JSONObject toJson() throws JSONException {
        JSONArray list = new JSONArray();
        if (events != null) for (Event e : events)
            list.put(new JSONObject().put("day", e.day).put("clock", e.clock).put("kind", e.kind.name()).put("done", e.done).put("written", e.written));
        return new JSONObject().put("title", title).put("site", site).put("home", home).put("url", url).put("at", at)
                .put("reset", reset).put("daily", daily).put("open", open).put("direct", direct)
                .put("soon", soon).put("done", done).put("last", last).put("by", by).put("en", en).put("mute", mute).put("events", list);
    }

    static Item fromJson(JSONObject o) throws JSONException {
        Item n = new Item();
        n.title = o.getString("title");
        n.site = o.getString("site");
        n.home = o.optString("home");
        n.url = o.isNull("url") ? null : o.getString("url");
        n.at = o.getLong("at");
        n.reset = o.getBoolean("reset");
        n.daily = o.getBoolean("daily");
        n.open = o.getBoolean("open");
        n.direct = o.getBoolean("direct");
        n.done = o.optBoolean("done"); // version 1.0 did not write this one and those below
        n.soon = o.optBoolean("soon", n.reset);
        n.last = o.optBoolean("last");
        n.by = o.optLong("by");
        n.en = o.optBoolean("en");
        n.mute = o.optBoolean("mute");
        n.events = new ArrayList<>();
        JSONArray list = o.getJSONArray("events");
        for (int i = 0; i < list.length(); i++) {
            JSONObject x = list.getJSONObject(i);
            Event e = new Event(x.getLong("day"), x.getLong("clock"), Event.Kind.valueOf(x.getString("kind")));
            e.done = x.getBoolean("done");
            e.written = x.getLong("written");
            n.events.add(e);
        }
        return n;
    }
}

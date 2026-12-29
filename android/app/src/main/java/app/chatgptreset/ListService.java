package app.chatgptreset;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** The headlines under the date. A row on a reset has a dark blue mark. */
public final class ListService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Rows(getApplicationContext());
    }

    static final class Rows implements RemoteViewsFactory {
        private final Context context;
        private List<Item> items = new ArrayList<>();

        Rows(Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() { }

        @Override
        public void onDataSetChanged() {
            items = new Store(context).items();
        }

        @Override
        public void onDestroy() { }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public RemoteViews getViewAt(int i) {
            List<Item> now = items;
            RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.row);
            if (i >= now.size()) return v; // the list has just become shorter
            Item n = now.get(i);
            v.setTextViewText(R.id.title, n.title);
            v.setTextViewText(R.id.meta, Forecast.date(n.at, ZoneId.systemDefault()) + " · " + n.site);
            v.setImageViewResource(R.id.mark, n.reset ? R.drawable.mark_reset : R.drawable.mark);
            v.setOnClickFillInIntent(R.id.row, new Intent().putExtra(OpenActivity.URL, n.url));
            return v;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }
    }
}

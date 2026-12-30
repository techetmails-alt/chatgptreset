package app.chatgptreset;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Wakes the app an hour before a reset, and after a restart of the phone or an update of the app, which drop its alarms. */
public final class WakeReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) LoadJob.start(context, false); // the new version can read more in the news
        LoadJob.keep(context);
        Notifier.check(context);
    }
}

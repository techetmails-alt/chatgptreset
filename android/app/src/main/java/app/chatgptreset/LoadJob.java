package app.chatgptreset;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.util.Log;

import java.time.ZoneId;

/** Loads the news once the phone has a network. */
public final class LoadJob extends JobService {
    private static final int REGULAR = 1, ASKED = 2;
    private volatile Thread work;

    /** asked: the person has tapped Refresh, or has opened the app. */
    static void start(Context context, boolean asked) {
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        int id = asked ? ASKED : REGULAR;
        if (jobs.getPendingJob(id) != null) return; // it runs or waits for the network
        JobInfo.Builder job = new JobInfo.Builder(id, new ComponentName(context, LoadJob.class));
        // Any network will do. The plain "network type" would wait until a server of Google has confirmed it, and some networks do not reach that.
        if (Build.VERSION.SDK_INT >= 28) job.setRequiredNetwork(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build());
        else job.setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
        if (asked && Build.VERSION.SDK_INT >= 31) job.setExpedited(true);
        if (jobs.schedule(job.build()) != JobScheduler.RESULT_SUCCESS && asked) start(context, false);
    }

    static void cancel(Context context) {
        context.getSystemService(JobScheduler.class).cancelAll();
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        work = new Thread(() -> {
            Store store = new Store(this);
            boolean failed = false;
            try {
                long now = System.currentTimeMillis();
                store.save(Newsroom.load(new Net(), store.items(), store.linksAt(), now, ZoneId.systemDefault()), now);
            } catch (Exception e) {
                Log.w("LimitReset", "no news now", e);
                store.fail();
                failed = true;
            }
            WidgetProvider.redraw(this);
            jobFinished(params, failed);
        });
        work.start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        if (work != null) work.interrupt();
        return true;
    }
}

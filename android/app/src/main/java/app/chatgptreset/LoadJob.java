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
import android.util.SparseArray;

import java.time.ZoneId;

/** Loads the news once the phone has a network. */
public final class LoadJob extends JobService {
    private static final int REGULAR = 1, ASKED = 2, STEADY = 3;
    private static final long MINUTE = 60000;
    private final SparseArray<Thread> work = new SparseArray<>();

    /** asked: the person has tapped Refresh on the widget. */
    static void start(Context context, boolean asked) {
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        int id = asked ? ASKED : REGULAR;
        if (jobs.getPendingJob(id) != null) return; // it runs or waits for the network
        JobInfo.Builder job = builder(context, id);
        if (asked && Build.VERSION.SDK_INT >= 31) job.setExpedited(true);
        if (jobs.schedule(job.build()) != JobScheduler.RESULT_SUCCESS && asked) start(context, false);
    }

    private static JobInfo.Builder builder(Context context, int id) {
        JobInfo.Builder job = new JobInfo.Builder(id, new ComponentName(context, LoadJob.class));
        // Any network will do. The plain "network type" would wait until a server of Google has confirmed it, and some networks do not reach that.
        if (Build.VERSION.SDK_INT >= 28) job.setRequiredNetwork(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build());
        else job.setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
        return job;
    }

    /** Loads each half hour while there is a widget or a notification to feed, also after a restart of the phone. */
    static void keep(Context context) {
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        boolean needed = WidgetProvider.ids(context).length > 0;
        Settings settings = new Settings(context);
        for (Alert alert : Alert.values()) needed |= settings.wants(alert) && Notifier.isAllowed(context, alert);
        if (!needed) jobs.cancel(STEADY);
        else if (jobs.getPendingJob(STEADY) == null) jobs.schedule(builder(context, STEADY).setPeriodic(30 * MINUTE).setPersisted(true).build());
    }

    /** Loads at once, for the open app. With no network it says so, and a job loads the news when there is one. */
    static void now(Context context) {
        Context app = context.getApplicationContext();
        new Thread(() -> {
            if (!load(app)) start(app, false);
        }).start();
    }

    private static synchronized boolean load(Context context) {
        Store store = new Store(context);
        Net net = new Net();
        boolean done = false;
        try {
            long now = System.currentTimeMillis();
            store.save(Newsroom.load(net, store.items(), store.linksAt(), now, ZoneId.systemDefault()), now);
            done = true;
        } catch (Exception e) {
            Log.w("LimitReset", "no news now: " + e);
            store.fail();
        }
        WidgetProvider.redraw(context);
        Notifier.check(context);
        if (done) Updates.check(context, net, System.currentTimeMillis());
        return done;
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        if (params.getJobId() != ASKED && !new Store(this).isOlderThan(20 * MINUTE)) return false; // another load was just before
        Thread thread = new Thread(() -> jobFinished(params, !load(this)));
        work.put(params.getJobId(), thread);
        thread.start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        Thread thread = work.get(params.getJobId());
        if (thread != null) thread.interrupt();
        return true;
    }
}

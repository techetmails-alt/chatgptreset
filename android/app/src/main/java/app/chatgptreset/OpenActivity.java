package app.chatgptreset;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

/** Hands the address of a tapped headline to the browser. It has no picture of its own. */
public final class OpenActivity extends Activity {
    static final String URL = "url";
    static final String TIBO = "https://x.com/thsottiaux"; // he leads Codex and is the first to say that a reset comes

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        open(this, getIntent().getStringExtra(URL));
        finish();
    }

    static void open(Activity from, String url) {
        if (url == null || !url.startsWith("https://")) return;
        try {
            from.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(from, "Нет браузера, который откроет ссылку", Toast.LENGTH_LONG).show();
        }
    }
}

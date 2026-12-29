package local.photoframe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class StopReceiver extends BroadcastReceiver {
    @Override public void onReceive(final Context context, Intent intent) {
        final PendingResult result = goAsync();
        new Thread(new Runnable() {
            @Override public void run() {
                Session.stop(context, "time limit");
                result.finish();
            }
        }).start();
    }
}

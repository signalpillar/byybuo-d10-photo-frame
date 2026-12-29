package local.photoframe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.wifi.WifiManager;

/**
 * Keeps normal Wi-Fi off. Android turns it on at each start of the frame.
 * The frame's own network does not use this state, so uploads continue to work.
 */
public class WifiGuard extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        WifiManager wifi = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        int state = wifi.getWifiState();
        if (state == WifiManager.WIFI_STATE_ENABLED || state == WifiManager.WIFI_STATE_ENABLING) {
            android.util.Log.i("PhotoFrame", "Turn Wi-Fi off");
            wifi.setWifiEnabled(false);
        }
    }
}

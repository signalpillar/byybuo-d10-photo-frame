package local.photoframe;

import android.content.Context;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;

/** Controls the frame's own Wi-Fi network. It uses hidden functions of Android 6.0. */
final class Hotspot {
    private static final int DISABLED = 11;
    private static final int ENABLED = 13;
    private static final int WPA2_PSK = 4;

    private Hotspot() {}

    private static WifiManager wifi(Context context) {
        return (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
    }

    private static int state(Context context) throws Exception {
        return (Integer) WifiManager.class.getMethod("getWifiApState").invoke(wifi(context));
    }

    private static void set(Context context, WifiConfiguration config, boolean on) throws Exception {
        WifiManager.class.getMethod("setWifiApEnabled", WifiConfiguration.class, boolean.class)
                .invoke(wifi(context), config, on);
    }

    private static boolean waitFor(Context context, int wanted) throws Exception {
        for (int i = 0; i < 40; i++) {
            if (state(context) == wanted) return true;
            Thread.sleep(500);
        }
        return false;
    }

    static boolean start(Context context, String ssid, String password) throws Exception {
        wifi(context).setWifiEnabled(false);
        for (int i = 0; i < 20 && wifi(context).getWifiState() != WifiManager.WIFI_STATE_DISABLED; i++) {
            Thread.sleep(500);
        }
        WifiConfiguration config = new WifiConfiguration();
        config.SSID = ssid;
        config.preSharedKey = password;
        config.allowedKeyManagement.set(WPA2_PSK);
        set(context, config, true);
        return waitFor(context, ENABLED);
    }

    /** Stop the network, and keep normal Wi-Fi off. */
    static boolean stop(Context context) {
        try {
            if (state(context) != DISABLED) set(context, null, false);
            boolean stopped = waitFor(context, DISABLED);
            wifi(context).setWifiEnabled(false);
            return stopped;
        } catch (Exception e) {
            android.util.Log.e("PhotoFrame", "The network did not stop", e);
            return false;
        }
    }
}

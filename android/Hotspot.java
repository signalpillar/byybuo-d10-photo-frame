import android.net.wifi.WifiConfiguration;
import android.os.IBinder;
import java.lang.reflect.Method;

/**
 * Turn on the Wi-Fi network of the frame for a short time, then turn it off.
 * Run it with app_process as root. It uses hidden APIs of Android 6.0.
 */
public class Hotspot {
    private static final int ENABLED = 13;
    private static final int FAILED = 14;

    public static void main(String[] args) throws Exception {
        String ssid = args[0];
        String password = args[1];
        int seconds = Integer.parseInt(args[2]);

        IBinder binder = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "wifi");
        Object wifi = Class.forName("android.net.wifi.IWifiManager$Stub")
                .getMethod("asInterface", IBinder.class).invoke(null, binder);
        Class<?> api = Class.forName("android.net.wifi.IWifiManager");
        Method set = api.getMethod("setWifiApEnabled", WifiConfiguration.class, boolean.class);
        Method state = api.getMethod("getWifiApEnabledState");

        WifiConfiguration config = new WifiConfiguration();
        config.SSID = ssid;
        config.preSharedKey = password;
        config.allowedKeyManagement.set(4); // WPA2_PSK, a hidden constant.

        boolean started = false;
        try {
            set.invoke(wifi, config, true);
            for (int i = 0; i < 20 && !started; i++) {
                Thread.sleep(1000);
                int now = (Integer) state.invoke(wifi);
                System.out.println("state=" + now);
                started = now == ENABLED;
                if (now == FAILED) break;
            }
            System.out.println(started ? "STARTED" : "NOT STARTED");
            if (started) Thread.sleep(seconds * 1000L);
        } finally {
            set.invoke(wifi, null, false);
            Thread.sleep(4000);
            System.out.println("STOPPED state=" + state.invoke(wifi));
        }
    }
}

package local.photoframe;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.security.SecureRandom;

/** One upload session: the Wi-Fi network and the upload page, with a time limit. */
final class Session {
    enum State { OFF, STARTING, ON, STOPPING, FAILED }

    static final String SSID = "PhotoFrame";
    static final String ADDRESS = "192.168.43.1";
    static final int PORT = 8080;
    static final long LIMIT_MS = 15 * 60 * 1000;

    static volatile State state = State.OFF;
    static volatile String pin = "";
    static volatile long endsAt;
    private static Server server;

    private Session() {}

    static String random(String letters, int length) {
        SecureRandom random = new SecureRandom();
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < length; i++) text.append(letters.charAt(random.nextInt(letters.length())));
        return text.toString();
    }

    /** The password stays the same, so that a phone can join again. The PIN is new for each session. */
    static synchronized String password(Context context) {
        SharedPreferences settings = context.getSharedPreferences("network", Context.MODE_PRIVATE);
        String password = settings.getString("password", null);
        if (password == null) {
            password = random("abcdefghjkmnpqrstuvwxyz23456789", 16);
            settings.edit().putString("password", password).commit();
        }
        return password;
    }

    private static PendingIntent alarm(Context context) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, StopReceiver.class), 0);
    }

    static synchronized void start(Context context) {
        state = State.STARTING;
        pin = random("0123456789", 6);
        endsAt = SystemClock.elapsedRealtime() + LIMIT_MS;
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, endsAt, alarm(context));
        try {
            if (!Hotspot.start(context, SSID, password(context))) throw new Exception("The network did not start");
            server = new Server(context, pin);
            server.start();
            // Only this app and root can read this file. The USB test uses it.
            context.getSharedPreferences("session", Context.MODE_PRIVATE).edit().putString("pin", pin).commit();
            state = State.ON;
            android.util.Log.i("PhotoFrame", "Session start");
        } catch (Exception e) {
            android.util.Log.e("PhotoFrame", "The session did not start", e);
            stop(context, "start failed");
            state = State.FAILED;
        }
    }

    static synchronized void stop(Context context, String reason) {
        android.util.Log.i("PhotoFrame", "Session stop: " + reason);
        state = State.STOPPING;
        if (server != null) server.stop();
        server = null;
        pin = "";
        context.getSharedPreferences("session", Context.MODE_PRIVATE).edit().clear().commit();
        ((AlarmManager) context.getSystemService(Context.ALARM_SERVICE)).cancel(alarm(context));
        state = Hotspot.stop(context) ? State.OFF : State.FAILED;
    }
}

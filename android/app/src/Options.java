package local.photoframe;

import android.content.Context;
import android.content.SharedPreferences;

/** The slideshow settings. Each setting has a short list of values, and a touch selects the next one. */
enum Options {
    TIME("Time for each photo", 2, "5 seconds", "10 seconds", "15 seconds", "30 seconds", "1 minute", "5 minutes"),
    SIZE("Photo size", 0, "Full photo, blurred edges", "Full photo, black edges", "Fill the screen"),
    ORDER("Order", 0, "Random", "Newest first"),
    CLOCK("Clock", 0, "Off", "On"),
    SCREEN_OFF("Screen off at", 0, "Never", "20:00", "21:00", "22:00", "23:00", "00:00"),
    SCREEN_ON("Screen on at", 2, "05:00", "06:00", "07:00", "08:00", "09:00");

    static final int BLURRED = 0;
    static final int BLACK = 1;
    static final int FILL = 2;
    private static final long[] TIMES = {5000, 10000, 15000, 30000, 60000, 300000};

    private static final int[] OFF_HOURS = {Night.NEVER, 20, 21, 22, 23, 0};

    private final String label;
    private final int standard;
    private final String[] values;

    Options(String label, int standard, String... values) {
        this.label = label;
        this.standard = standard;
        this.values = values;
    }

    private static SharedPreferences store(Context context) {
        return context.getSharedPreferences("options", Context.MODE_PRIVATE);
    }

    int get(Context context) {
        int value = store(context).getInt(name(), standard);
        return value >= 0 && value < values.length ? value : standard;
    }

    void next(Context context) {
        store(context).edit().putInt(name(), (get(context) + 1) % values.length).apply();
    }

    String text(Context context) { return label + ": " + values[get(context)]; }

    static boolean night(Context context) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        return Night.asleep(now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE),
                OFF_HOURS[SCREEN_OFF.get(context)], 5 + SCREEN_ON.get(context));
    }

    static long slideMs(Context context) { return TIMES[TIME.get(context)]; }
}

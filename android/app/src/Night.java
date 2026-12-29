package local.photoframe;

/** Decides if the screen sleeps. This class has no Android code, so a test can run on the Mac. */
final class Night {
    static final int NEVER = -1;

    private Night() {}

    /** All values are hours or minutes of the day. The night can include midnight. */
    static boolean asleep(int minuteOfDay, int offHour, int onHour) {
        if (offHour == NEVER || offHour == onHour) return false;
        int off = offHour * 60, on = onHour * 60;
        return off < on ? minuteOfDay >= off && minuteOfDay < on : minuteOfDay >= off || minuteOfDay < on;
    }
}

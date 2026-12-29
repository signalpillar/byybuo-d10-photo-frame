package local.photoframe;

public class NightTest {
    private static void check(boolean expected, int hour, int minute, int off, int on) {
        if (Night.asleep(hour * 60 + minute, off, on) != expected) {
            throw new AssertionError(hour + ":" + minute + " off " + off + " on " + on);
        }
    }

    public static void main(String[] args) {
        check(false, 21, 59, 22, 7);
        check(true, 22, 0, 22, 7);
        check(true, 3, 0, 22, 7);
        check(true, 6, 59, 22, 7);
        check(false, 7, 0, 22, 7);
        check(false, 23, 59, 0, 7);
        check(true, 0, 0, 0, 7);
        check(false, 12, 0, 0, 7);
        check(false, 3, 0, Night.NEVER, 7);
        System.out.println("OK: 9 night checks pass.");
    }
}

package local.photoframe;

/**
 * Turns ADB on. The firmware removes ADB from USB until it gets USER_PRESENT, the signal of an unlocked screen.
 * This frame has no lock screen, so nothing sends it. Only root can send it, and SuperSU supplies root.
 */
final class MacConnection {
    private MacConnection() {}

    static boolean open() {
        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", "settings put global adb_enabled 0; sleep 2; "
                    + "settings put global adb_enabled 1; am broadcast -a android.intent.action.USER_PRESENT")
                    .redirectErrorStream(true).start();
            process.getOutputStream().close();
            StringBuilder output = new StringBuilder();
            byte[] buffer = new byte[4096];
            for (int count; (count = process.getInputStream().read(buffer)) > 0; ) output.append(new String(buffer, 0, count));
            boolean sent = process.waitFor() == 0 && output.toString().contains("Broadcast completed");
            android.util.Log.i("PhotoFrame", "Connect to Mac: " + output.toString().trim());
            return sent;
        } catch (Exception e) {
            android.util.Log.e("PhotoFrame", "Connect to Mac failed", e);
            return false;
        } finally {
            if (process != null) process.destroy();
        }
    }
}

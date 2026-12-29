package local.photoframe;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Environment;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The photos directly in DCIM. This is the same folder that Frameo uses. */
final class Photos {
    static final int WIDTH = 1280;
    static final int HEIGHT = 800;

    private Photos() {}

    static File folder() {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM);
    }

    static List<String> names() {
        List<String> names = new ArrayList<>();
        File[] files = folder().listFiles();
        if (files != null) {
            for (File file : files) {
                String lower = file.getName().toLowerCase(Locale.ROOT);
                if (file.isFile() && !lower.startsWith(".") && lower.matches(".*\\.(jpe?g|png|webp)")) {
                    names.add(file.getName());
                }
            }
        }
        Collections.sort(names);
        return names;
    }

    /** Return the file for a name from the list. Any other name, such as a path, gives null. */
    static File find(String name) {
        return name != null && names().contains(name) ? new File(folder(), name) : null;
    }

    static Bitmap load(File file, int width, int height) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;
        if ((long) options.outWidth * options.outHeight > 100_000_000L) return null;
        int sample = 1;
        while (options.outWidth / (sample * 2) >= width || options.outHeight / (sample * 2) >= height) sample *= 2;
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        try {
            return BitmapFactory.decodeFile(file.getPath(), options);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    static Bitmap fit(Bitmap source, int width, int height) {
        float scale = Math.min(1f, Math.min((float) width / source.getWidth(), (float) height / source.getHeight()));
        Bitmap result = Bitmap.createBitmap(Math.max(1, Math.round(source.getWidth() * scale)),
                Math.max(1, Math.round(source.getHeight() * scale)), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.drawColor(Color.WHITE);
        canvas.scale(scale, scale);
        canvas.drawBitmap(source, 0, 0, new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
        return result;
    }

    /** Make a new JPEG from the upload. The result has no metadata from the original. */
    static String save(File upload, String originalName) throws IOException {
        Bitmap decoded = load(upload, WIDTH, HEIGHT);
        if (decoded == null) return null;
        String stem = originalName.replaceAll("\\.[^.]*$", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (stem.isEmpty()) stem = "photo";
        if (stem.length() > 60) stem = stem.substring(0, 60);
        String name = stem + "-" + Long.toString(System.currentTimeMillis(), 36) + ".jpg";
        if (!folder().isDirectory() && !folder().mkdirs()) throw new IOException("DCIM is not available");
        // The slideshow ignores names that start with a dot, so it never reads a partial file.
        File part = new File(folder(), "." + name + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            if (!fit(decoded, WIDTH, HEIGHT).compress(Bitmap.CompressFormat.JPEG, 90, out)) {
                throw new IOException("The photo did not compress");
            }
            out.getFD().sync();
        }
        if (!part.renameTo(new File(folder(), name))) {
            part.delete();
            throw new IOException("The photo was not saved");
        }
        return name;
    }
}

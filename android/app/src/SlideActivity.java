package local.photoframe;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The slideshow. A touch opens the panel for new photos. */
public class SlideActivity extends Activity {
    private static final long PANEL_MS = 30000;
    private static final long WAKE_MS = 120000;
    private static final int INK = Color.parseColor("#121212");
    private static final int MUTED = Color.parseColor("#57524A");

    private final Handler handler = new Handler();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Set<String> known = new HashSet<>();
    private final List<String> queue = new ArrayList<>();
    private ImageView front, back;
    private TextView message, title, status, wifiText, pageText;
    private ImageView wifiCode, pageCode;
    private TextView clock;
    private View night;
    private long awakeUntil;
    private LinearLayout panel, codes, options;
    private volatile boolean restartOrder, showAgain;
    private String current;
    private Button add, stop, openFrameo, connect;
    private long panelUntil;
    private String shownPin = "";
    private boolean visible;

    private final Runnable slide = new Runnable() {
        @Override public void run() {
            if (night.getVisibility() != View.VISIBLE) showNext();
            handler.postDelayed(this, Options.slideMs(SlideActivity.this));
        }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refreshPanel();
            refreshClock();
            refreshNight();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        back = image(root);
        front = image(root);
        message = text(24, Color.WHITE, false);
        message.setGravity(Gravity.CENTER);
        root.addView(message, new FrameLayout.LayoutParams(-1, -1));
        clock = text(56, Color.WHITE, false);
        clock.setShadowLayer(8, 0, 2, Color.BLACK);
        clock.setPadding(32, 16, 0, 0);
        root.addView(clock, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START));
        root.addView(panel(), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                panelUntil = panel.getVisibility() == View.VISIBLE ? 0 : SystemClock.elapsedRealtime() + PANEL_MS;
                refreshPanel();
            }
        });
        night = new View(this);
        night.setBackgroundColor(Color.BLACK);
        night.setVisibility(View.GONE);
        night.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                awakeUntil = SystemClock.elapsedRealtime() + WAKE_MS;
                refreshNight();
            }
        });
        root.addView(night, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        // A crash can leave the network on. Start in a known state.
        if (Session.state == Session.State.OFF) inBackground(new Runnable() {
            @Override public void run() { Session.stop(getApplicationContext(), "app start"); }
        });
    }

    private ImageView image(FrameLayout root) {
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        return view;
    }

    private TextView text(int size, int color, boolean serif) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(color);
        if (serif) view.setTypeface(Typeface.SERIF, Typeface.BOLD);
        return view;
    }

    private Button button(String label, View.OnClickListener action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(18);
        button.setOnClickListener(action);
        return button;
    }

    private View panel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(40, 24, 40, 24);
        panel.setBackgroundColor(Color.parseColor("#FBF9F5"));
        panel.setClickable(true);
        panel.setVisibility(View.GONE);
        title = text(28, INK, true);
        status = text(18, MUTED, false);
        panel.addView(title);
        panel.addView(status);

        codes = new LinearLayout(this);
        wifiCode = new ImageView(this);
        pageCode = new ImageView(this);
        wifiText = text(18, INK, false);
        pageText = text(18, INK, false);
        codes.addView(wifiCode, new LinearLayout.LayoutParams(260, 260));
        codes.addView(wifiText, new LinearLayout.LayoutParams(0, -2, 1));
        codes.addView(pageCode, new LinearLayout.LayoutParams(260, 260));
        codes.addView(pageText, new LinearLayout.LayoutParams(0, -2, 1));
        wifiText.setPadding(20, 20, 20, 0);
        pageText.setPadding(20, 20, 0, 0);
        panel.addView(codes);

        options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPadding(0, 12, 0, 12);
        options.setVisibility(View.GONE);
        for (final Options option : Options.values()) {
            final Button row = button(option.text(this), null);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    option.next(SlideActivity.this);
                    row.setText(option.text(SlideActivity.this));
                    panelUntil = SystemClock.elapsedRealtime() + PANEL_MS;
                    if (option == Options.ORDER) restartOrder = true;
                    refreshClock();
                    if (option == Options.SIZE) { showAgain = true; restartSlides(); }
                    else if (option == Options.TIME) {
                        handler.removeCallbacks(slide);
                        handler.postDelayed(slide, Options.slideMs(SlideActivity.this));
                    }
                }
            });
            options.addView(row, new LinearLayout.LayoutParams(520, -2));
        }
        panel.addView(options);

        LinearLayout buttons = new LinearLayout(this);
        add = button("Add photos", new View.OnClickListener() {
            @Override public void onClick(View view) {
                Session.state = Session.State.STARTING;
                inBackground(new Runnable() {
                    @Override public void run() { Session.start(getApplicationContext()); }
                });
                refreshPanel();
            }
        });
        stop = button("Stop", new View.OnClickListener() {
            @Override public void onClick(View view) {
                Session.state = Session.State.STOPPING;
                inBackground(new Runnable() {
                    @Override public void run() { Session.stop(getApplicationContext(), "Stop button"); }
                });
                refreshPanel();
            }
        });
        buttons.addView(add);
        buttons.addView(stop);
        buttons.addView(button("Next photo", new View.OnClickListener() {
            @Override public void onClick(View view) { restartSlides(); }
        }));
        buttons.addView(button("Settings", new View.OnClickListener() {
            @Override public void onClick(View view) {
                options.setVisibility(options.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                panelUntil = SystemClock.elapsedRealtime() + PANEL_MS;
            }
        }));
        buttons.addView(button("Android settings", new View.OnClickListener() {
            @Override public void onClick(View view) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }));
        connect = button("Connect to Mac", new View.OnClickListener() {
            @Override public void onClick(View view) {
                connect.setEnabled(false);
                connect.setText("Please wait...");
                inBackground(new Runnable() {
                    @Override public void run() {
                        final boolean sent = MacConnection.open();
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                connect.setEnabled(true);
                                connect.setText(sent ? "Connect to Mac: ready" : "Connect to Mac: error");
                                panelUntil = SystemClock.elapsedRealtime() + PANEL_MS;
                            }
                        });
                    }
                });
            }
        });
        buttons.addView(connect);
        openFrameo = button("Open Frameo", new View.OnClickListener() {
            @Override public void onClick(View view) {
                Intent frameo = frameo();
                if (frameo != null) startActivity(frameo);
            }
        });
        buttons.addView(openFrameo);
        panel.addView(buttons);
        return panel;
    }

    /** Return the start screen of Frameo, or null if Frameo is disabled. */
    private Intent frameo() {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setPackage("net.frameo.frame").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        android.content.ComponentName screen = intent.resolveActivity(getPackageManager());
        return screen == null ? null : intent.setComponent(screen);
    }

    private static void inBackground(Runnable work) { new Thread(work).start(); }

    private void refreshPanel() {
        Session.State state = Session.state;
        long now = SystemClock.elapsedRealtime();
        boolean active = state == Session.State.ON || state == Session.State.STARTING;
        if (active) panelUntil = now + PANEL_MS;
        panel.setVisibility(now < panelUntil ? View.VISIBLE : View.GONE);
        if (panel.getVisibility() != View.VISIBLE) { options.setVisibility(View.GONE); return; }
        boolean on = state == Session.State.ON;
        if (on) options.setVisibility(View.GONE);
        openFrameo.setVisibility(frameo() == null ? View.GONE : View.VISIBLE);
        add.setVisibility(state == Session.State.OFF || state == Session.State.FAILED ? View.VISIBLE : View.GONE);
        stop.setVisibility(on ? View.VISIBLE : View.GONE);
        codes.setVisibility(on ? View.VISIBLE : View.GONE);
        title.setText(on ? "Add photos from your phone" : "Photo Frame");
        int count = Photos.names().size();
        if (on) {
            long left = Math.max(0, Session.endsAt - now) / 1000;
            status.setText(String.format("%d photos. The network stops in %d:%02d.", count, left / 60, left % 60));
            if (!shownPin.equals(Session.pin)) {
                shownPin = Session.pin;
                String password = Session.password(this);
                String page = "http://" + Session.ADDRESS + ":" + Session.PORT;
                wifiCode.setImageBitmap(code("WIFI:T:WPA;S:" + Session.SSID + ";P:" + password + ";;"));
                pageCode.setImageBitmap(code(page + "/?pin=" + shownPin));
                wifiText.setText("1. Join this Wi-Fi\n\nName: " + Session.SSID + "\nPassword: " + password
                        + "\n\nStay connected if your phone says that there is no internet.");
                pageText.setText("2. Open this page\n\n" + page + "\nPIN: " + shownPin
                        + "\n\nIf the page does not open, turn mobile data and VPN off on your phone.");
            }
        } else if (state == Session.State.STARTING) status.setText("The network starts...");
        else if (state == Session.State.STOPPING) status.setText("The network stops...");
        else if (state == Session.State.FAILED) status.setText("The network has an error. Restart the frame, then try again.");
        else status.setText(count + " photos. Wi-Fi is off.");
    }

    /** At night, show black at the lowest brightness. A touch wakes the screen for two minutes. */
    private void refreshNight() {
        long now = SystemClock.elapsedRealtime();
        // Stay awake while a person uses the panel or uploads photos.
        if (panel.getVisibility() == View.VISIBLE) awakeUntil = Math.max(awakeUntil, now + 10000);
        boolean asleep = Options.night(this) && now >= awakeUntil;
        if (asleep == (night.getVisibility() == View.VISIBLE)) return;
        night.setVisibility(asleep ? View.VISIBLE : View.GONE);
        WindowManager.LayoutParams window = getWindow().getAttributes();
        window.screenBrightness = asleep ? 0f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(window);
    }

    private void refreshClock() {
        boolean on = Options.CLOCK.get(this) == 1;
        clock.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on) clock.setText(android.text.format.DateFormat.format("HH:mm", System.currentTimeMillis()));
    }

    private static Bitmap code(String content) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 260, 260);
            Bitmap bitmap = Bitmap.createBitmap(260, 260, Bitmap.Config.RGB_565);
            for (int y = 0; y < 260; y++) {
                for (int x = 0; x < 260; x++) bitmap.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
            }
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }

    private void order(List<String> names) {
        queue.clear();
        queue.addAll(Options.ORDER.get(this) == 1 ? Photos.newestFirst() : names);
        if (Options.ORDER.get(this) == 0) Collections.shuffle(queue);
    }

    /** Choose the next photo that was not shown in this round. New photos come first. */
    private String choose() {
        List<String> names = Photos.names();
        if (restartOrder) { restartOrder = false; order(names); }
        queue.retainAll(names);
        boolean first = known.isEmpty();
        List<String> added = new ArrayList<>();
        for (String name : names) if (known.add(name)) added.add(name);
        known.retainAll(names);
        if (first) order(names); else { queue.removeAll(added); queue.addAll(0, added); }
        if (queue.isEmpty()) order(names);
        return queue.isEmpty() ? null : queue.remove(0);
    }

    private void showNext() {
        worker.execute(new Runnable() {
            @Override public void run() {
                boolean again = showAgain && Photos.find(current) != null;
                showAgain = false;
                final String name = again ? current : choose();
                current = name;
                File file = Photos.find(name);
                Bitmap photo = file == null ? null : Photos.load(file, Photos.WIDTH, Photos.HEIGHT);
                final Bitmap bitmap = photo == null ? null
                        : Photos.frame(photo, Options.SIZE.get(SlideActivity.this));
                if (bitmap == null && name != null) android.util.Log.w("PhotoFrame", "Cannot show " + name);
                runOnUiThread(new Runnable() {
                    @Override public void run() { display(name, bitmap); }
                });
            }
        });
    }

    private void display(String name, Bitmap bitmap) {
        message.setText(name == null ? "There are no photos.\nTouch the screen to add some." : "");
        if (bitmap == null) {
            if (name == null) { front.setImageBitmap(null); back.setImageBitmap(null); }
            return;
        }
        back.setImageBitmap(bitmap);
        back.setAlpha(1f);
        final ImageView old = front;
        old.animate().alpha(0f).setDuration(1000).withEndAction(new Runnable() {
            @Override public void run() {
                old.setImageBitmap(null);
                ViewGroup root = (ViewGroup) old.getParent();
                root.removeView(old);
                root.addView(old, 0);
                front = back;
                back = old;
            }
        });
    }

    private void restartSlides() {
        handler.removeCallbacks(slide);
        // Wait for the last change to finish.
        handler.postDelayed(slide, visible ? 1100 : 0);
    }

    @Override protected void onResume() {
        super.onResume();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        restartSlides();
        visible = true;
        ReturnButton.update(this, true);
        handler.post(tick);
    }

    @Override protected void onPause() {
        visible = false;
        ReturnButton.update(this, false);
        handler.removeCallbacks(slide);
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        panelUntil = 0;
        refreshPanel();
    }
}

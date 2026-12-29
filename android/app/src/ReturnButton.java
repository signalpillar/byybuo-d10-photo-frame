package local.photoframe;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

/** A small button on top of other apps that opens this app. The frame has no Home or Back button. */
public class ReturnButton extends Service {
    private static volatile boolean appVisible;
    private TextView button;

    static void update(Context context, boolean visible) {
        appVisible = visible;
        context.startService(new Intent(context, ReturnButton.class));
    }

    @Override public void onCreate() {
        super.onCreate();
        button = new TextView(this);
        button.setText("\u25A3");
        button.setContentDescription("Open Photo Frame");
        button.setTextSize(28);
        button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.parseColor("#5B2EFF"));
        circle.setStroke(2, Color.WHITE);
        button.setBackground(circle);
        button.setAlpha(0.6f);
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                startActivity(new Intent(ReturnButton.this, SlideActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        });
        WindowManager.LayoutParams place = new WindowManager.LayoutParams(64, 64,
                WindowManager.LayoutParams.TYPE_PHONE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        place.gravity = Gravity.BOTTOM | Gravity.END;
        place.x = 16;
        place.y = 16;
        button.setVisibility(View.GONE);
        ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(button, place);
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        button.setVisibility(appVisible ? View.GONE : View.VISIBLE);
        return START_STICKY;
    }

    @Override public void onDestroy() {
        ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(button);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    /** Show the button after each start of the frame. */
    public static class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            context.startService(new Intent(context, ReturnButton.class));
        }
    }
}

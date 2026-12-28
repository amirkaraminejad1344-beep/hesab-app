package ir.hesabkhanevade.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class ReminderActivity extends Activity {
    private String reminderTitle;
    private String reminderBody;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            );
        }

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        reminderTitle = getIntent().getStringExtra("title");
        reminderBody = getIntent().getStringExtra("body");

        if (reminderTitle == null || reminderTitle.trim().isEmpty())
            reminderTitle = "یادآوری حسابداری خانواده";

        if (reminderBody == null)
            reminderBody = "زمان یادداشت فرا رسیده است";

        render();
    }

    private void render() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(28, 36, 28, 36);
        root.setBackgroundColor(Color.rgb(248, 250, 249));

        TextView icon = new TextView(this);
        icon.setText("🔔");
        icon.setTextSize(54);
        icon.setGravity(Gravity.CENTER);
        root.addView(icon, new LinearLayout.LayoutParams(-1, -2));

        TextView title = new TextView(this);
        title.setText(reminderTitle);
        title.setTextSize(25);
        title.setTextColor(Color.rgb(24, 85, 65));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 22, 0, 14);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView body = new TextView(this);
        body.setText(reminderBody);
        body.setTextSize(19);
        body.setTextColor(Color.DKGRAY);
        body.setGravity(Gravity.CENTER);
        body.setPadding(0, 0, 0, 34);
        root.addView(body, new LinearLayout.LayoutParams(-1, -2));

        Button stop = new Button(this);
        stop.setText("خاموش کردن زنگ");
        stop.setOnClickListener(v ->
            sendServiceAction("ir.hesabkhanevade.app.STOP_REMINDER_SOUND")
        );
        root.addView(stop, new LinearLayout.LayoutParams(-1, -2));

        Button close = new Button(this);
        close.setText("بستن یادآوری و بازگشت به برنامه");
        close.setOnClickListener(v -> {
            sendServiceAction("ir.hesabkhanevade.app.CLOSE_REMINDER");

            Intent app = getPackageManager()
                .getLaunchIntentForPackage(getPackageName());

            if (app != null) {
                app.addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_NEW_TASK
                );
                startActivity(app);
            }
            finish();
        });

        LinearLayout.LayoutParams closeParams =
            new LinearLayout.LayoutParams(-1, -2);
        closeParams.topMargin = 12;
        root.addView(close, closeParams);

        setContentView(root);
    }

    private void sendServiceAction(String action) {
        Intent service = new Intent(this, ReminderAlarmService.class);
        service.setAction(action);
        startService(service);
    }
}

package uk.ac.wlv.simplechatapplication.utils;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import uk.ac.wlv.simplechatapplication.R;

public class TopNotificationHelper {

    public static void show(Context context, String message) {
        show(context, message, R.drawable.ic_delete);
    }

    public static void show(Context context, String message, int iconResId) {
        Activity activity = findActivity(context);
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            if (context != null) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            }
            return;
        }

        activity.runOnUiThread(() -> {
            ViewGroup decorView = (ViewGroup) activity.findViewById(android.R.id.content);
            if (decorView == null) {
                decorView = (ViewGroup) activity.getWindow().getDecorView();
            }
            if (decorView == null) {
                Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
                return;
            }

            // Remove any currently displayed top notification
            View existing = decorView.findViewById(R.id.layoutTopNotificationPill);
            if (existing != null) {
                decorView.removeView(existing);
            }

            LayoutInflater inflater = LayoutInflater.from(activity);
            View notificationView = inflater.inflate(R.layout.layout_top_notification, decorView, false);

            TextView tvMessage = notificationView.findViewById(R.id.tvTopNotificationMessage);
            ImageView ivIcon = notificationView.findViewById(R.id.ivTopNotificationIcon);
            View layoutIcon = notificationView.findViewById(R.id.layoutTopNotificationIcon);

            if (tvMessage != null) {
                tvMessage.setText(message);
            }

            if (ivIcon != null && layoutIcon != null) {
                if (iconResId != 0) {
                    ivIcon.setImageResource(iconResId);
                    layoutIcon.setVisibility(View.VISIBLE);
                } else {
                    layoutIcon.setVisibility(View.GONE);
                }
            }

            // Calculate top margin to comfortably sit below status bar and camera punch-hole
            int statusBarHeight = 0;
            int resId = activity.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) {
                statusBarHeight = activity.getResources().getDimensionPixelSize(resId);
            }
            int topMargin = statusBarHeight + (int) (16 * activity.getResources().getDisplayMetrics().density);

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = topMargin;
            notificationView.setLayoutParams(lp);

            decorView.addView(notificationView);

            // Animate sliding down from top
            notificationView.setTranslationY(-200f);
            notificationView.setAlpha(0f);
            notificationView.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(350)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            // Auto dismiss after 2.5 seconds
            Runnable dismissRunnable = () -> {
                if (notificationView.getParent() != null) {
                    notificationView.animate()
                            .translationY(-200f)
                            .alpha(0f)
                            .setDuration(250)
                            .setInterpolator(new AccelerateInterpolator())
                            .withEndAction(() -> {
                                if (notificationView.getParent() != null) {
                                    ((ViewGroup) notificationView.getParent()).removeView(notificationView);
                                }
                            })
                            .start();
                }
            };

            notificationView.postDelayed(dismissRunnable, 2500);

            // Tap to dismiss immediately
            notificationView.setOnClickListener(v -> {
                notificationView.removeCallbacks(dismissRunnable);
                dismissRunnable.run();
            });
        });
    }

    private static Activity findActivity(Context context) {
        if (context == null) return null;
        if (context instanceof Activity) return (Activity) context;
        if (context instanceof ContextWrapper) {
            return findActivity(((ContextWrapper) context).getBaseContext());
        }
        return null;
    }
}

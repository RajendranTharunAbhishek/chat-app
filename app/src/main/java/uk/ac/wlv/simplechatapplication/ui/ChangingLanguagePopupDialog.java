package uk.ac.wlv.simplechatapplication.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;

import uk.ac.wlv.simplechatapplication.R;

public class ChangingLanguagePopupDialog extends Dialog {

    private final String targetLanguageCode;
    private final Runnable onFinishRunnable;

    public ChangingLanguagePopupDialog(@NonNull Context context, String targetLanguageCode, Runnable onFinishRunnable) {
        super(context, R.style.NoDimDialog);
        this.targetLanguageCode = targetLanguageCode;
        this.onFinishRunnable = onFinishRunnable;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_changing_language_popup);

        setCancelable(false);
        setCanceledOnTouchOutside(false);

        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.0f);
            window.setGravity(Gravity.CENTER);
            // Completely disable popup entry and exit animations
            window.setWindowAnimations(0);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            window.setAttributes(lp);
        }

        TextView tvText = findViewById(R.id.tvChangingLangPopupText);
        if (tvText != null) {
            if ("si".equalsIgnoreCase(targetLanguageCode)) {
                tvText.setText("භාෂාව වෙනස් වෙමින් පවතී...");
            } else if ("ta".equalsIgnoreCase(targetLanguageCode)) {
                tvText.setText("மொழியை மாற்றுகிறது...");
            } else {
                tvText.setText("Changing the language...");
            }
        }

        // Display centered popup banner for 2 seconds, then apply language change
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                dismiss();
            } catch (Exception ignored) {}
            if (onFinishRunnable != null) {
                onFinishRunnable.run();
            }
        }, 2000);
    }
}

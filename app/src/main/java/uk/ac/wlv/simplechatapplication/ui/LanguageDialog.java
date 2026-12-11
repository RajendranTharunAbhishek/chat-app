package uk.ac.wlv.simplechatapplication.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;

import uk.ac.wlv.simplechatapplication.MainActivity;
import uk.ac.wlv.simplechatapplication.R;
import uk.ac.wlv.simplechatapplication.utils.LocaleHelper;

public class LanguageDialog extends Dialog {

    private String selectedLanguageCode;
    private final String initialLanguageCode;
    private final Activity hostActivity;

    private TextView btnLangEnglish, btnLangSinhala, btnLangTamil;

    public LanguageDialog(@NonNull Context context) {
        super(context);
        if (context instanceof Activity) {
            this.hostActivity = (Activity) context;
        } else {
            this.hostActivity = null;
        }
        this.initialLanguageCode = LocaleHelper.getLanguage(context);
        this.selectedLanguageCode = this.initialLanguageCode;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_language_selection);

        // Do not close when tapping outside the dialog
        setCancelable(false);
        setCanceledOnTouchOutside(false);

        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.5f);
            window.setGravity(Gravity.CENTER);
            // Slide up from bottom on enter and slide down on exit (matching Add Contact dialog)
            window.setWindowAnimations(R.style.DialogAnimationSlideUp);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = (int) (330 * getContext().getResources().getDisplayMetrics().density);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            window.setAttributes(lp);
        }

        btnLangEnglish = findViewById(R.id.btnLangEnglish);
        btnLangSinhala = findViewById(R.id.btnLangSinhala);
        btnLangTamil = findViewById(R.id.btnLangTamil);

        updateOptionStyles();

        // Option selection updates highlight locally without closing
        btnLangEnglish.setOnClickListener(v -> selectLanguageOption("en"));
        btnLangSinhala.setOnClickListener(v -> selectLanguageOption("si"));
        btnLangTamil.setOnClickListener(v -> selectLanguageOption("ta"));

        // Save button dismisses dialog, shows centered popup banner for 2 seconds, then applies language change
        View btnSaveLanguage = findViewById(R.id.btnSaveLanguage);
        if (btnSaveLanguage != null) {
            btnSaveLanguage.setOnClickListener(v -> applyAndClose());
        }

        // Cancel button closes dialog without changing language
        View btnCancelLanguage = findViewById(R.id.btnCancelLanguage);
        if (btnCancelLanguage != null) {
            btnCancelLanguage.setOnClickListener(v -> dismiss());
        }
    }

    private void selectLanguageOption(String code) {
        this.selectedLanguageCode = code;
        updateOptionStyles();
    }

    private void updateOptionStyles() {
        highlightOption(btnLangEnglish, "en".equalsIgnoreCase(selectedLanguageCode));
        highlightOption(btnLangSinhala, "si".equalsIgnoreCase(selectedLanguageCode));
        highlightOption(btnLangTamil, "ta".equalsIgnoreCase(selectedLanguageCode));
    }

    private void highlightOption(TextView tv, boolean isSelected) {
        if (tv == null) return;
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setCornerRadius(24 * getContext().getResources().getDisplayMetrics().density);
        shape.setColor(Color.parseColor("#FFFFFF"));

        if (isSelected) {
            shape.setStroke((int) (2.5f * getContext().getResources().getDisplayMetrics().density), Color.parseColor("#FF3B47"));
            tv.setTextColor(Color.parseColor("#FF3B47"));
        } else {
            shape.setStroke((int) (1.5f * getContext().getResources().getDisplayMetrics().density), Color.parseColor("#111111"));
            tv.setTextColor(Color.parseColor("#111111"));
        }
        tv.setBackground(shape);
    }

    private void applyAndClose() {
        dismiss(); // Dismiss selection dialog safely

        // If user selected the language that is already running, do not re-apply or reload
        if (selectedLanguageCode != null && selectedLanguageCode.equalsIgnoreCase(initialLanguageCode)) {
            return;
        }

        Context targetContext = hostActivity != null ? hostActivity : getContext();

        if (hostActivity != null && !hostActivity.isFinishing()) {
            new ChangingLanguagePopupDialog(hostActivity, selectedLanguageCode, () -> {
                if (!hostActivity.isFinishing()) {
                    LocaleHelper.setLocale(targetContext, selectedLanguageCode);
                    if (hostActivity instanceof MainActivity) {
                        ((MainActivity) hostActivity).updateLanguageViews();
                    } else if (hostActivity instanceof ChatDetailActivity) {
                        ((ChatDetailActivity) hostActivity).updateLanguageViews();
                    } else {
                        hostActivity.recreate();
                    }
                }
            }).show();
        }
    }
}

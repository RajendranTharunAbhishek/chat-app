package uk.ac.wlv.simplechatapplication.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import uk.ac.wlv.simplechatapplication.R;

public class CountryCodeSelectionDialog extends Dialog {

    public interface OnCountrySelectedListener {
        void onCountrySelected(String countryLabel, String code);
    }

    private static class CountryOption {
        String flag;
        String label;
        String code;

        CountryOption(String flag, String label, String code) {
            this.flag = flag;
            this.label = label;
            this.code = code;
        }
    }

    private final String selectedCode;
    private final OnCountrySelectedListener listener;

    private static final CountryOption[] OPTIONS = new CountryOption[]{
            new CountryOption("🇱🇰", "LK +94", "+94"),
            new CountryOption("🇺🇸", "US +1", "+1"),
            new CountryOption("🇬🇧", "UK +44", "+44"),
            new CountryOption("🇮🇳", "IN +91", "+91"),
            new CountryOption("🇦🇺", "AU +61", "+61")
    };

    public CountryCodeSelectionDialog(@NonNull Context context, String selectedCode, OnCountrySelectedListener listener) {
        super(context);
        this.selectedCode = selectedCode;
        this.listener = listener;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_select_country_code);

        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().setWindowAnimations(R.style.DialogAnimationSlideUp);
            int widthPx = (int) (320 * getContext().getResources().getDisplayMetrics().density);
            getWindow().setLayout(widthPx, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        LinearLayout container = findViewById(R.id.containerCountryItems);
        if (container != null) {
            LayoutInflater inflater = LayoutInflater.from(getContext());
            for (CountryOption opt : OPTIONS) {
                View itemView = inflater.inflate(R.layout.item_country_code, container, false);
                TextView tvFlag = itemView.findViewById(R.id.tvCountryFlag);
                TextView tvNameCode = itemView.findViewById(R.id.tvCountryNameCode);
                ImageView ivCheck = itemView.findViewById(R.id.ivCheckSelected);

                tvFlag.setText(opt.flag);
                tvNameCode.setText(opt.label);

                if (opt.code.equalsIgnoreCase(selectedCode)) {
                    ivCheck.setVisibility(View.VISIBLE);
                } else {
                    ivCheck.setVisibility(View.GONE);
                }

                itemView.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onCountrySelected(opt.label, opt.code);
                    }
                    dismiss();
                });

                container.addView(itemView);
            }
        }
    }
}

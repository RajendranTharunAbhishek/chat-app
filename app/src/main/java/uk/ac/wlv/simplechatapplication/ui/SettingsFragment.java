package uk.ac.wlv.simplechatapplication.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import uk.ac.wlv.simplechatapplication.MainActivity;
import uk.ac.wlv.simplechatapplication.R;
import uk.ac.wlv.simplechatapplication.utils.LocaleHelper;

public class SettingsFragment extends Fragment {

    private TextView tvLangCode;
    private TextView tvCurrentLanguage;
    private TextView tvContactAccessStatus;
    private TextView tvCameraAccessStatus;
    private CheckBox cbAutoRotate;

    private final ActivityResultLauncher<String> contactPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> updatePermissionStatuses());

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> updatePermissionStatuses());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvLangCode = view.findViewById(R.id.tvLangCode);
        tvCurrentLanguage = view.findViewById(R.id.tvCurrentLanguage);
        tvContactAccessStatus = view.findViewById(R.id.tvContactAccessStatus);
        tvCameraAccessStatus = view.findViewById(R.id.tvCameraAccessStatus);
        cbAutoRotate = view.findViewById(R.id.cbAutoRotate);

        View btnLanguageToggle = view.findViewById(R.id.btnLanguageToggle);
        View rowLanguage = view.findViewById(R.id.rowLanguage);
        View rowContactAccess = view.findViewById(R.id.rowContactAccess);
        View rowCameraAccess = view.findViewById(R.id.rowCameraAccess);

        tvLangCode.setText(LocaleHelper.getLanguageCodeDisplay(requireContext()));
        updateLanguageDisplayName();
        updateHeaderTitleSize(view);

        View.OnClickListener langListener = v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showLanguageSelectionDialog();
            }
        };

        btnLanguageToggle.setOnClickListener(langListener);
        rowLanguage.setOnClickListener(langListener);

        boolean autoRotate = LocaleHelper.isAutoRotateEnabled(requireContext());
        cbAutoRotate.setChecked(autoRotate);
        cbAutoRotate.setOnCheckedChangeListener((buttonView, isChecked) -> {
            LocaleHelper.setAutoRotateEnabled(requireContext(), isChecked);
            if (getActivity() != null) {
                getActivity().setRequestedOrientation(
                        isChecked ? ActivityInfo.SCREEN_ORIENTATION_SENSOR : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                );
            }
        });

        rowContactAccess.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                contactPermissionLauncher.launch(Manifest.permission.READ_CONTACTS);
            } else {
                openAppSettings();
            }
        });

        rowCameraAccess.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            } else {
                openAppSettings();
            }
        });

        updatePermissionStatuses();
    }

    private void openAppSettings() {
        if (getContext() == null) return;
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            Uri uri = Uri.fromParts("package", requireContext().getPackageName(), null);
            intent.setData(uri);
            startActivity(intent);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateLanguageDisplayName() {
        String code = LocaleHelper.getLanguage(requireContext());
        if ("si".equalsIgnoreCase(code)) {
            tvCurrentLanguage.setText("සිංහල (Sinhala)");
        } else if ("ta".equalsIgnoreCase(code)) {
            tvCurrentLanguage.setText("தமிழ் (Tamil)");
        } else {
            tvCurrentLanguage.setText("English");
        }
    }

    private void updatePermissionStatuses() {
        if (getContext() == null) return;

        boolean contactGranted = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
        if (contactGranted) {
            tvContactAccessStatus.setText(R.string.status_allowed);
            tvContactAccessStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_allowed));
        } else {
            tvContactAccessStatus.setText(R.string.status_denied);
            tvContactAccessStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_denied));
        }

        boolean cameraGranted = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        if (cameraGranted) {
            tvCameraAccessStatus.setText(R.string.status_allowed);
            tvCameraAccessStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_allowed));
        } else {
            tvCameraAccessStatus.setText(R.string.status_denied);
            tvCameraAccessStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_denied));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (tvLangCode != null && getContext() != null) {
            tvLangCode.setText(LocaleHelper.getLanguageCodeDisplay(requireContext()));
            updateLanguageDisplayName();
            updatePermissionStatuses();
            updateHeaderTitleSize(getView());
        }
    }

    private void updateHeaderTitleSize(View view) {
        if (view == null || getContext() == null) return;
        TextView tvHeaderTitle = view.findViewById(R.id.tvHeaderTitle);
        if (tvHeaderTitle != null) {
            try {
                android.graphics.Typeface kavoon = androidx.core.content.res.ResourcesCompat.getFont(requireContext(), R.font.kavoon);
                if (kavoon != null) {
                    tvHeaderTitle.setTypeface(kavoon, android.graphics.Typeface.BOLD);
                }
            } catch (Exception ignored) {}

            String lang = LocaleHelper.getLanguage(requireContext());
            if ("ta".equalsIgnoreCase(lang)) {
                tvHeaderTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 30f);
            } else {
                tvHeaderTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 34f);
            }
        }
    }
}

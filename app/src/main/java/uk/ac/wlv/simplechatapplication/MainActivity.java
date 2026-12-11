package uk.ac.wlv.simplechatapplication;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import uk.ac.wlv.simplechatapplication.ui.ChatsFragment;
import uk.ac.wlv.simplechatapplication.ui.ContactsFragment;
import uk.ac.wlv.simplechatapplication.ui.LanguageDialog;
import uk.ac.wlv.simplechatapplication.ui.SettingsFragment;
import uk.ac.wlv.simplechatapplication.utils.LocaleHelper;

public class MainActivity extends AppCompatActivity {

    private static final String KEY_SELECTED_TAB = "selected_tab";
    private int currentTab = 0; // 0: Chats, 1: Contacts, 2: Settings

    private ImageView ivNavChats, ivNavContacts, ivNavSettings;
    private TextView tvNavChats, tvNavContacts, tvNavSettings;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.updateResources(newBase, LocaleHelper.getLanguage(newBase)));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        boolean autoRotate = LocaleHelper.isAutoRotateEnabled(this);
        setRequestedOrientation(autoRotate ? ActivityInfo.SCREEN_ORIENTATION_SENSOR : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);

        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });

        initViews();

        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(KEY_SELECTED_TAB, 0);
        }

        selectTab(currentTab);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, currentTab);
    }

    private void initViews() {
        View navTabChats = findViewById(R.id.navTabChats);
        View navTabContacts = findViewById(R.id.navTabContacts);
        View navTabSettings = findViewById(R.id.navTabSettings);

        ivNavChats = findViewById(R.id.ivNavChats);
        ivNavContacts = findViewById(R.id.ivNavContacts);
        ivNavSettings = findViewById(R.id.ivNavSettings);

        tvNavChats = findViewById(R.id.tvNavChats);
        tvNavContacts = findViewById(R.id.tvNavContacts);
        tvNavSettings = findViewById(R.id.tvNavSettings);

        updateNavTabFontSizes();

        navTabChats.setOnClickListener(v -> selectTab(0));
        navTabContacts.setOnClickListener(v -> selectTab(1));
        navTabSettings.setOnClickListener(v -> selectTab(2));
    }

    private void updateNavTabFontSizes() {
        String lang = LocaleHelper.getLanguage(this);
        if ("ta".equalsIgnoreCase(lang)) {
            if (tvNavChats != null) {
                tvNavChats.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
                tvNavChats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            }
            if (tvNavContacts != null) {
                tvNavContacts.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
                tvNavContacts.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            }
            if (tvNavSettings != null) {
                tvNavSettings.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
                tvNavSettings.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            }
        }
    }

    public void updateLanguageViews() {
        LocaleHelper.setLocale(this, LocaleHelper.getLanguage(this));
        recreate();
        overridePendingTransition(0, 0);
    }

    public void selectTab(int index) {
        currentTab = index;

        int activeIconColor = Color.parseColor("#FF525A");
        int inactiveIconColor = Color.parseColor("#000000");
        int textColor = Color.parseColor("#000000");

        ivNavChats.setColorFilter(index == 0 ? activeIconColor : inactiveIconColor);
        tvNavChats.setTextColor(textColor);

        ivNavContacts.setColorFilter(index == 1 ? activeIconColor : inactiveIconColor);
        tvNavContacts.setTextColor(textColor);

        ivNavSettings.setColorFilter(index == 2 ? activeIconColor : inactiveIconColor);
        tvNavSettings.setTextColor(textColor);

        updateNavTabFontSizes();

        Fragment selectedFragment;
        if (index == 1) {
            selectedFragment = new ContactsFragment();
        } else if (index == 2) {
            selectedFragment = new SettingsFragment();
        } else {
            selectedFragment = new ChatsFragment();
        }

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, selectedFragment)
                .commitAllowingStateLoss();
    }

    public void showLanguageSelectionDialog() {
        new LanguageDialog(this).show();
    }
}
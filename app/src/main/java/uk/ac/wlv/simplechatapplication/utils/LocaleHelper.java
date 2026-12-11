package uk.ac.wlv.simplechatapplication.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.LocaleList;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

public class LocaleHelper {

    private static final String PREF_NAME = "app_settings";
    private static final String KEY_LANGUAGE = "selected_language";
    private static final String KEY_AUTO_ROTATE = "auto_rotate";

    private static SharedPreferences getPrefs(Context context) {
        Context appCtx = (context != null && context.getApplicationContext() != null)
                ? context.getApplicationContext()
                : context;
        return appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static Context setLocale(Context context, String language) {
        persistLanguage(context, language);
        Context resultContext = updateResources(context, language);
        try {
            AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags(language)
            );
        } catch (Exception ignored) {}
        return resultContext;
    }

    public static String getLanguage(Context context) {
        return getPrefs(context).getString(KEY_LANGUAGE, "en");
    }

    public static String getLanguageCodeDisplay(Context context) {
        try {
            return context.getString(uk.ac.wlv.simplechatapplication.R.string.current_lang_code);
        } catch (Exception ignored) {
            String lang = getLanguage(context);
            if ("si".equalsIgnoreCase(lang)) return "SIN";
            if ("ta".equalsIgnoreCase(lang)) return "TAM";
            return "ENG";
        }
    }

    private static void persistLanguage(Context context, String language) {
        getPrefs(context).edit().putString(KEY_LANGUAGE, language).commit();
    }

    @SuppressWarnings("deprecation")
    public static Context updateResources(Context context, String language) {
        Locale locale = new Locale(language.toLowerCase());
        Locale.setDefault(locale);

        Resources resources = context.getResources();
        Configuration configuration = new Configuration(resources.getConfiguration());

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            configuration.setLocales(new LocaleList(locale));
        } else {
            configuration.setLocale(locale);
        }

        resources.updateConfiguration(configuration, resources.getDisplayMetrics());

        if (context.getApplicationContext() != null && context.getApplicationContext() != context) {
            Resources appRes = context.getApplicationContext().getResources();
            appRes.updateConfiguration(configuration, appRes.getDisplayMetrics());
        }

        return context.createConfigurationContext(configuration);
    }

    public static boolean isAutoRotateEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_AUTO_ROTATE, true);
    }

    public static void setAutoRotateEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_AUTO_ROTATE, enabled).commit();
    }
}

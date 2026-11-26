package com.smarttask.utils;

import android.content.Context;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/**
 * Per-app language handling for English, Persian and Simplified Chinese.
 */
public final class LocaleHelper {

    private LocaleHelper() {
    }

    public static void setApplicationLanguage(Context context, String languageCode) {
        SettingsPreferences prefs = new SettingsPreferences(context);
        String normalized = SettingsPreferences.normalizeLanguage(languageCode);
        prefs.setLanguageCode(normalized);
        Locale.setDefault(Locale.forLanguageTag(normalized));
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(normalized));
    }

    public static void syncSavedLocale(Context context) {
        SettingsPreferences prefs = new SettingsPreferences(context);
        String savedLang = prefs.getLanguageCode();
        Locale.setDefault(Locale.forLanguageTag(savedLang));
        LocaleListCompat current = AppCompatDelegate.getApplicationLocales();
        if (current.isEmpty() || !savedLang.equalsIgnoreCase(current.toLanguageTags())) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(savedLang));
        }
    }

    /**
     * Returns a context using the saved locale and layout direction. Receivers and
     * notifications run outside an activity, so they need this explicitly.
     */
    public static Context wrapContext(Context context) {
        SettingsPreferences prefs = new SettingsPreferences(context);
        Locale locale = Locale.forLanguageTag(prefs.getLanguageCode());
        Locale.setDefault(locale);
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        return context.createConfigurationContext(config);
    }
}

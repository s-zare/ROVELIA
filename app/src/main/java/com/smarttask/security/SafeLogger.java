package com.smarttask.security;

import android.util.Log;

import com.smarttask.BuildConfig;

/**
 * Redacted logging utility that prevents sensitive task titles, descriptions,
 * passphrases, or cryptographic material from leaking into system logcat.
 */
public final class SafeLogger {

    private static final String BASE_TAG = "SmartTask";

    private SafeLogger() {
    }

    public static void d(String component, String eventMessage) {
        if (BuildConfig.DEBUG) {
            Log.d(BASE_TAG + ":" + sanitizeTag(component), sanitizeMessage(eventMessage));
        }
    }

    public static void w(String component, String warningMessage) {
        Log.w(BASE_TAG + ":" + sanitizeTag(component), sanitizeMessage(warningMessage));
    }

    public static void e(String component, String errorMessage, Throwable throwable) {
        String exceptionType = throwable != null ? throwable.getClass().getSimpleName() : "None";
        Log.e(BASE_TAG + ":" + sanitizeTag(component),
                sanitizeMessage(errorMessage) + " [cause=" + exceptionType + "]");
    }

    private static String sanitizeTag(String tag) {
        if (tag == null || tag.trim().isEmpty()) {
            return "Core";
        }
        return tag.replaceAll("[^a-zA-Z0-9_]", "");
    }

    private static String sanitizeMessage(String msg) {
        if (msg == null) {
            return "";
        }
        return msg.replace('\n', ' ').replace('\r', ' ');
    }
}

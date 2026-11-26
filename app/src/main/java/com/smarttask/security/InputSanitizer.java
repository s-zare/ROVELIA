package com.smarttask.security;

import java.util.regex.Pattern;

/**
 * Input sanitization and boundary validation utilities for user text, colors, and backup payloads.
 */
public final class InputSanitizer {

    public static final int MAX_TITLE_LENGTH = 150;
    public static final int MAX_DESCRIPTION_LENGTH = 4000;
    public static final int MAX_CATEGORY_NAME_LENGTH = 50;
    public static final int MAX_TAG_NAME_LENGTH = 40;
    public static final int MAX_TAGS_PER_TASK = 15;
    public static final int MAX_BACKUP_BYTES = 5 * 1024 * 1024; // 5 MB
    public static final int MAX_BACKUP_TASKS = 20_000;
    public static final int MAX_BACKUP_CATEGORIES = 200;
    public static final int MAX_REMINDER_OFFSET_MINUTES = 60 * 24 * 28;

    private static final Pattern ICON_NAME_PATTERN = Pattern.compile("^ic_cat_[a-z0-9_]{1,32}$");

    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private InputSanitizer() {
    }

    /**
     * Removes non-printable control characters (except newline and tab if allowMultiline is true)
     * and trims leading/trailing whitespace.
     */
    public static String sanitizeText(String input, boolean allowMultiline) {
        if (input == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t') {
                if (allowMultiline) {
                    if (c == '\r') {
                        continue;
                    }
                    sb.append(c);
                } else {
                    sb.append(' ');
                }
            } else if (!Character.isISOControl(c)) {
                sb.append(c);
            }
        }
        return sb.toString().trim();
    }

    public static String sanitizeSingleLineBounded(String input, int maxLength) {
        String cleaned = sanitizeText(input, false);
        if (cleaned.length() > maxLength) {
            return cleaned.substring(0, maxLength).trim();
        }
        return cleaned;
    }

    public static String sanitizeMultiLineBounded(String input, int maxLength) {
        String cleaned = sanitizeText(input, true);
        if (cleaned.length() > maxLength) {
            return cleaned.substring(0, maxLength).trim();
        }
        return cleaned;
    }

    public static String sanitizeTagName(String rawTag) {
        String cleaned = sanitizeSingleLineBounded(rawTag, MAX_TAG_NAME_LENGTH);
        if (cleaned.startsWith("#")) {
            cleaned = cleaned.substring(1).trim();
        }
        return cleaned;
    }

    public static String sanitizeIconNameOrDefault(String iconName, String defaultIcon) {
        if (iconName != null && ICON_NAME_PATTERN.matcher(iconName).matches()) {
            return iconName;
        }
        return defaultIcon;
    }

    public static boolean isValidHexColor(String colorHex) {
        return colorHex != null && HEX_COLOR_PATTERN.matcher(colorHex.trim()).matches();
    }

    public static String sanitizeHexColorOrDefault(String colorHex, String defaultHex) {
        if (isValidHexColor(colorHex)) {
            return colorHex.trim().toUpperCase(java.util.Locale.US);
        }
        return defaultHex;
    }
}

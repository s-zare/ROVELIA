package com.smarttask.robolectric;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.test.core.app.ApplicationProvider;

import com.smarttask.R;
import com.smarttask.SmartTaskApplication;
import com.smarttask.utils.SettingsPreferences;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Robolectric JVM tests verifying Android resources, Application initialization, and preferences.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {36})
public class SmartTaskSetupRobolectricTest {

    @Test
    public void applicationContext_loadsSmartTaskResources() {
        Context context = ApplicationProvider.getApplicationContext();
        assertTrue(context instanceof SmartTaskApplication);
        assertEquals("ROVELIA", context.getString(R.string.app_name));
    }

    @Test
    public void settingsPreferences_defaultsToSystemNightMode() {
        Context context = ApplicationProvider.getApplicationContext();
        SettingsPreferences prefs = new SettingsPreferences(context);
        assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, prefs.getNightMode());

        prefs.setNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, prefs.getNightMode());
    }
}

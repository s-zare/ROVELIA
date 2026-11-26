package com.smarttask.robolectric;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.smarttask.R;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.smarttask.notifications.BootAndTimeChangeReceiver;
import com.smarttask.notifications.ReminderScheduler;
import com.smarttask.presentation.main.MainActivity;
import com.smarttask.utils.LocaleHelper;
import com.smarttask.utils.SettingsPreferences;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Robolectric JVM tests verifying AlarmManager reminder scheduling/cancellation,
 * BootReceiver action allowlist, Persian RTL / English LTR localization, and 5-tab navigation.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {36})
public class ReminderAndLocalizationRobolectricTest {

    @Test
    public void reminderScheduler_schedulesAndCancelsAlarmInAlarmManager() {
        Context context = ApplicationProvider.getApplicationContext();
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        ShadowAlarmManager shadowAlarmManager = Shadows.shadowOf(alarmManager);

        ReminderScheduler scheduler = new ReminderScheduler(context);
        long taskId = 42L;
        int notifId = ReminderScheduler.computeNotificationIdForTask(taskId);
        long futureTrigger = System.currentTimeMillis() + 600_000L;

        assertTrue(scheduler.scheduleReminder(taskId, notifId, futureTrigger));
        assertNotNull(shadowAlarmManager.getNextScheduledAlarm());

        scheduler.cancelReminder(taskId, notifId);
        assertNull(shadowAlarmManager.getNextScheduledAlarm());
    }

    @Test
    public void bootAndTimeReceiver_allowsOnlySystemActions() {
        assertTrue(BootAndTimeChangeReceiver.isAllowedSystemAction(Intent.ACTION_BOOT_COMPLETED));
        assertTrue(BootAndTimeChangeReceiver.isAllowedSystemAction(Intent.ACTION_TIME_CHANGED));
        assertTrue(BootAndTimeChangeReceiver.isAllowedSystemAction(Intent.ACTION_TIMEZONE_CHANGED));
        assertFalse(BootAndTimeChangeReceiver.isAllowedSystemAction("com.untrusted.SPOOF_ACTION"));
    }

    @Test
    public void localization_switchesBetweenEnglishLtrAndPersianRtlCorrectly() {
        Context baseContext = ApplicationProvider.getApplicationContext();
        SettingsPreferences prefs = new SettingsPreferences(baseContext);

        // Switch to Persian ('fa')
        prefs.setLanguageCode(SettingsPreferences.LANG_PERSIAN);
        Context faContext = LocaleHelper.wrapContext(baseContext);
        assertEquals(View.LAYOUT_DIRECTION_RTL, faContext.getResources().getConfiguration().getLayoutDirection());
        assertEquals("ROVELIA", faContext.getString(R.string.app_name));
        assertEquals("وظایف", faContext.getString(R.string.nav_tasks));
        assertEquals("فوری", faContext.getString(R.string.priority_urgent));
        assertEquals("Developed by Mohammad and Sam", faContext.getString(R.string.about_developer_credit));
        assertTrue(prefs.shouldUseJalaliCalendar());

        // Switch back to English ('en')
        prefs.setLanguageCode(SettingsPreferences.LANG_ENGLISH);
        Context enContext = LocaleHelper.wrapContext(baseContext);
        assertEquals(View.LAYOUT_DIRECTION_LTR, enContext.getResources().getConfiguration().getLayoutDirection());
        assertEquals("ROVELIA", enContext.getString(R.string.app_name));
        assertEquals("Tasks", enContext.getString(R.string.nav_tasks));
        assertEquals("Urgent", enContext.getString(R.string.priority_urgent));
        assertEquals("Developed by Mohammad and Sam", enContext.getString(R.string.about_developer_credit));
        assertFalse(prefs.shouldUseJalaliCalendar());
    }

    @Test
    public void mainActivity_launchesAndNavigatesAllFiveBottomDestinations() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BottomNavigationView bottomNav = activity.findViewById(R.id.bottom_navigation);
                assertNotNull(bottomNav);
                assertEquals(5, bottomNav.getMenu().size());

                bottomNav.setSelectedItemId(R.id.tasksFragment);
                assertEquals(R.id.tasksFragment, bottomNav.getSelectedItemId());

                bottomNav.setSelectedItemId(R.id.calendarFragment);
                assertEquals(R.id.calendarFragment, bottomNav.getSelectedItemId());

                bottomNav.setSelectedItemId(R.id.statisticsFragment);
                assertEquals(R.id.statisticsFragment, bottomNav.getSelectedItemId());

                bottomNav.setSelectedItemId(R.id.settingsFragment);
                assertEquals(R.id.settingsFragment, bottomNav.getSelectedItemId());

                bottomNav.setSelectedItemId(R.id.dashboardFragment);
                assertEquals(R.id.dashboardFragment, bottomNav.getSelectedItemId());
            });
        }
    }
}

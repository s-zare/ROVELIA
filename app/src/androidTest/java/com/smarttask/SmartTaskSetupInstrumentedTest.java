package com.smarttask;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.smarttask.BuildConfig;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;

/**
 * On-device Android instrumentation test verifying packaged application ID.
 * Requires an Android emulator or physical device; not runnable via local JVM.
 */
@RunWith(AndroidJUnit4.class)
public class SmartTaskSetupInstrumentedTest {

    @Test
    public void useAppContext_matchesApplicationId() {
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(BuildConfig.APPLICATION_ID, appContext.getPackageName());
    }
}

package com.smarttask.presentation.main;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.smarttask.R;
import com.smarttask.databinding.ActivityMainBinding;
import com.smarttask.notifications.NotificationHelper;
import com.smarttask.presentation.tasks.TaskEditorDialogFragment;
import com.smarttask.utils.LocaleHelper;

/**
 * Single-activity host managing edge-to-edge system insets, bilingual RTL/LTR configuration,
 * bottom navigation across SmartTask's five primary destinations, and global task creation FAB.
 */
public class MainActivity extends AppCompatActivity {

    /** Opens the task editor straight away. Used by the widget and the Quick Settings tile. */
    public static final String ACTION_NEW_TASK = "com.smarttask.action.NEW_TASK";

    private ActivityMainBinding binding;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        applySystemBarInsets();
        setupNavigationAndFab();
        handleNotificationDeepLink(getIntent());
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleNotificationDeepLink(intent);
    }

    private void applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot, (view, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.navHostFragment.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    0
            );
            binding.bottomNavigation.setPadding(
                    systemBars.left,
                    0,
                    systemBars.right,
                    systemBars.bottom
            );
            return windowInsets;
        });
    }

    private void setupNavigationAndFab() {
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            NavController navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(binding.bottomNavigation, navController);

            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                if (binding == null) return;
                int id = destination.getId();
                boolean showFab = (id == R.id.dashboardFragment
                        || id == R.id.tasksFragment
                        || id == R.id.calendarFragment);
                binding.fabCreateTask.setVisibility(showFab ? View.VISIBLE : View.GONE);
            });
        }

        binding.fabCreateTask.setOnClickListener(v -> {
            androidx.fragment.app.Fragment screen = navHostFragment == null ? null
                    : navHostFragment.getChildFragmentManager().getPrimaryNavigationFragment();
            Long preset = screen instanceof com.smarttask.presentation.dashboard.DashboardFragment
                    ? ((com.smarttask.presentation.dashboard.DashboardFragment) screen).getPresetDayMillis() : null;
            TaskEditorDialogFragment.newInstance(-1L, preset)
                    .show(getSupportFragmentManager(), TaskEditorDialogFragment.TAG);
        });
    }

    private void handleNotificationDeepLink(Intent intent) {
        if (intent == null) {
            return;
        }
        if (ACTION_NEW_TASK.equals(intent.getAction())) {
            // Coming from the home-screen widget or the Quick Settings tile.
            intent.setAction(Intent.ACTION_MAIN);
            if (getSupportFragmentManager().findFragmentByTag(TaskEditorDialogFragment.TAG) == null
                    && !getSupportFragmentManager().isStateSaved()) {
                TaskEditorDialogFragment.newInstance(-1L, null)
                        .show(getSupportFragmentManager(), TaskEditorDialogFragment.TAG);
            }
            return;
        }
        long taskId = intent.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L);
        if (taskId > 0L) {
            intent.removeExtra(NotificationHelper.EXTRA_TASK_ID);
            if (getSupportFragmentManager().findFragmentByTag(TaskEditorDialogFragment.TAG) != null
                    || getSupportFragmentManager().isStateSaved()) {
                return;
            }
            TaskEditorDialogFragment.newInstance(taskId, null)
                    .show(getSupportFragmentManager(), TaskEditorDialogFragment.TAG);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}

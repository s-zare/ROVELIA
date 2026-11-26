package com.smarttask.presentation.tasks;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.smarttask.R;
import com.smarttask.databinding.FragmentTasksBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.domain.model.TaskFilter;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskSortOption;
import com.smarttask.presentation.common.TaskAdapter;
import com.smarttask.utils.ViewModelFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Tasks discovery screen allowing bilingual search, combined category/priority/status filters,
 * multi-criteria sorting, completion with Undo, editing, and confirmed deletion.
 */
public class TasksFragment extends Fragment implements TaskAdapter.TaskActionListener {

    private FragmentTasksBinding binding;
    private TasksViewModel viewModel;
    private TaskAdapter taskAdapter;
    private final List<CategoryEntity> categoryFilterList = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTasksBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(requireActivity().getApplication()))
                .get(TasksViewModel.class);

        taskAdapter = new TaskAdapter(this, false);
        binding.rvTasksList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvTasksList.setAdapter(taskAdapter);

        setupSearchAndFilterControls();
        observeViewModel();
    }

    private void setupSearchAndFilterControls() {
        binding.etSearchTasks.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setSearchQuery(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Priority Filter Spinner
        String[] priorityOptions = {
                getString(R.string.priority_all),
                getString(R.string.priority_urgent),
                getString(R.string.priority_high),
                getString(R.string.priority_medium),
                getString(R.string.priority_low)
        };
        ArrayAdapter<String> priorityAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                priorityOptions
        );
        binding.spinnerFilterPriority.setAdapter(priorityAdapter);
        binding.spinnerFilterPriority.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                TaskPriority selected;
                switch (position) {
                    case 1:
                        selected = TaskPriority.URGENT;
                        break;
                    case 2:
                        selected = TaskPriority.HIGH;
                        break;
                    case 3:
                        selected = TaskPriority.MEDIUM;
                        break;
                    case 4:
                        selected = TaskPriority.LOW;
                        break;
                    case 0:
                    default:
                        selected = null;
                        break;
                }
                viewModel.setPriorityFilter(selected);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // Status Filter ChipGroup
        binding.chipGroupStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                viewModel.setStatusFilter(TaskFilter.StatusFilter.ALL);
                return;
            }
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chip_status_today) {
                viewModel.setStatusFilter(TaskFilter.StatusFilter.DUE_TODAY);
            } else if (checkedId == R.id.chip_status_pending) {
                viewModel.setStatusFilter(TaskFilter.StatusFilter.PENDING);
            } else if (checkedId == R.id.chip_status_in_progress) {
                viewModel.setStatusFilter(TaskFilter.StatusFilter.IN_PROGRESS);
            } else if (checkedId == R.id.chip_status_overdue) {
                viewModel.setStatusFilter(TaskFilter.StatusFilter.OVERDUE);
            } else if (checkedId == R.id.chip_status_completed) {
                viewModel.setStatusFilter(TaskFilter.StatusFilter.COMPLETED);
            } else {
                viewModel.setStatusFilter(TaskFilter.StatusFilter.ALL);
            }
        });

        // Clear All Filters
        binding.btnClearFilters.setOnClickListener(v -> {
            binding.etSearchTasks.setText("");
            binding.spinnerFilterCategory.setSelection(0);
            binding.spinnerFilterPriority.setSelection(0);
            binding.chipStatusAll.setChecked(true);
            viewModel.clearAllFilters();
        });

        // Sort Dialog
        binding.btnSortTasks.setOnClickListener(v -> showSortDialog());
    }

    private void showSortDialog() {
        String[] sortLabels = {
                getString(R.string.sort_priority),
                getString(R.string.sort_due_date),
                getString(R.string.sort_created_date),
                getString(R.string.sort_alphabetical)
        };
        TaskSortOption current = viewModel.getCurrentFilter().getSortOption();
        int checkedItem = current.ordinal();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.tasks_sort_label)
                .setSingleChoiceItems(sortLabels, checkedItem, (dialog, which) -> {
                    TaskSortOption[] values = TaskSortOption.values();
                    if (which >= 0 && which < values.length) {
                        viewModel.setSortOption(values[which]);
                    }
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void observeViewModel() {
        viewModel.observeCategories().observe(getViewLifecycleOwner(), categories -> {
            categoryFilterList.clear();
            if (categories != null) {
                categoryFilterList.addAll(categories);
            }
            List<String> labels = new ArrayList<>(categoryFilterList.size() + 1);
            labels.add(getString(R.string.cat_all));
            for (CategoryEntity cat : categoryFilterList) {
                labels.add(CategoryRepository.getLocalizedCategoryName(requireContext(), cat));
            }
            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    requireContext(),
                    android.R.layout.simple_spinner_dropdown_item,
                    labels
            );
            binding.spinnerFilterCategory.setAdapter(adapter);
            binding.spinnerFilterCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    if (position <= 0 || position > categoryFilterList.size()) {
                        viewModel.setCategoryFilter(null);
                    } else {
                        viewModel.setCategoryFilter(categoryFilterList.get(position - 1).getId());
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            });
        });

        viewModel.observeFilter().observe(getViewLifecycleOwner(), filter -> {
            if (binding != null && filter != null) {
                binding.btnClearFilters.setVisibility(filter.hasActiveFilters() ? View.VISIBLE : View.GONE);
            }
        });

        viewModel.observeFilteredTasks().observe(getViewLifecycleOwner(), tasks -> {
            if (binding == null) return;
            taskAdapter.submitList(tasks);
            boolean isEmpty = (tasks == null || tasks.isEmpty());
            binding.layoutTasksEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            binding.rvTasksList.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        });
    }

    @Override
    public void onToggleCompleted(@NonNull TaskWithDetails taskWithDetails, boolean isCompleted) {
        if (taskWithDetails.getTask() == null) return;
        long taskId = taskWithDetails.getTask().getId();
        viewModel.toggleTaskCompletion(taskId, isCompleted, () -> {
            if (!isAdded() || binding == null) return;
            int msgRes = isCompleted ? R.string.task_completed_snackbar : R.string.task_reopened_snackbar;
            Snackbar.make(binding.getRoot(), msgRes, Snackbar.LENGTH_LONG)
                    .setAction(R.string.action_undo, v -> viewModel.toggleTaskCompletion(taskId, !isCompleted, null))
                    .show();
        });
    }

    @Override
    public void onEditTask(@NonNull TaskWithDetails taskWithDetails) {
        if (taskWithDetails.getTask() == null) return;
        TaskEditorDialogFragment.newInstance(taskWithDetails.getTask().getId(), null)
                .show(getChildFragmentManager(), TaskEditorDialogFragment.TAG);
    }

    @Override
    public void onDeleteTask(@NonNull TaskWithDetails taskWithDetails) {
        if (taskWithDetails.getTask() == null) return;
        long taskId = taskWithDetails.getTask().getId();
        String title = taskWithDetails.getTask().getTitle();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_delete_task_title)
                .setMessage(getString(R.string.dialog_delete_task_message, title))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        viewModel.deleteTask(taskId, () -> {
                            if (isAdded() && binding != null) {
                                Snackbar.make(binding.getRoot(), R.string.task_deleted_snackbar, Snackbar.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

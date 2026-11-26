package com.smarttask.presentation.settings;

import android.app.Dialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.smarttask.R;
import com.smarttask.databinding.DialogCategoryManagerBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.utils.ViewModelFactory;

import java.util.List;

/**
 * DialogFragment allowing users to create custom categories, rename custom categories,
 * and safely delete custom categories (reassigning their tasks to Other).
 */
public class CategoryManagerDialogFragment extends DialogFragment {

    public static final String TAG = "CategoryManagerDialogFragment";

    private DialogCategoryManagerBinding binding;
    private SettingsViewModel viewModel;

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = DialogCategoryManagerBinding.inflate(LayoutInflater.from(requireContext()));
        viewModel = new ViewModelProvider(this, new ViewModelFactory(requireActivity().getApplication()))
                .get(SettingsViewModel.class);

        binding.btnAddCategory.setOnClickListener(v -> {
            String name = binding.etNewCategoryName.getText() != null
                    ? binding.etNewCategoryName.getText().toString()
                    : "";
            viewModel.createCustomCategory(name, "#0F6D6A", result -> {
                if (!isAdded() || binding == null) return;
                if (result.isValid()) {
                    binding.etNewCategoryName.setText("");
                } else {
                    Snackbar.make(binding.getRoot(), R.string.error_empty_category, Snackbar.LENGTH_SHORT).show();
                }
            });
        });

        binding.btnCloseCategoryManager.setOnClickListener(v -> dismiss());

        viewModel.observeCategories().observe(this, this::renderCategories);

        return new MaterialAlertDialogBuilder(requireContext())
                .setView(binding.getRoot())
                .create();
    }

    private void renderCategories(@Nullable List<CategoryEntity> categories) {
        if (binding == null || categories == null) return;
        binding.containerCategoryRows.removeAllViews();

        for (CategoryEntity cat : categories) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(8, 12, 8, 12);

            TextView tvName = new TextView(requireContext());
            tvName.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            String displayName = CategoryRepository.getLocalizedCategoryName(requireContext(), cat);
            if (cat.isDefault()) {
                displayName = displayName + " (" + getString(R.string.cat_manager_builtin_badge) + ")";
            }
            tvName.setText(displayName);
            tvName.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_onSurface));
            row.addView(tvName);

            if (!cat.isDefault()) {
                ImageButton btnRename = new ImageButton(requireContext());
                btnRename.setImageResource(R.drawable.ic_edit);
                btnRename.setBackgroundResource(android.R.color.transparent);
                btnRename.setContentDescription(getString(R.string.action_edit));
                btnRename.setMinimumWidth(96);
                btnRename.setMinimumHeight(96);
                btnRename.setOnClickListener(v -> showRenameCategoryDialog(cat));
                row.addView(btnRename);

                ImageButton btnDelete = new ImageButton(requireContext());
                btnDelete.setImageResource(R.drawable.ic_delete);
                btnDelete.setBackgroundResource(android.R.color.transparent);
                btnDelete.setContentDescription(getString(R.string.action_delete));
                btnDelete.setMinimumWidth(96);
                btnDelete.setMinimumHeight(96);
                btnDelete.setOnClickListener(v -> viewModel.deleteCustomCategory(cat.getId(), () -> {
                    if (isAdded() && binding != null) {
                        Snackbar.make(binding.getRoot(), R.string.cat_manager_deleted_msg, Snackbar.LENGTH_SHORT).show();
                    }
                }));
                row.addView(btnDelete);
            }

            binding.containerCategoryRows.addView(row);
        }
    }

    private void showRenameCategoryDialog(CategoryEntity category) {
        final EditText input = new EditText(requireContext());
        input.setText(category.getName());
        input.setPadding(48, 32, 48, 32);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.action_edit)
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (dialog, which) -> {
                    String newName = input.getText() != null ? input.getText().toString() : "";
                    viewModel.renameCustomCategory(category.getId(), newName, category.getColor(), null);
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

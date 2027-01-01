package it.niedermann.nextcloud.tables.features.application;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.GridView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.databinding.ActivityEditApplicationBinding;

/// Creates or changes an application
public class EditApplicationActivity extends AbstractApplicationActivity {

    private static final String KEY_APPLICATION = "application";

    private ActivityEditApplicationBinding binding;
    private ApplicationDraft draft;
    private ApplicationNodesAdapter adapter;
    private List<ApplicationItem> items = List.of();
    private boolean loading;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final var application = (TablesApplication) getIntent().getSerializableExtra(KEY_APPLICATION);
        draft = viewModel.getDraft(application);

        binding = ActivityEditApplicationBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        setTitle(application == null ? R.string.create_application : R.string.edit_application);
        applyInsets(binding.toolbar, false);
        applyInsets(binding.content, true);

        if (savedInstanceState == null && application != null) {
            binding.name.setText(application.getName());
            binding.description.setText(application.getDescription());
        }
        binding.icon.setIconResource(ApplicationIcon.getDrawable(draft.getIconName()));
        binding.icon.setOnClickListener(v -> chooseIcon());

        adapter = new ApplicationNodesAdapter(draft, this::editPermissions, this::updateEmpty);
        binding.nodes.setAdapter(adapter);
        adapter.createTouchHelper().attachToRecyclerView(binding.nodes);
        binding.add.setOnClickListener(v -> addItem());
        updateEmpty();

        viewModel.getItems(account).observe(this, items -> {
            this.items = items;
            adapter.setItems(items);
        });
        viewModel.isLoading().observe(this, loading -> {
            this.loading = loading;
            binding.progress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
            invalidateOptionsMenu();
        });
    }

    private void updateEmpty() {
        binding.empty.setVisibility(draft.getNodes().isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void chooseIcon() {
        final var grid = new GridView(this);
        final var size = getResources().getDimensionPixelSize(it.niedermann.nextcloud.tables.ui.R.dimen.spacer_6x);
        final var padding = getResources().getDimensionPixelSize(it.niedermann.nextcloud.tables.ui.R.dimen.spacer_1x);
        grid.setColumnWidth(size);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setPadding(padding, padding, padding, padding);
        grid.setAdapter(new ApplicationIconAdapter(size));

        final var dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.application_icon)
                .setView(grid)
                .setNeutralButton(android.R.string.cancel, null)
                .show();
        grid.setOnItemClickListener((parent, view, position, id) -> {
            draft.setIconName(ApplicationIcon.getNames().get(position));
            binding.icon.setIconResource(ApplicationIcon.getDrawable(draft.getIconName()));
            dialog.dismiss();
        });
    }

    private void addItem() {
        final var available = draft.getAvailableItems(items);
        final var builder = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.application_add_item)
                .setNeutralButton(android.R.string.cancel, null);
        if (available.isEmpty()) {
            builder.setMessage(R.string.application_nothing_to_add);
        } else {
            builder.setItems(available.stream().map(ApplicationFormatter::getTitle).toArray(String[]::new), (dialog, which) -> {
                draft.add(available.get(which).node());
                adapter.notifyItemInserted(draft.getNodes().size() - 1);
                updateEmpty();
            });
        }
        builder.show();
    }

    private void editPermissions(int position) {
        final var permissions = ApplicationFormatter.EDITABLE_PERMISSIONS;
        final var current = draft.getNodes().get(position).permissions();
        final var labels = new String[permissions.length];
        final var checked = new boolean[permissions.length];
        for (int i = 0; i < permissions.length; i++) {
            labels[i] = getString(ApplicationFormatter.getLabel(permissions[i]));
            checked[i] = (current & permissions[i]) != 0;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.application_permissions)
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    var result = current;
                    for (int i = 0; i < permissions.length; i++) {
                        result = checked[i] ? result | permissions[i] : result & ~permissions[i];
                    }
                    draft.setPermissions(position, result);
                    adapter.notifyItemChanged(position);
                })
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_edit_table, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.findItem(R.id.save).setEnabled(!loading);
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.save) {
            save();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void save() {
        final var application = draft.build(String.valueOf(binding.name.getText()), String.valueOf(binding.description.getText()));
        if (application.getName().isEmpty()) {
            binding.nameWrapper.setError(getString(R.string.validation_mandatory));
            return;
        }
        binding.nameWrapper.setError(null);
        finishAfter(viewModel.save(account, application));
    }

    /// @param application `null` to create a new one
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Account account, @Nullable TablesApplication application) {
        return new Intent(context, EditApplicationActivity.class)
                .putExtra(KEY_ACCOUNT, account)
                .putExtra(KEY_APPLICATION, application);
    }
}

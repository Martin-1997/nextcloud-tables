package it.niedermann.nextcloud.tables.features.application;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.databinding.ActivityApplicationBinding;
import it.niedermann.nextcloud.tables.features.share.ManageSharesActivity;
import it.niedermann.nextcloud.tables.features.transfer.TransferTableDialogFragment;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

/// Displays the tables and views of an application
public class ApplicationActivity extends AbstractApplicationActivity {

    private static final String KEY_APPLICATION_ID = "applicationId";

    private ActivityApplicationBinding binding;
    private ApplicationItemsAdapter adapter;
    @Nullable
    private TablesApplication application;
    private List<ApplicationItem> items = List.of();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityApplicationBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        applyInsets(binding.toolbar, false);
        applyInsets(binding.content, true);

        adapter = new ApplicationItemsAdapter(item -> finishAfter(viewModel.open(account, item)));
        binding.items.setAdapter(adapter);

        viewModel.isLoading().observe(this, loading -> binding.progress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE));
        viewModel.getApplication(getIntent().getLongExtra(KEY_APPLICATION_ID, 0)).observe(this, application -> {
            if (application == null) {
                finish();
                return;
            }
            this.application = application;
            setTitle(application.getName());
            binding.description.setText(application.getDescription());
            binding.description.setVisibility(application.getDescription().isBlank() ? View.GONE : View.VISIBLE);
            invalidateOptionsMenu();
            displayItems();
        });
        viewModel.getItems(account).observe(this, items -> {
            this.items = items;
            displayItems();
        });
    }

    private void displayItems() {
        final var selected = application == null ? List.<ApplicationItem>of() : ApplicationItem.select(application.getNodes(), items);
        adapter.setItems(selected);
        binding.empty.setVisibility(selected.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_application, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.setGroupVisible(R.id.owner_actions, application != null && application.isOwnedBy(account));
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (application == null || application.getRemoteId() == null) {
            return super.onOptionsItemSelected(item);
        }

        final var id = item.getItemId();
        if (id == R.id.edit_application) {
            startActivity(EditApplicationActivity.createIntent(this, account, application));
        } else if (id == R.id.share_application) {
            startActivity(ManageSharesActivity.createIntent(this, account, ShareTarget.of(application)));
        } else if (id == R.id.transfer_application) {
            TransferTableDialogFragment.newInstance(account, ShareTarget.of(application))
                    .show(getSupportFragmentManager(), TransferTableDialogFragment.class.getSimpleName());
        } else if (id == R.id.delete_application) {
            final long remoteId = application.getRemoteId();
            new MaterialAlertDialogBuilder(this)
                    .setTitle(getString(R.string.delete_item, application.getName()))
                    .setMessage(getString(R.string.delete_application_message, application.getName()))
                    .setPositiveButton(R.string.simple_delete, (dialog, which) -> finishAfter(viewModel.delete(account, remoteId)))
                    .setNeutralButton(android.R.string.cancel, null)
                    .show();
        } else {
            return super.onOptionsItemSelected(item);
        }
        return true;
    }

    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Account account, @NonNull TablesApplication application) {
        return new Intent(context, ApplicationActivity.class)
                .putExtra(KEY_ACCOUNT, account)
                .putExtra(KEY_APPLICATION_ID, application.getId());
    }
}

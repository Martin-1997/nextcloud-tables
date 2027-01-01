package it.niedermann.nextcloud.tables.features.share;

import static java.util.Objects.requireNonNull;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.databinding.ActivityManageSharesBinding;
import it.niedermann.nextcloud.tables.databinding.DialogShareLinkBinding;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.exception.ExceptionHandler;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;
import it.niedermann.nextcloud.tables.repository.share.Share;
import it.niedermann.nextcloud.tables.repository.share.SharePermission;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

/// Displays and changes who has access to a table, view or application
public class ManageSharesActivity extends AppCompatActivity implements SharesAdapter.Listener {

    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_TARGET = "target";

    private Account account;
    private ShareTarget target;
    private ActivityManageSharesBinding binding;
    private ManageSharesViewModel viewModel;
    private SharesAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler(this));

        account = (Account) requireNonNull(getIntent().getSerializableExtra(KEY_ACCOUNT), KEY_ACCOUNT + " must be provided");
        target = (ShareTarget) requireNonNull(getIntent().getSerializableExtra(KEY_TARGET), KEY_TARGET + " must be provided");

        binding = ActivityManageSharesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        setTitle(getString(R.string.share_item, target.title()));
        applyInsets(binding.toolbar, false);
        applyInsets(binding.scrollView, true);

        viewModel = new ViewModelProvider(this).get(ManageSharesViewModel.class);
        adapter = new SharesAdapter(this);
        binding.shares.setAdapter(adapter);
        binding.receiver.addView(new ShareReceiverEditor(account, this,
                (account, column, term) -> viewModel.searchReceivers(account, term),
                receiver -> showException(viewModel.createShare(account, target, receiver))));
        // There are no public links for applications
        binding.createLink.setVisibility(target.isApplication() ? View.GONE : View.VISIBLE);
        binding.createLink.setOnClickListener(v -> createLink());

        viewModel.getShares().observe(this, this::setShares);
        viewModel.isLoading().observe(this, loading -> binding.progress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE));
        if (viewModel.getShares().getValue() == null) {
            showException(viewModel.load(account, target));
        }
    }

    private void setShares(@NonNull List<Share> shares) {
        adapter.setItems(shares);
        binding.empty.setVisibility(shares.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void createLink() {
        final var dialogBinding = DialogShareLinkBinding.inflate(getLayoutInflater());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.share_create_link)
                .setMessage(R.string.share_link_message)
                .setView(dialogBinding.getRoot())
                .setPositiveButton(R.string.share_create_link, (dialog, which) -> showException(viewModel
                        .createLink(account, target, String.valueOf(dialogBinding.password.getText()))
                        .thenRunAsync(() -> Toast.makeText(this, R.string.share_link_created, Toast.LENGTH_SHORT).show(), ContextCompat.getMainExecutor(this))))
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public void onEditPermissions(@NonNull Share share) {
        if (target.isApplication()) {
            // Chosen for each table and view of the application
            return;
        }

        final var permissions = share.type().getSupportedPermissions();
        final var labels = permissions.stream().map(permission -> getString(ShareFormatter.getLabel(permission))).toArray(String[]::new);
        final var selected = EnumSet.noneOf(SharePermission.class);
        selected.addAll(share.permissions());
        final var checked = new boolean[permissions.size()];
        for (int i = 0; i < checked.length; i++) {
            checked[i] = selected.contains(permissions.get(i));
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(ShareFormatter.getTitle(this, share))
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    if (isChecked) {
                        selected.add(permissions.get(which));
                    } else {
                        selected.remove(permissions.get(which));
                    }
                })
                .setPositiveButton(R.string.simple_save, (dialog, which) -> showException(viewModel.setPermissions(account, target, share, selected)))
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public void onCopyLink(@NonNull Share share) {
        final var url = share.getUrl(account);
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(getString(R.string.share_link), url));
        // Newer versions of Android display a confirmation themselves
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, R.string.share_link_copied, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRemove(@NonNull Share share) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.share_remove)
                .setMessage(getString(R.string.share_remove_message, ShareFormatter.getTitle(this, share)))
                .setPositiveButton(R.string.share_remove, (dialog, which) -> showException(viewModel.deleteShare(account, target, share)))
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    private void showException(@NonNull CompletableFuture<Void> request) {
        request.whenCompleteAsync((result, throwable) -> {
            if (throwable == null || !getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                return;
            }

            final var cause = throwable instanceof CompletionException && throwable.getCause() != null ? throwable.getCause() : throwable;
            if (cause instanceof RequestRejectedException) {
                new MaterialAlertDialogBuilder(this)
                        .setMessage(cause.getMessage())
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
            } else {
                ExceptionDialogFragment.newInstance(cause, account).show(getSupportFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void applyInsets(@NonNull View target, boolean bottom) {
        ViewCompat.setOnApplyWindowInsetsListener(target, (v, windowInsets) -> {
            final var insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            final var mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            mlp.leftMargin = insets.left;
            mlp.rightMargin = insets.right;
            if (bottom) {
                mlp.bottomMargin = insets.bottom;
            }
            v.setLayoutParams(mlp);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Account account, @NonNull ShareTarget target) {
        return new Intent(context, ManageSharesActivity.class)
                .putExtra(KEY_ACCOUNT, account)
                .putExtra(KEY_TARGET, target);
    }
}

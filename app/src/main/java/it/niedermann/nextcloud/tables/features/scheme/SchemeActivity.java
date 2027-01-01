package it.niedermann.nextcloud.tables.features.scheme;

import static java.util.Objects.requireNonNull;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.databinding.ActivitySchemeBinding;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.exception.ExceptionHandler;
import it.niedermann.nextcloud.tables.repository.scheme.TableScheme;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

/// Exports the scheme of a table, applies another one to it or creates a new table from a scheme
public class SchemeActivity extends AppCompatActivity {

    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_TABLE = "table";
    /// Not all file managers know the type of JSON files
    private static final String[] MIME_TYPES = {TableScheme.MIME_TYPE, "text/plain", "application/octet-stream"};

    private final ActivityResultLauncher<String> createFile = registerForActivityResult(
            new ActivityResultContracts.CreateDocument(TableScheme.MIME_TYPE), this::export);
    private final ActivityResultLauncher<String[]> chooseFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::openFile);

    private Account account;
    @Nullable
    private ShareTarget table;
    private ActivitySchemeBinding binding;
    private SchemeViewModel viewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler(this));

        account = (Account) requireNonNull(getIntent().getSerializableExtra(KEY_ACCOUNT), KEY_ACCOUNT + " must be provided");
        table = (ShareTarget) getIntent().getSerializableExtra(KEY_TABLE);

        binding = ActivitySchemeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        setTitle(table == null ? R.string.scheme_create_table : R.string.scheme);
        if (table != null) {
            binding.toolbar.setSubtitle(table.title());
        }
        applyInsets(binding.toolbar, false);
        applyInsets(binding.content, true);

        viewModel = new ViewModelProvider(this).get(SchemeViewModel.class);
        binding.hint.setText(table == null ? R.string.scheme_create_hint : R.string.scheme_hint);
        binding.exportFile.setVisibility(table == null ? View.GONE : View.VISIBLE);
        binding.exportFile.setOnClickListener(v -> createFile.launch(requireNonNull(table).title().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_") + ".json"));
        final var canApply = table == null || account.getTablesVersion() != null && account.getTablesVersion().supportsSchemeChanges();
        binding.chooseFile.setVisibility(canApply ? View.VISIBLE : View.GONE);
        binding.chooseFile.setOnClickListener(v -> chooseFile.launch(MIME_TYPES));
        binding.apply.setText(table == null ? R.string.scheme_create_table : R.string.scheme_apply);
        binding.apply.setOnClickListener(v -> confirm());

        viewModel.getState().observe(this, state -> {
            binding.preview.setText(SchemeFormatter.format(this, state));
            updateButtons();
        });
        viewModel.isLoading().observe(this, loading -> {
            binding.progress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
            updateButtons();
        });
    }

    private void updateButtons() {
        final var state = viewModel.getState().getValue();
        final var idle = !Boolean.TRUE.equals(viewModel.isLoading().getValue());
        binding.exportFile.setEnabled(idle);
        binding.chooseFile.setEnabled(idle);
        binding.apply.setEnabled(idle && state != null && (state.changes() == null || !state.changes().isEmpty()));
    }

    /// @param uri `null` if the user did not choose a file
    private void export(@Nullable Uri uri) {
        if (uri != null && table != null) {
            handle(viewModel.export(account, table.remoteId(), uri), () ->
                    Toast.makeText(this, R.string.export_done, Toast.LENGTH_SHORT).show());
        }
    }

    /// @param uri `null` if the user did not choose a file
    private void openFile(@Nullable Uri uri) {
        if (uri != null) {
            handle(viewModel.openFile(account, getRemoteId(), uri), () -> {
            });
        }
    }

    private void confirm() {
        final var state = viewModel.getState().getValue();
        if (state == null) {
            return;
        }

        if (state.changes() == null || state.changes().removedColumns().isEmpty()) {
            apply();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.scheme_apply)
                .setMessage(getString(R.string.scheme_removed_columns_warning, String.join(", ", state.changes().removedColumns())))
                .setPositiveButton(R.string.scheme_apply, (dialog, which) -> apply())
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    private void apply() {
        handle(viewModel.apply(account, getRemoteId()), () -> {
            Toast.makeText(this, table == null ? R.string.scheme_table_created : R.string.scheme_applied, Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    @Nullable
    private Long getRemoteId() {
        return table == null ? null : table.remoteId();
    }

    private void handle(@NonNull CompletableFuture<Void> future, @NonNull Runnable onSuccess) {
        future.whenCompleteAsync((result, exception) -> {
            if (!getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                return;
            }
            if (exception == null) {
                onSuccess.run();
                return;
            }

            final var cause = exception instanceof CompletionException && exception.getCause() != null ? exception.getCause() : exception;
            if (cause instanceof TableScheme.InvalidSchemeException) {
                showMessage(getString(R.string.scheme_invalid));
            } else if (cause instanceof RequestRejectedException) {
                showMessage(String.valueOf(cause.getMessage()));
            } else {
                ExceptionDialogFragment.newInstance(cause, account).show(getSupportFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void showMessage(@NonNull String message) {
        new MaterialAlertDialogBuilder(this)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void applyInsets(@NonNull View target, boolean bottom) {
        ViewCompat.setOnApplyWindowInsetsListener(target, (v, windowInsets) -> {
            final var insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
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

    /// @param table `null` for creating a new one
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Account account, @Nullable ShareTarget table) {
        return new Intent(context, SchemeActivity.class)
                .putExtra(KEY_ACCOUNT, account)
                .putExtra(KEY_TABLE, table);
    }
}

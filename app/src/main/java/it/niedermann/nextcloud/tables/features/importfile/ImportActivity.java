package it.niedermann.nextcloud.tables.features.importfile;

import static java.util.Objects.requireNonNull;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.View;
import android.view.ViewGroup;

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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.databinding.ActivityImportFileBinding;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.exception.ExceptionHandler;
import it.niedermann.nextcloud.tables.repository.TablesRepository;
import it.niedermann.nextcloud.tables.repository.importer.ColumnMapping;
import it.niedermann.nextcloud.tables.repository.importer.ImportFile;
import it.niedermann.nextcloud.tables.repository.importer.ImportResult;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;

/// Lets the user choose a file, assign its columns and import it into an existing or a new table
public class ImportActivity extends AppCompatActivity {

    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_TABLE = "table";
    private static final String[] MIME_TYPES = {
            "text/csv",
            "text/comma-separated-values",
            "text/plain",
            "application/csv",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.oasis.opendocument.spreadsheet",
    };

    private final ActivityResultLauncher<String[]> chooseFile = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::openFile);

    private Account account;
    @Nullable
    private Table table;
    private ActivityImportFileBinding binding;
    private ImportViewModel viewModel;
    /// Can be chosen as target, empty when importing into a new table
    private List<FullColumn> columns = List.of();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler(this));

        account = (Account) requireNonNull(getIntent().getSerializableExtra(KEY_ACCOUNT), KEY_ACCOUNT + " must be provided");
        table = (Table) getIntent().getSerializableExtra(KEY_TABLE);

        binding = ActivityImportFileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        setTitle(table == null ? R.string.import_table : R.string.import_file);
        if (table != null) {
            binding.toolbar.setSubtitle(table.getTitle());
        }
        applyInsets(binding.toolbar, false);
        applyInsets(binding.content, true);

        viewModel = new ViewModelProvider(this).get(ImportViewModel.class);
        final var adapter = new ImportColumnsAdapter(this::chooseMapping);
        binding.columns.setAdapter(adapter);
        binding.chooseFile.setOnClickListener(v -> chooseFile.launch(MIME_TYPES));
        binding.startImport.setOnClickListener(v -> startImport());

        final var version = account.getTablesVersion();
        final var isSupported = version != null && version.supportsImport();
        binding.chooseFile.setEnabled(isSupported);
        binding.hint.setText(isSupported ? R.string.import_hint : R.string.import_not_supported);

        viewModel.getState().observe(this, state -> {
            adapter.setState(state);
            binding.fileName.setText(state.file().name());
            binding.noColumns.setVisibility(state.mappings().isEmpty() ? View.VISIBLE : View.GONE);
            updateButtons();
        });
        viewModel.isLoading().observe(this, loading -> {
            binding.progress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
            binding.chooseFile.setEnabled(isSupported && !loading);
            updateButtons();
        });

        if (table != null) {
            new TablesRepository(this).getNotDeletedColumns(table).whenCompleteAsync((result, exception) -> {
                if (exception == null) {
                    columns = result.stream().filter(column -> column.getColumn().getRemoteId() != null).toList();
                } else {
                    showException(exception);
                }
            }, ContextCompat.getMainExecutor(this));
        }
    }

    private void updateButtons() {
        final var state = viewModel.getState().getValue();
        binding.startImport.setEnabled(state != null && !state.mappings().isEmpty() && !Boolean.TRUE.equals(viewModel.isLoading().getValue()));
    }

    private boolean canCreateColumns() {
        return table == null || table.hasManagePermission();
    }

    /// @param uri `null` if the user did not choose a file
    private void openFile(@Nullable Uri uri) {
        if (uri != null) {
            handleException(viewModel.openFile(account, table == null ? null : table.getRemoteId(), canCreateColumns(), uri));
        }
    }

    private void chooseMapping(int position) {
        final var state = viewModel.getState().getValue();
        if (state == null || Boolean.TRUE.equals(viewModel.isLoading().getValue())) {
            return;
        }

        final var title = state.preview().columns().get(position).title();
        final var options = getOptions(title, columns, canCreateColumns());
        final var labels = options.stream().map(option -> ImportColumnsAdapter.getLabel(this, option)).toArray(String[]::new);
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setSingleChoiceItems(labels, options.indexOf(state.mappings().get(position)), (dialog, which) -> {
                    viewModel.setMapping(position, options.get(which));
                    dialog.dismiss();
                })
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    /// @param title of the column in the file
    @NonNull
    static List<ColumnMapping> getOptions(@NonNull String title, @NonNull List<FullColumn> columns, boolean canCreateColumns) {
        final var options = new ArrayList<ColumnMapping>();
        options.add(new ColumnMapping.Ignore());
        columns.forEach(column -> options.add(new ColumnMapping.Existing(column.getColumn().getRemoteId(), column.getColumn().getTitle())));
        if (canCreateColumns) {
            ColumnMapping.TYPES_FOR_NEW_COLUMNS.forEach(type -> options.add(new ColumnMapping.Create(title, type)));
        }
        return options;
    }

    private void startImport() {
        final var state = viewModel.getState().getValue();
        if (state == null) {
            return;
        }

        if (ColumnMapping.hasDuplicates(state.mappings())) {
            showMessage(getString(R.string.import_duplicate_columns));
        } else if (state.mappings().stream().allMatch(ColumnMapping.Ignore.class::isInstance)) {
            showMessage(getString(R.string.import_all_ignored));
        } else {
            handleException(viewModel.startImport(account).thenAcceptAsync(this::showResult, ContextCompat.getMainExecutor(this)));
        }
    }

    private void showResult(@NonNull ImportResult result) {
        if (!getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(result.inBackground() ? R.string.import_file : R.string.import_done)
                .setMessage(getMessage(this, result))
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener(dialog -> finish())
                .show();
    }

    @NonNull
    static String getMessage(@NonNull Context context, @NonNull ImportResult result) {
        if (result.inBackground()) {
            return context.getString(R.string.import_in_background);
        }

        final var lines = new ArrayList<String>();
        lines.add(context.getString(R.string.import_result_inserted, result.insertedRows()));
        if (result.updatedRows() > 0) {
            lines.add(context.getString(R.string.import_result_updated, result.updatedRows()));
        }
        if (result.createdColumns() > 0) {
            lines.add(context.getString(R.string.import_result_columns, result.createdColumns()));
        }
        if (result.parsingErrors() > 0) {
            lines.add(context.getString(R.string.import_result_parsing_errors, result.parsingErrors()));
        }
        if (result.errors() > 0) {
            lines.add(context.getString(R.string.import_result_errors, result.errors()));
        }
        return String.join("\n", lines);
    }

    private void handleException(@NonNull CompletableFuture<Void> future) {
        future.whenCompleteAsync((result, exception) -> {
            if (exception != null) {
                showException(exception);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void showException(@NonNull Throwable throwable) {
        if (!getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            return;
        }

        final var cause = throwable instanceof CompletionException && throwable.getCause() != null ? throwable.getCause() : throwable;
        if (cause instanceof RequestRejectedException) {
            showMessage(String.valueOf(cause.getMessage()));
        } else if (cause instanceof ImportViewModel.FileTooLargeException) {
            showMessage(getString(R.string.import_file_too_large, Formatter.formatShortFileSize(this, ImportFile.MAX_SIZE)));
        } else {
            ExceptionDialogFragment.newInstance(cause, account).show(getSupportFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
        }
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

    /// @param table `null` to import into a new table
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Account account, @Nullable Table table) {
        return new Intent(context, ImportActivity.class)
                .putExtra(KEY_ACCOUNT, account)
                .putExtra(KEY_TABLE, table);
    }
}

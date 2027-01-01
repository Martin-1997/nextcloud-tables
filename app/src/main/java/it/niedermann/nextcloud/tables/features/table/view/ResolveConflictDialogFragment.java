package it.niedermann.nextcloud.tables.features.table.view;

import android.app.Dialog;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.LocalChange;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.repository.TablesRepository.ChangeDetails;
import it.niedermann.nextcloud.tables.util.CellValueFormatter;

/// Asks the user one by one about cells which have been changed on this device and on the server.
public class ResolveConflictDialogFragment extends DialogFragment {

    private static final String TAG = ResolveConflictDialogFragment.class.getSimpleName();
    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_CHANGES = "changes";

    private Account account;
    private ArrayList<LocalChange> changes;
    private ViewTableViewModel viewModel;
    private CellValueFormatter formatter;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final var args = requireArguments();
        account = (Account) args.getSerializable(KEY_ACCOUNT);
        //noinspection unchecked
        changes = (ArrayList<LocalChange>) args.getSerializable(KEY_CHANGES);
        viewModel = new ViewModelProvider(requireParentFragment()).get(ViewTableViewModel.class);
        formatter = new CellValueFormatter(requireContext());
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        final var change = changes.get(0);
        final var deleted = change.isRowDeletedOnServer();

        // Listeners are set as soon as the details are available
        final var dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(deleted ? R.string.conflict_row_deleted_title : R.string.conflict_cell_title)
                .setMessage(R.string.simple_loading)
                .setPositiveButton(deleted ? R.string.conflict_restore_row : R.string.conflict_keep_mine, null)
                .setNegativeButton(deleted ? R.string.simple_delete : R.string.conflict_use_server, null)
                .setNeutralButton(R.string.conflict_later, null)
                .create();

        dialog.setOnShowListener(d -> {
            setButtonsEnabled(dialog, false);
            viewModel.getChangeDetails(account, change).whenCompleteAsync((details, exception) -> {
                if (!isAdded()) {
                    return;
                }

                if (exception != null) {
                    showException(exception);
                    dismissAllowingStateLoss();

                } else if (details.isEmpty()) {
                    // Row or column disappeared in the meantime, there is nothing left to decide.
                    next();

                } else {
                    bind(dialog, change, details.get());
                }
            }, ContextCompat.getMainExecutor(requireContext()));
        });

        return dialog;
    }

    private void bind(@NonNull AlertDialog dialog, @NonNull LocalChange change, @NonNull ChangeDetails details) {
        final var column = details.column().getColumn();
        final var rowTitle = getRowTitle(details);

        if (change.isRowDeletedOnServer()) {
            dialog.setMessage(getString(R.string.conflict_row_deleted_message, rowTitle));
            onClick(dialog, AlertDialog.BUTTON_POSITIVE, () -> viewModel.restoreRowDeletedOnServer(account, change.getRowId()));
            onClick(dialog, AlertDialog.BUTTON_NEGATIVE, () -> viewModel.discardRowDeletedOnServer(change.getRowId()));

        } else {
            final var empty = getString(R.string.conflict_empty_value);
            dialog.setMessage(getString(R.string.conflict_cell_message,
                    column.getTitle(),
                    rowTitle,
                    formatter.format(details.column(), details.rowData().get(column.getId())).orElse(empty),
                    formatter.format(details.column(), details.serverValue()).orElse(empty)));
            onClick(dialog, AlertDialog.BUTTON_POSITIVE, () -> viewModel.keepLocalValue(account, change, details.column()));
            onClick(dialog, AlertDialog.BUTTON_NEGATIVE, () -> viewModel.useServerValue(account, change, details.column()));
        }

        setButtonsEnabled(dialog, true);
    }

    private void onClick(@NonNull AlertDialog dialog, int button, @NonNull Resolution resolution) {
        dialog.getButton(button).setOnClickListener(v -> {
            setButtonsEnabled(dialog, false);
            resolution.apply().whenCompleteAsync((result, exception) -> {
                if (!isAdded()) {
                    return;
                }

                if (exception != null) {
                    showException(exception);
                    dismissAllowingStateLoss();
                } else {
                    next();
                }
            }, ContextCompat.getMainExecutor(requireContext()));
        });
    }

    private void setButtonsEnabled(@NonNull AlertDialog dialog, boolean enabled) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(enabled);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(enabled);
    }

    /// @return first value of the row, which usually is what the user recognizes it by
    @NonNull
    private String getRowTitle(@NonNull ChangeDetails details) {
        return details.columns().stream()
                .map(column -> formatter.format(column, details.rowData().get(column.getColumn().getId())))
                .flatMap(Optional::stream)
                .findFirst()
                .orElseGet(() -> getString(R.string.conflict_empty_value));
    }

    private void next() {
        final var current = changes.get(0);
        final var remaining = changes.stream()
                .skip(1)
                // The decision about a deleted row covers all of its cells
                .filter(change -> !current.isRowDeletedOnServer() || change.getRowId() != current.getRowId())
                .toList();
        final var fragmentManager = getParentFragmentManager();

        dismissAllowingStateLoss();

        if (remaining.isEmpty()) {
            Toast.makeText(requireContext(), R.string.conflict_all_resolved, Toast.LENGTH_SHORT).show();
        } else if (!fragmentManager.isStateSaved()) {
            show(fragmentManager, account, remaining);
        }
    }

    private void showException(@NonNull Throwable exception) {
        final var fragmentManager = getParentFragmentManager();
        if (!fragmentManager.isStateSaved()) {
            ExceptionDialogFragment.newInstance(exception, account).show(fragmentManager, ExceptionDialogFragment.class.getSimpleName());
        }
    }

    /// Must be called with the child [FragmentManager] of a [ViewTableFragment]
    public static void show(@NonNull FragmentManager fragmentManager,
                            @NonNull Account account,
                            @NonNull List<LocalChange> changes) {
        final var args = new Bundle();
        args.putSerializable(KEY_ACCOUNT, Objects.requireNonNull(account));
        args.putSerializable(KEY_CHANGES, (Serializable) new ArrayList<>(changes));

        final var fragment = new ResolveConflictDialogFragment();
        fragment.setArguments(args);
        fragment.show(fragmentManager, TAG);
    }

    private interface Resolution {
        @NonNull
        CompletableFuture<Void> apply();
    }
}

package it.niedermann.nextcloud.tables.features.transfer;

import static java.util.Objects.requireNonNull;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.databinding.DialogTransferTableBinding;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.share.ShareReceiverEditor;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsAutocompleteResult;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

/// Lets the owner of a table choose somebody else as owner
public class TransferTableDialogFragment extends DialogFragment {

    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_TABLE = "table";

    private Account account;
    private ShareTarget table;
    private TransferTableViewModel viewModel;

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        account = (Account) requireNonNull(requireArguments().getSerializable(KEY_ACCOUNT));
        table = (ShareTarget) requireNonNull(requireArguments().getSerializable(KEY_TABLE));
        viewModel = new ViewModelProvider(this).get(TransferTableViewModel.class);

        final var binding = DialogTransferTableBinding.inflate(getLayoutInflater());
        final var editor = new ShareReceiverEditor(account, requireContext(),
                getString(R.string.transfer_table_new_owner), TransferTableViewModel.ONLY_USERS,
                (account, column, term) -> viewModel.searchUsers(account, term),
                this::confirm);
        binding.newOwner.addView(editor);
        viewModel.isTransferring().observe(this, transferring -> {
            binding.progress.setVisibility(transferring ? View.VISIBLE : View.INVISIBLE);
            editor.setEnabled(!transferring);
            setCancelable(!transferring);
        });

        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.transfer_item, table.title()))
                .setView(binding.getRoot())
                .setNeutralButton(android.R.string.cancel, null)
                .create();
    }

    private void confirm(@NonNull OcsAutocompleteResult newOwner) {
        if (newOwner.id().equals(account.getUserName())) {
            Toast.makeText(requireContext(), table.isApplication() ? R.string.transfer_application_already_owner : R.string.transfer_table_already_owner, Toast.LENGTH_SHORT).show();
            return;
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.transfer_item, table.title()))
                .setMessage(getString(table.isApplication() ? R.string.transfer_application_message : R.string.transfer_table_message, newOwner.label()))
                .setPositiveButton(R.string.transfer_table, (dialog, which) -> transfer(newOwner))
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    private void transfer(@NonNull OcsAutocompleteResult newOwner) {
        final var context = requireContext().getApplicationContext();
        viewModel.transfer(account, table, newOwner.id()).whenCompleteAsync((result, exception) -> {
            if (exception == null) {
                Toast.makeText(context, context.getString(R.string.transfer_table_done, newOwner.label()), Toast.LENGTH_LONG).show();
            }
            if (!isAdded() || getParentFragmentManager().isStateSaved()) {
                return;
            }
            if (exception == null) {
                dismiss();
            } else {
                ExceptionDialogFragment.newInstance(exception, account).show(getParentFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
            }
        }, ContextCompat.getMainExecutor(context));
    }

    @NonNull
    public static TransferTableDialogFragment newInstance(@NonNull Account account, @NonNull ShareTarget table) {
        final var args = new Bundle();
        args.putSerializable(KEY_ACCOUNT, account);
        args.putSerializable(KEY_TABLE, table);
        final var fragment = new TransferTableDialogFragment();
        fragment.setArguments(args);
        return fragment;
    }
}

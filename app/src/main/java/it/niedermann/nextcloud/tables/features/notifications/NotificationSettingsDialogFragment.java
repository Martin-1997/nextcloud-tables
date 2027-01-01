package it.niedermann.nextcloud.tables.features.notifications;

import static java.util.Objects.requireNonNull;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.databinding.DialogNotificationSettingsBinding;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.repository.notification.NotificationSetting;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

/// Lets the user choose which changes of a table or view cause a notification. Changes are saved immediately.
public class NotificationSettingsDialogFragment extends DialogFragment {

    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_TARGET = "target";

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        final var account = (Account) requireNonNull(requireArguments().getSerializable(KEY_ACCOUNT));
        final var target = (ShareTarget) requireNonNull(requireArguments().getSerializable(KEY_TARGET));
        final var viewModel = new ViewModelProvider(this).get(NotificationSettingsViewModel.class);
        final var binding = DialogNotificationSettingsBinding.inflate(getLayoutInflater());
        final var switches = Map.of(
                NotificationSetting.CONTENT, binding.content,
                NotificationSetting.STRUCTURE, binding.structure,
                NotificationSetting.ASSIGNED, binding.assigned);

        switches.forEach((setting, view) -> view.setOnClickListener(v ->
                showException(account, viewModel.setEnabled(account, target, setting, view.isChecked()), false)));
        viewModel.getState().observe(this, state -> apply(binding, switches, state));
        if (savedInstanceState == null) {
            showException(account, viewModel.load(account, target), true);
        }

        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.notifications_of, target.title()))
                .setView(binding.getRoot())
                .setPositiveButton(R.string.simple_close, null)
                .create();
    }

    private static void apply(@NonNull DialogNotificationSettingsBinding binding,
                              @NonNull Map<NotificationSetting, MaterialSwitch> switches,
                              @NonNull NotificationSettingsViewModel.State state) {
        final var enabled = state.enabled();
        binding.progress.setVisibility(enabled == null || !state.saving().isEmpty() ? View.VISIBLE : View.INVISIBLE);
        switches.forEach((setting, view) -> {
            view.setEnabled(enabled != null && !state.saving().contains(setting));
            view.setChecked(enabled != null && enabled.contains(setting));
        });
    }

    private void showException(@NonNull Account account, @NonNull CompletableFuture<Void> future, boolean dismiss) {
        future.whenCompleteAsync((result, exception) -> {
            if (exception != null && isAdded() && !getParentFragmentManager().isStateSaved()) {
                ExceptionDialogFragment.newInstance(exception, account).show(getParentFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
                if (dismiss) {
                    dismiss();
                }
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    @NonNull
    public static NotificationSettingsDialogFragment newInstance(@NonNull Account account, @NonNull ShareTarget target) {
        final var args = new Bundle();
        args.putSerializable(KEY_ACCOUNT, account);
        args.putSerializable(KEY_TARGET, target);
        final var fragment = new NotificationSettingsDialogFragment();
        fragment.setArguments(args);
        return fragment;
    }
}

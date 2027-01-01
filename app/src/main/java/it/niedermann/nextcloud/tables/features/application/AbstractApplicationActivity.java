package it.niedermann.nextcloud.tables.features.application;

import static java.util.Objects.requireNonNull;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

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

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.exception.ExceptionHandler;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;

abstract class AbstractApplicationActivity extends AppCompatActivity {

    protected static final String KEY_ACCOUNT = "account";

    protected Account account;
    protected ApplicationViewModel viewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler(this));
        account = (Account) requireNonNull(getIntent().getSerializableExtra(KEY_ACCOUNT), KEY_ACCOUNT + " must be provided");
        viewModel = new ViewModelProvider(this).get(ApplicationViewModel.class);
    }

    /// Closes this screen after the `request` or explains why it failed
    protected void finishAfter(@NonNull CompletableFuture<Void> request) {
        request.whenCompleteAsync((result, throwable) -> {
            if (throwable == null) {
                finish();
                return;
            }
            if (!getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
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

    protected void applyInsets(@NonNull View target, boolean bottom) {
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
}

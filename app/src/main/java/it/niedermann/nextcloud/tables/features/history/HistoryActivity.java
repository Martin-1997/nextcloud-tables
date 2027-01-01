package it.niedermann.nextcloud.tables.features.history;

import static java.util.Objects.requireNonNull;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.databinding.ActivityHistoryBinding;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.exception.ExceptionHandler;
import it.niedermann.nextcloud.tables.repository.activity.ActivityTarget;

/// Displays who changed a table, view or row
public class HistoryActivity extends AppCompatActivity {

    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_TARGET = "target";

    @Nullable
    private Throwable displayedException;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler(this));

        final var account = (Account) requireNonNull(getIntent().getSerializableExtra(KEY_ACCOUNT), KEY_ACCOUNT + " must be provided");
        final var target = (ActivityTarget) requireNonNull(getIntent().getSerializableExtra(KEY_TARGET), KEY_TARGET + " must be provided");

        final var binding = ActivityHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        setTitle(target.type() == ActivityTarget.Type.ROW ? R.string.activity_row : R.string.activity);
        binding.toolbar.setSubtitle(target.title());
        applyInsets(binding.toolbar, false);
        applyInsets(binding.content, true);

        final var viewModel = new ViewModelProvider(this).get(HistoryViewModel.class);
        final var adapter = new HistoryAdapter();
        binding.activities.setAdapter(adapter);
        binding.loadMore.setOnClickListener(v -> viewModel.loadMore(account, target));
        viewModel.getState().observe(this, state -> {
            adapter.submitList(state.activities());
            binding.progress.setVisibility(state.loading() ? View.VISIBLE : View.INVISIBLE);
            binding.loadMore.setVisibility(state.next() != null && !state.loading() ? View.VISIBLE : View.GONE);
            binding.empty.setVisibility(state.activities().isEmpty() && !state.loading() && state.exception() == null ? View.VISIBLE : View.GONE);

            if (state.exception() != null && state.exception() != displayedException) {
                displayedException = state.exception();
                ExceptionDialogFragment.newInstance(state.exception(), account).show(getSupportFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
            }
        });

        if (savedInstanceState == null) {
            viewModel.loadMore(account, target);
        }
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

    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Account account, @NonNull ActivityTarget target) {
        return new Intent(context, HistoryActivity.class)
                .putExtra(KEY_ACCOUNT, account)
                .putExtra(KEY_TARGET, target);
    }
}

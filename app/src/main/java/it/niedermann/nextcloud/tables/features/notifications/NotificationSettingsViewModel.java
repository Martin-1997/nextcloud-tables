package it.niedermann.nextcloud.tables.features.notifications;

import android.app.Application;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.repository.NotificationRepository;
import it.niedermann.nextcloud.tables.repository.notification.NotificationSetting;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

public class NotificationSettingsViewModel extends AndroidViewModel {

    private final NotificationRepository notificationRepository;
    private final MutableLiveData<State> state = new MutableLiveData<>(new State(null, Set.of()));

    public NotificationSettingsViewModel(@NonNull Application application) {
        this(application, new NotificationRepository(application));
    }

    @VisibleForTesting
    NotificationSettingsViewModel(@NonNull Application application, @NonNull NotificationRepository notificationRepository) {
        super(application);
        this.notificationRepository = notificationRepository;
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    @MainThread
    @NonNull
    public CompletableFuture<Void> load(@NonNull Account account, @NonNull ShareTarget target) {
        return notificationRepository.getSettings(account, target)
                .thenAcceptAsync(enabled -> state.setValue(new State(enabled, Set.of())), ContextCompat.getMainExecutor(getApplication()));
    }

    /// Displays the previous value again if the server does not accept the change
    @MainThread
    @NonNull
    public CompletableFuture<Void> setEnabled(@NonNull Account account, @NonNull ShareTarget target, @NonNull NotificationSetting setting, boolean enabled) {
        final var current = state.getValue();
        if (current == null || current.enabled() == null || current.saving().contains(setting) || current.enabled().contains(setting) == enabled) {
            return CompletableFuture.completedFuture(null);
        }

        state.setValue(new State(with(current.enabled(), setting, enabled), with(current.saving(), setting, true)));
        return notificationRepository.setEnabled(account, target, setting, enabled).whenCompleteAsync((result, exception) -> {
            final var latest = state.getValue();
            if (latest != null && latest.enabled() != null) {
                state.setValue(new State(with(latest.enabled(), setting, (exception == null) == enabled), with(latest.saving(), setting, false)));
            }
        }, ContextCompat.getMainExecutor(getApplication()));
    }

    @NonNull
    private static Set<NotificationSetting> with(@NonNull Set<NotificationSetting> settings, @NonNull NotificationSetting setting, boolean contained) {
        final var result = EnumSet.noneOf(NotificationSetting.class);
        result.addAll(settings);
        if (contained) {
            result.add(setting);
        } else {
            result.remove(setting);
        }
        return result;
    }

    /// @param enabled `null` until the settings have been loaded
    /// @param saving  settings whose change has not been confirmed by the server yet
    public record State(
            @Nullable Set<NotificationSetting> enabled,
            @NonNull Set<NotificationSetting> saving
    ) {
    }
}

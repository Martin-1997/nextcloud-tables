package it.niedermann.nextcloud.tables.features.history;

import android.app.Application;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.repository.ActivityRepository;
import it.niedermann.nextcloud.tables.repository.activity.Activity;
import it.niedermann.nextcloud.tables.repository.activity.ActivityTarget;

public class HistoryViewModel extends AndroidViewModel {

    private final ActivityRepository activityRepository;
    private final MutableLiveData<State> state = new MutableLiveData<>(new State(List.of(), ActivityRepository.LATEST, false, null));

    public HistoryViewModel(@NonNull Application application) {
        this(application, new ActivityRepository(application));
    }

    @VisibleForTesting
    HistoryViewModel(@NonNull Application application, @NonNull ActivityRepository activityRepository) {
        super(application);
        this.activityRepository = activityRepository;
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    /// Does nothing if older activities are already being loaded or do not exist
    @MainThread
    public void loadMore(@NonNull Account account, @NonNull ActivityTarget target) {
        final var current = state.getValue();
        if (current == null || current.loading() || current.next() == null) {
            return;
        }

        state.setValue(new State(current.activities(), current.next(), true, null));
        activityRepository.getActivities(account, target, current.next()).whenCompleteAsync((page, exception) -> state.setValue(exception == null
                ? new State(Stream.concat(current.activities().stream(), page.activities().stream()).toList(), page.next(), false, null)
                : new State(current.activities(), current.next(), false, exception)), ContextCompat.getMainExecutor(getApplication()));
    }

    /// @param next      `null` if all activities have been loaded
    /// @param exception `null` if the last request did not fail
    public record State(
            @NonNull List<Activity> activities,
            @Nullable Long next,
            boolean loading,
            @Nullable Throwable exception
    ) {
    }
}

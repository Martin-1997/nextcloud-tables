package it.niedermann.nextcloud.tables.features.application;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;

import it.niedermann.android.reactivelivedata.ReactiveLiveData;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.repository.AccountRepository;
import it.niedermann.nextcloud.tables.repository.ApplicationRepository;
import it.niedermann.nextcloud.tables.repository.TablesRepository;

public class ApplicationViewModel extends AndroidViewModel {

    private final ApplicationRepository applicationRepository;
    private final Function<Account, CompletableFuture<Void>> synchronize;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    @Nullable
    private ApplicationDraft draft;

    public ApplicationViewModel(@NonNull Application application) {
        this(application, new ApplicationRepository(application), new AccountRepository(application)::scheduleSynchronization);
    }

    @VisibleForTesting
    ApplicationViewModel(@NonNull Application application,
                         @NonNull ApplicationRepository applicationRepository,
                         @NonNull Function<Account, CompletableFuture<Void>> synchronize) {
        super(application);
        this.applicationRepository = applicationRepository;
        this.synchronize = synchronize;
    }

    /// @return `null` if the application has been deleted or is not accessible anymore
    @NonNull
    public LiveData<TablesApplication> getApplication(long id) {
        return new TablesRepository(getApplication()).getApplication$(id);
    }

    /// @return all tables and views which are known to the server
    @NonNull
    public LiveData<List<ApplicationItem>> getItems(@NonNull Account account) {
        final var tablesRepository = new TablesRepository(getApplication());
        return new ReactiveLiveData<>(tablesRepository.getNotDeletedTables$(account))
                .combineWith(() -> tablesRepository.getNotDeletedViews$(account))
                .map(args -> ApplicationItem.of(args.first, args.second));
    }

    @NonNull
    public CompletableFuture<Void> open(@NonNull Account account, @NonNull ApplicationItem item) {
        return new AccountRepository(getApplication()).setCurrentTable(account.getId(), item.tableId(), item.viewId());
    }

    /// Keeps the draft when the device is rotated
    @NonNull
    public ApplicationDraft getDraft(@Nullable TablesApplication application) {
        if (draft == null) {
            draft = new ApplicationDraft(application);
        }
        return draft;
    }

    @NonNull
    public LiveData<Boolean> isLoading() {
        return loading;
    }

    @NonNull
    public CompletableFuture<Void> save(@NonNull Account account, @NonNull TablesApplication application) {
        return change(account, () -> applicationRepository.save(account, application));
    }

    @NonNull
    public CompletableFuture<Void> delete(@NonNull Account account, long applicationRemoteId) {
        return change(account, () -> applicationRepository.delete(account, applicationRemoteId));
    }

    /// Waits for the synchronization, because the local state is outdated until then.
    /// Its failures do not matter here, they are reported by the next regular synchronization.
    @NonNull
    private CompletableFuture<Void> change(@NonNull Account account, @NonNull Supplier<CompletableFuture<Void>> request) {
        loading.postValue(true);
        return request.get()
                .thenCompose(v -> synchronize.apply(account).<Void>handle((result, exception) -> null))
                .whenComplete((result, exception) -> loading.postValue(false));
    }
}

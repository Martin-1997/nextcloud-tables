package it.niedermann.nextcloud.tables.features.share;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import it.niedermann.android.reactivelivedata.ReactiveLiveData;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsAutocompleteResult;
import it.niedermann.nextcloud.tables.repository.SearchRepository;
import it.niedermann.nextcloud.tables.repository.ShareRepository;
import it.niedermann.nextcloud.tables.repository.share.Share;
import it.niedermann.nextcloud.tables.repository.share.SharePermission;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;
import it.niedermann.nextcloud.tables.repository.share.ShareType;

public class ManageSharesViewModel extends AndroidViewModel {

    private final ShareRepository shareRepository;
    private final SearchRepository searchRepository;
    private final MutableLiveData<List<Share>> shares = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final AtomicInteger pendingRequests = new AtomicInteger();

    public ManageSharesViewModel(@NonNull Application application) {
        super(application);
        shareRepository = new ShareRepository(application);
        searchRepository = new SearchRepository(application);
    }

    /// @return no value until the shares have been loaded
    @NonNull
    public LiveData<List<Share>> getShares() {
        return shares;
    }

    @NonNull
    public LiveData<Boolean> isLoading() {
        return loading;
    }

    @NonNull
    public CompletableFuture<Void> load(@NonNull Account account, @NonNull ShareTarget target) {
        return track(() -> shareRepository.getShares(account, target).thenAccept(shares::postValue));
    }

    @NonNull
    public CompletableFuture<Void> createShare(@NonNull Account account, @NonNull ShareTarget target, @NonNull OcsAutocompleteResult receiver) {
        final var type = switch (receiver.source()) {
            case USERS -> ShareType.USER;
            case GROUPS -> ShareType.GROUP;
            case TEAMS -> ShareType.TEAM;
        };
        final var alreadyShared = shares.getValue() != null && shares.getValue().stream()
                .anyMatch(share -> share.type() == type && share.receiver().equals(receiver.id()));
        return alreadyShared
                ? CompletableFuture.completedFuture(null)
                : changeAndReload(account, target, () -> shareRepository.createShare(account, target, type, receiver.id()));
    }

    @NonNull
    public CompletableFuture<Void> createLink(@NonNull Account account, @NonNull ShareTarget target, @Nullable String password) {
        return changeAndReload(account, target, () -> shareRepository.createLink(account, target, password));
    }

    @NonNull
    public CompletableFuture<Void> setPermissions(@NonNull Account account, @NonNull ShareTarget target, @NonNull Share share, @NonNull Set<SharePermission> permissions) {
        return changeAndReload(account, target, () -> shareRepository.setPermissions(account, share, permissions));
    }

    @NonNull
    public CompletableFuture<Void> deleteShare(@NonNull Account account, @NonNull ShareTarget target, @NonNull Share share) {
        return changeAndReload(account, target, () -> shareRepository.deleteShare(account, share));
    }

    @NonNull
    public LiveData<Collection<OcsAutocompleteResult>> searchReceivers(@NonNull Account account, @NonNull String term) {
        return new ReactiveLiveData<>(searchRepository.searchUser(account, ShareReceiverEditor.ALL_TYPES, term))
                .map(results -> results);
    }

    /// Reloads after failures, too, because only a part of the permissions might have been changed
    @NonNull
    private CompletableFuture<Void> changeAndReload(@NonNull Account account, @NonNull ShareTarget target, @NonNull Supplier<CompletableFuture<Void>> change) {
        return track(() -> {
            final var result = change.get();
            return result.handle((v, exception) -> null)
                    .thenCompose(v -> load(account, target))
                    .handle((v, exception) -> exception)
                    .thenCompose(reloadException -> result.isCompletedExceptionally() || reloadException == null
                            ? result
                            : CompletableFuture.failedFuture(reloadException));
        });
    }

    @NonNull
    private CompletableFuture<Void> track(@NonNull Supplier<CompletableFuture<Void>> request) {
        pendingRequests.incrementAndGet();
        loading.postValue(true);
        return request.get().whenComplete((result, exception) -> loading.postValue(pendingRequests.decrementAndGet() > 0));
    }
}

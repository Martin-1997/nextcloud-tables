package it.niedermann.nextcloud.tables.features.transfer;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import it.niedermann.android.reactivelivedata.ReactiveLiveData;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.attributes.UserGroupAttributes;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsAutocompleteResult;
import it.niedermann.nextcloud.tables.repository.AccountRepository;
import it.niedermann.nextcloud.tables.repository.SearchRepository;
import it.niedermann.nextcloud.tables.repository.ShareRepository;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

public class TransferTableViewModel extends AndroidViewModel {

    static final UserGroupAttributes ONLY_USERS = new UserGroupAttributes(false, true, false, false, false);

    private final ShareRepository shareRepository;
    private final SearchRepository searchRepository;
    private final Function<Account, CompletableFuture<Void>> synchronize;
    private final MutableLiveData<Boolean> transferring = new MutableLiveData<>(false);

    public TransferTableViewModel(@NonNull Application application) {
        this(application, new ShareRepository(application), new SearchRepository(application), new AccountRepository(application)::scheduleSynchronization);
    }

    @VisibleForTesting
    TransferTableViewModel(@NonNull Application application,
                           @NonNull ShareRepository shareRepository,
                           @NonNull SearchRepository searchRepository,
                           @NonNull Function<Account, CompletableFuture<Void>> synchronize) {
        super(application);
        this.shareRepository = shareRepository;
        this.searchRepository = searchRepository;
        this.synchronize = synchronize;
    }

    @NonNull
    public LiveData<Boolean> isTransferring() {
        return transferring;
    }

    @NonNull
    public LiveData<Collection<OcsAutocompleteResult>> searchUsers(@NonNull Account account, @NonNull String term) {
        return new ReactiveLiveData<>(searchRepository.searchUser(account, ONLY_USERS, term))
                .map(results -> results);
    }

    /// Local changes have to be sent first, because the table might not be accessible anymore afterwards.
    /// The table is not transferred if this fails.
    @NonNull
    public CompletableFuture<Void> transfer(@NonNull Account account, @NonNull ShareTarget target, @NonNull String newOwnerId) {
        transferring.postValue(true);
        return synchronize.apply(account)
                .thenCompose(v -> target.isApplication()
                        ? shareRepository.transferApplication(account, target.remoteId(), newOwnerId)
                        : shareRepository.transferTable(account, target.remoteId(), newOwnerId))
                .whenComplete((result, exception) -> {
                    transferring.postValue(false);
                    if (exception == null) {
                        // Failures are reported by the next regular synchronization
                        synchronize.apply(account);
                    }
                });
    }
}

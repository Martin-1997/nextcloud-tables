package it.niedermann.nextcloud.tables.features.scheme;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.function.Supplier;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.repository.AccountRepository;
import it.niedermann.nextcloud.tables.repository.SchemeRepository;
import it.niedermann.nextcloud.tables.repository.scheme.SchemeChanges;
import it.niedermann.nextcloud.tables.repository.scheme.TableScheme;

public class SchemeViewModel extends AndroidViewModel {

    private static final int MAX_SIZE = 5 * 1024 * 1024;

    private final SchemeRepository schemeRepository;
    private final Function<Account, CompletableFuture<Void>> synchronize;
    private final ExecutorService fileExecutor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);

    public SchemeViewModel(@NonNull Application application) {
        this(application, new SchemeRepository(application), new AccountRepository(application)::scheduleSynchronization);
    }

    @VisibleForTesting
    SchemeViewModel(@NonNull Application application, @NonNull SchemeRepository schemeRepository, @NonNull Function<Account, CompletableFuture<Void>> synchronize) {
        super(application);
        this.schemeRepository = schemeRepository;
        this.synchronize = synchronize;
    }

    /// @return no value until a file has been chosen
    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    @NonNull
    public LiveData<Boolean> isLoading() {
        return loading;
    }

    /// Local changes of the structure are sent first, so they are part of the exported scheme
    @NonNull
    public CompletableFuture<Void> export(@NonNull Account account, long tableRemoteId, @NonNull Uri uri) {
        return track(() -> synchronize.apply(account)
                .thenCompose(v -> schemeRepository.getScheme(account, tableRemoteId))
                .thenAcceptAsync(scheme -> write(uri, scheme.toFileContent()), fileExecutor));
    }

    /// @param tableRemoteId `null` if a new table should be created
    @NonNull
    public CompletableFuture<Void> openFile(@NonNull Account account, @Nullable Long tableRemoteId, @NonNull Uri uri) {
        return track(() -> CompletableFuture.supplyAsync(() -> read(uri), fileExecutor)
                .thenCompose(content -> open(account, tableRemoteId, content)));
    }

    @NonNull
    @VisibleForTesting
    CompletableFuture<Void> open(@NonNull Account account, @Nullable Long tableRemoteId, @NonNull String content) {
        final var scheme = TableScheme.parse(content);
        if (tableRemoteId == null) {
            state.postValue(new State(scheme, null));
            return CompletableFuture.completedFuture(null);
        }

        return synchronize.apply(account)
                .thenCompose(v -> schemeRepository.getChanges(account, tableRemoteId, scheme))
                .thenAccept(changes -> state.postValue(new State(scheme, changes)));
    }

    /// Creates a table or changes the existing one
    @NonNull
    public CompletableFuture<Void> apply(@NonNull Account account, @Nullable Long tableRemoteId) {
        final var current = state.getValue();
        if (current == null || (tableRemoteId == null) != (current.changes() == null)) {
            return CompletableFuture.failedFuture(new IllegalStateException("No file has been chosen"));
        }

        return track(() -> (tableRemoteId == null
                ? schemeRepository.createTable(account, current.scheme())
                : schemeRepository.applyChanges(account, tableRemoteId, current.changes()))
                // Failures are reported by the next regular synchronization
                .whenComplete((result, exception) -> synchronize.apply(account)));
    }

    @Override
    protected void onCleared() {
        fileExecutor.shutdown();
        super.onCleared();
    }

    @NonNull
    private CompletableFuture<Void> track(@NonNull Supplier<CompletableFuture<Void>> request) {
        loading.postValue(true);
        return request.get().whenComplete((result, exception) -> loading.postValue(false));
    }

    private void write(@NonNull Uri uri, @NonNull String content) {
        try (final var outputStream = getApplication().getContentResolver().openOutputStream(uri, "wt")) {
            if (outputStream == null) {
                throw new FileNotFoundException();
            }
            outputStream.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | SecurityException e) {
            throw new CompletionException(e);
        }
    }

    @NonNull
    private String read(@NonNull Uri uri) {
        try (final var inputStream = getApplication().getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new FileNotFoundException();
            }
            final var content = new ByteArrayOutputStream();
            final var buffer = new byte[8_192];
            int length;
            while ((length = inputStream.read(buffer)) >= 0) {
                content.write(buffer, 0, length);
                if (content.size() > MAX_SIZE) {
                    throw new TableScheme.InvalidSchemeException();
                }
            }
            return new String(content.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException | SecurityException e) {
            throw new CompletionException(e);
        }
    }

    /// @param changes `null` if a new table will be created
    public record State(
            @NonNull TableScheme scheme,
            @Nullable SchemeChanges changes
    ) {
    }
}

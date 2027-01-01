package it.niedermann.nextcloud.tables.features.view.edit;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.repository.TablesRepository;

public class EditViewViewModel extends AndroidViewModel {

    private final TablesRepository tablesRepository;

    public EditViewViewModel(@NonNull Application application) {
        super(application);
        tablesRepository = new TablesRepository(application);
    }

    @NonNull
    public CompletableFuture<List<FullColumn>> getColumns(@NonNull Table table) {
        return tablesRepository.getNotDeletedColumns(table);
    }

    @NonNull
    public CompletableFuture<Void> save(@NonNull Account account, @NonNull Table table, @NonNull SavedView view) {
        return view.getId() == 0
                ? tablesRepository.createView(account, table, view)
                : tablesRepository.updateView(account, view);
    }
}

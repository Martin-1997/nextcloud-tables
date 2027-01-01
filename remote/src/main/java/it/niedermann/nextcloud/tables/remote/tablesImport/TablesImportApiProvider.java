package it.niedermann.nextcloud.tables.remote.tablesImport;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;

import com.google.gson.GsonBuilder;
import com.nextcloud.android.sso.exceptions.NextcloudFilesAppAccountNotFoundException;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.ApiProvider;

@WorkerThread
public class TablesImportApiProvider extends ApiProvider<TablesImportAPI> {

    private static final String API_ENDPOINT_IMPORT = "/index.php/apps/tables/";

    public TablesImportApiProvider(@NonNull Context context,
                                   @NonNull Account account) throws NextcloudFilesAppAccountNotFoundException {
        super(context, account, TablesImportAPI.class, new GsonBuilder());
    }

    @Override
    @NonNull
    protected String getEndpoint() {
        return API_ENDPOINT_IMPORT;
    }
}

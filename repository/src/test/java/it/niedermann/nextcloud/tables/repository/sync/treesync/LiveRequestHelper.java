package it.niedermann.nextcloud.tables.repository.sync.treesync;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.remote.ocs.OcsAPI;
import it.niedermann.nextcloud.tables.remote.ocs.OcsApiProvider;
import it.niedermann.nextcloud.tables.remote.tablesImport.TablesImportAPI;
import it.niedermann.nextcloud.tables.remote.tablesV1.TablesV1API;
import it.niedermann.nextcloud.tables.remote.tablesV1.TablesV1ApiProvider;
import it.niedermann.nextcloud.tables.remote.tablesV2.TablesV2API;
import it.niedermann.nextcloud.tables.remote.tablesV2.TablesV2ApiProvider;
import okhttp3.Credentials;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Converter;
import retrofit2.Response;
import retrofit2.Retrofit;

/// Talks directly to a test server instead of using the Nextcloud Files app, which does not exist in unit tests.
class LiveRequestHelper extends RequestHelper {

    final OcsAPI ocs;
    final TablesV1API v1;
    final TablesV2API v2;
    final TablesImportAPI tablesImport;

    LiveRequestHelper(@NonNull Context context, @NonNull String url, @NonNull String user, @NonNull String password) {
        this(context, url, new OkHttpClient.Builder()
                .addInterceptor(chain -> chain.proceed(chain.request().newBuilder()
                        .header("Authorization", Credentials.basic(user, password))
                        .header("OCS-APIRequest", "true")
                        .header("Accept", "application/json")
                        .build()))
                .build());
    }

    LiveRequestHelper(@NonNull Context context, @NonNull String url, @NonNull OkHttpClient client) {
        super(context);
        ocs = create(client, url + "/ocs/v2.php/", OcsApiProvider.createGsonBuilder(), OcsAPI.class);
        v1 = create(client, url + "/index.php/apps/tables/api/1/", TablesV1ApiProvider.createGsonBuilder(), TablesV1API.class);
        v2 = create(client, url + "/ocs/v2.php/apps/tables/api/2/", TablesV2ApiProvider.createGsonBuilder(), TablesV2API.class);
        tablesImport = create(client, url + "/index.php/apps/tables/", new GsonBuilder(), TablesImportAPI.class);
    }

    private static <T> T create(@NonNull OkHttpClient client, @NonNull String baseUrl, @NonNull GsonBuilder gsonBuilder, @NonNull Class<T> clazz) {
        return new Retrofit.Builder()
                .client(client)
                .baseUrl(baseUrl)
                .addConverterFactory(new GsonConverterFactory(gsonBuilder.create()))
                .build()
                .create(clazz);
    }

    @NonNull
    @Override
    public <T> CompletableFuture<Response<T>> executeOcsRequest(@NonNull Account account, @NonNull Function<OcsAPI, Call<T>> callFactory) {
        return execute(() -> callFactory.apply(ocs));
    }

    @NonNull
    @Override
    public <T> CompletableFuture<Response<T>> executeTablesV1Request(@NonNull Account account, @NonNull Function<TablesV1API, Call<T>> callFactory) {
        return execute(() -> callFactory.apply(v1));
    }

    @NonNull
    @Override
    public <T> CompletableFuture<Response<T>> executeTablesV2Request(@NonNull Account account, @NonNull Function<TablesV2API, Call<T>> callFactory) {
        return execute(() -> callFactory.apply(v2));
    }

    @NonNull
    @Override
    public <T> CompletableFuture<Response<T>> executeImportRequest(@NonNull Account account, @NonNull Function<TablesImportAPI, Call<T>> callFactory) {
        return execute(() -> callFactory.apply(tablesImport));
    }

    private <T> CompletableFuture<Response<T>> execute(@NonNull java.util.function.Supplier<Call<T>> call) {
        try {
            return CompletableFuture.completedFuture(call.get().execute());
        } catch (Exception e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private static class GsonConverterFactory extends Converter.Factory {

        private final Gson gson;

        private GsonConverterFactory(@NonNull Gson gson) {
            this.gson = gson;
        }

        @Nullable
        @Override
        public Converter<ResponseBody, ?> responseBodyConverter(@NonNull Type type, @NonNull Annotation[] annotations, @NonNull Retrofit retrofit) {
            return body -> gson.fromJson(body.charStream(), type);
        }

        @Nullable
        @Override
        public Converter<?, RequestBody> requestBodyConverter(@NonNull Type type, @NonNull Annotation[] parameterAnnotations, @NonNull Annotation[] methodAnnotations, @NonNull Retrofit retrofit) {
            return value -> RequestBody.create(gson.toJson(value, type), MediaType.get("application/json"));
        }
    }
}

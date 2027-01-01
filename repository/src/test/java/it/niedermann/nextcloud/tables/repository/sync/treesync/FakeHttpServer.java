package it.niedermann.nextcloud.tables.repository.sync.treesync;

import android.content.Context;

import androidx.annotation.NonNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;

/// Answers requests with prepared JSON without using the network, and remembers what has been sent.
class FakeHttpServer implements Interceptor {

    private static final String URL = "http://localhost";
    private static final String V1 = "/index.php/apps/tables/api/1/";
    private static final String V2 = "/ocs/v2.php/apps/tables/api/2/";

    private final Map<String, Answer> answers = new ConcurrentHashMap<>();
    private final List<Request> requests = new ArrayList<>();

    @NonNull
    LiveRequestHelper createRequestHelper(@NonNull Context context) {
        return new LiveRequestHelper(context, URL, new OkHttpClient.Builder().addInterceptor(this).build());
    }

    /// @param request for example `GET tables/1/rows`
    void onV1(@NonNull String request, int code, @NonNull String body) {
        answers.put(toKey(request, V1), new Answer(code, body));
    }

    /// @param data content of `ocs.data`
    void onV2(@NonNull String request, int code, @NonNull String data) {
        answers.put(toKey(request, V2), new Answer(code, "{\"ocs\":{\"meta\":{\"statuscode\":" + code + "},\"data\":" + data + "}}"));
    }

    /// @return method and path of all changes in the order in which they have been received
    @NonNull
    synchronized List<String> getChanges() {
        return requests.stream()
                .filter(request -> !request.method().equals("GET"))
                .map(request -> request.method() + " " + request.path())
                .toList();
    }

    @NonNull
    synchronized Request getOnly(@NonNull String methodAndPath) {
        final var matches = requests.stream()
                .filter(request -> methodAndPath.equals(request.method() + " " + request.path()))
                .toList();
        if (matches.size() != 1) {
            throw new AssertionError("Expected exactly one " + methodAndPath + " but got " + matches);
        }
        return matches.get(0);
    }

    synchronized void forgetRequests() {
        requests.clear();
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        final var request = chain.request();
        final var path = request.url().encodedPath();
        final var body = new Buffer();
        if (request.body() != null) {
            request.body().writeTo(body);
        }

        synchronized (this) {
            requests.add(new Request(request.method(), path.replace(V1, "").replace(V2, ""), request.url(), body.readUtf8()));
        }

        final var answer = answers.get(request.method() + " " + path);
        if (answer == null) {
            throw new IOException("Unexpected request: " + request.method() + " " + request.url());
        }
        return new Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(answer.code())
                .message("")
                .body(ResponseBody.create(answer.body(), MediaType.get("application/json")))
                .build();
    }

    @NonNull
    private static String toKey(@NonNull String request, @NonNull String basePath) {
        final var methodAndPath = request.split(" ");
        return methodAndPath[0] + " " + basePath + methodAndPath[1];
    }

    private record Answer(int code, @NonNull String body) {
    }

    record Request(@NonNull String method, @NonNull String path, @NonNull okhttp3.HttpUrl url, @NonNull String body) {

        @NonNull
        JsonElement json() {
            return JsonParser.parseString(body);
        }
    }
}

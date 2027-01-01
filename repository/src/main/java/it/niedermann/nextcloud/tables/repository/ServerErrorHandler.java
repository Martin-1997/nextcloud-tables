package it.niedermann.nextcloud.tables.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.nextcloud.android.sso.exceptions.NextcloudHttpRequestFailedException;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

import it.niedermann.nextcloud.tables.repository.exception.ServerNotAvailableException;
import retrofit2.Response;

public class ServerErrorHandler {

    private static final Logger logger = Logger.getLogger(ServerErrorHandler.class.getSimpleName());

    private final Context context;

    public ServerErrorHandler(@NonNull Context context) {
        this.context = context;
    }

//    @NonNull
//    public CompletableFuture<Void> mapResponseToCompletableFuture(@NonNull Response<?> response,
//                                                                  @NonNull String message,
//                                                                  boolean tolerateNotModified) {
//        final var future = CompletableFuture.<Void>completedFuture(null);
//
//        responseToException(response, message, tolerateNotModified)
//                .ifPresent(future::obtrudeException);
//
//        return future;
//    }

    @NonNull
    public Optional<Exception> responseToException(@NonNull Response<?> response,
                                                   @NonNull String message,
                                                   boolean tolerateNotModified) {
        if (response.isSuccessful()) {
            throw new IllegalStateException("The " + Response.class.getSimpleName() + " was successful. This must be handled before passing the " + Response.class.getSimpleName() + " to this method.");
        }

        final var msg = extractErrorBody(response)
                .map(error -> message + "\n" + error)
                .orElse(message);

        return switch (response.code()) {
            case 304 -> {
                if (tolerateNotModified) {
                    logger.info(() -> "HTTP " + response.code() + " Not Modified");
                    yield Optional.empty();

                } else {
                    yield Optional.of(new NextcloudHttpRequestFailedException(context, response.code(), new RuntimeException(msg)));
                }
            }
            case 500 ->
                    Optional.of(new ServerNotAvailableException(ServerNotAvailableException.Reason.SERVER_ERROR, msg));
            case 503 ->
                    Optional.of(new ServerNotAvailableException(ServerNotAvailableException.Reason.MAINTENANCE_MODE, msg));
            case 520 -> {
                for (final var handler : Handler.values()) {
                    if (handler.canHandle(response.message())) {
                        yield Optional.of(handler.exception);
                    }
                }

                yield Optional.of(new NextcloudHttpRequestFailedException(context, response.code(), new RuntimeException(msg)));
            }
            default ->
                    Optional.of(new NextcloudHttpRequestFailedException(context, response.code(), new RuntimeException(msg)));
        };
    }

    /// The Nextcloud Files app does not pass on the plain body of failed requests but the description of an exception,
    /// for example `java.lang.IllegalStateException: {"message":"…"}`.
    ///
    /// @return the explanation of the server which is meant to be displayed to the user
    @NonNull
    public static Optional<String> getServerMessage(@NonNull Response<?> response) {
        try (final var errorBody = response.errorBody()) {
            if (errorBody == null) {
                return Optional.empty();
            }

            final var content = errorBody.string();
            final var start = content.indexOf('{');
            if (start < 0) {
                return Optional.empty();
            }

            final var json = JsonParser.parseString(content.substring(start)).getAsJsonObject();
            if (!json.has("ocs")) {
                return getMessage(json);
            }

            // Depends on the request which one of them contains the explanation
            final var ocs = json.getAsJsonObject("ocs");
            return getMessage(ocs.get("data")).or(() -> getMessage(ocs.get("meta")));
        } catch (IOException | JsonParseException | IllegalStateException | NullPointerException |
                 UnsupportedOperationException | ClassCastException e) {
            return Optional.empty();
        }
    }

    @NonNull
    private static Optional<String> getMessage(@Nullable JsonElement element) {
        return Optional.ofNullable(element)
                .filter(JsonElement::isJsonObject)
                .map(object -> object.getAsJsonObject().get("message"))
                .filter(JsonElement::isJsonPrimitive)
                .map(JsonElement::getAsString)
                .filter(message -> !message.isBlank());
    }

    @NonNull
    private Optional<String> extractErrorBody(@NonNull Response<?> response) {
        try (var errorBody = response.errorBody()) {
            return Optional.ofNullable(errorBody).map(responseBody -> {
                try {
                    return responseBody.string();
                } catch (IOException e) {
                    return null;
                }
            });
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    public enum Strategy {
        /**
         * Will throw an {@link Exception} in any case. Caller is responsible for checking acceptable status codes
         */
        THROW_ALWAYS_EXCEPT_NOT_MODIFIED,
        /**
         * Will only throw an {@link Exception} if a known error occurs and do nothing otherwise
         */
        THROW_ON_KNOWN_ERROR_EXCEPT_NOT_MODIFIED
    }

    private enum Handler {
        DEVICE_OFFLINE(
                List.of("econnrefused", "unable to resolve host", "connection refused", "no address associated with hostname"),
                new ServerNotAvailableException(ServerNotAvailableException.Reason.DEVICE_OFFLINE)
        ),
        CONNECTION_TIMEOUT(
                Collections.singletonList("connecttimeoutexception"),
                new SocketTimeoutException()
        ),
        ;

        private final Collection<String> indicators;
        private final Exception exception;

        Handler(@NonNull Collection<String> indicators, @NonNull Exception exception) {
            this.indicators = indicators;
            this.exception = exception;
        }

        boolean canHandle(@Nullable String message) {
            if (message == null) {
                return false;
            }
            final var lower = message.toLowerCase();
            return indicators.stream().anyMatch(lower::contains);
        }
    }
}

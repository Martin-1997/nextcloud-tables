package it.niedermann.nextcloud.tables.repository;

import static org.junit.Assert.assertEquals;

import androidx.annotation.NonNull;

import org.junit.Test;

import java.util.Optional;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Response;

public class ServerErrorHandlerTest {

    private static final String OCS = "{\"ocs\":{\"meta\":{\"statuscode\":400},\"data\":{\"message\":\"Password is too short\"}}}";

    @Test
    public void findsExplanationOfTheServer() {
        assertEquals(Optional.of("Password is too short"), getMessage(OCS));
        assertEquals("Format of the Nextcloud Files app", Optional.of("Password is too short"), getMessage("java.lang.IllegalStateException: " + OCS + "\n"));
        assertEquals("Applications", Optional.of("User bob cannot manage context 6"), getMessage("{\"ocs\":{\"meta\":{\"statuscode\":403,\"message\":\"User bob cannot manage context 6\"},\"data\":[]}}"));
        assertEquals(Optional.of("No file uploaded"), getMessage("java.lang.IllegalStateException: {\"message\":\"No file uploaded\"}\n"));
    }

    @Test
    public void toleratesUnknownFormats() {
        for (final var body : new String[]{"", "java.lang.IllegalStateException: No response body", "{", "{}", "{\"message\":null}",
                "{\"message\":\" \"}", "{\"ocs\":{\"data\":[]}}", "<html><style>a{color:red}</style></html>"}) {
            assertEquals(body, Optional.empty(), getMessage(body));
        }
    }

    private static Optional<String> getMessage(@NonNull String body) {
        return ServerErrorHandler.getServerMessage(Response.error(400, ResponseBody.create(body, MediaType.get("application/json"))));
    }
}

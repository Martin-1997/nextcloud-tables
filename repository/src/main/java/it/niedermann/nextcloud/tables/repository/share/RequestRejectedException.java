package it.niedermann.nextcloud.tables.repository.share;

import androidx.annotation.NonNull;

/// The server explained why it did not accept the input, for example because of its password policy.
/// The message is translated by the server and can be displayed.
public class RequestRejectedException extends RuntimeException {

    public RequestRejectedException(@NonNull String message) {
        super(message);
    }
}

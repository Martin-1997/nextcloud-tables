package it.niedermann.nextcloud.tables.database.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Optional;
import java.util.stream.Stream;

public enum EViewLayout {
    TABLE("table"),
    /// Cards with an image and a title
    TILES("tiles"),
    /// Cards with an image, a title and the values of other columns
    GALLERY("gallery"),
    ;

    @NonNull
    public final String remoteId;

    EViewLayout(@NonNull String remoteId) {
        this.remoteId = remoteId;
    }

    @NonNull
    public static Optional<EViewLayout> findByRemoteId(@Nullable String remoteId) {
        return Stream.of(values()).filter(layout -> layout.remoteId.equals(remoteId)).findAny();
    }
}

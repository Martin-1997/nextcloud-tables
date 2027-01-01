package it.niedermann.nextcloud.tables.repository.activity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;

/// @param text     describes who changed what, translated by the server
/// @param dateTime `null` if unknown
public record Activity(
        long id,
        @NonNull String text,
        @Nullable Instant dateTime
) {
}

package it.niedermann.nextcloud.tables.repository.activity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/// @param next to be passed for getting older activities, `null` if there are none
public record ActivityPage(
        @NonNull List<Activity> activities,
        @Nullable Long next
) {
}

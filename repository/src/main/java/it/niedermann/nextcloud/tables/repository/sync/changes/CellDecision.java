package it.niedermann.nextcloud.tables.repository.sync.changes;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/// Result of comparing a locally changed cell with the current value on the server
public enum CellDecision {

    /// Both sides already have the same value, there is nothing left to push
    ALREADY_ON_SERVER,

    /// The server still has the value the local change is based on
    PUSH,

    /// Both sides changed the value differently. Only the user can decide which one to keep.
    CONFLICT;

    /// All values must have been created by [CellValueComparator#toComparable]
    ///
    /// @param baseKnown whether `base` is reliable
    /// @param base      value both sides last agreed on
    @NonNull
    public static CellDecision decide(boolean baseKnown,
                                      @Nullable String base,
                                      @Nullable String local,
                                      @Nullable String server) {
        if (Objects.equals(local, server)) {
            return ALREADY_ON_SERVER;
        }

        return baseKnown && Objects.equals(base, server)
                ? PUSH
                : CONFLICT;
    }
}

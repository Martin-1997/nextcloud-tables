package it.niedermann.nextcloud.tables.util;

import static java.util.function.Predicate.not;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.entity.attributes.UserGroupAttributes;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;

public class UserGroupUtil {

    private UserGroupUtil() {
        throw new UnsupportedOperationException("This class must not get instantiated");
    }

    /// @param multiple whether the column allows more than one entry
    @NonNull
    public static List<UserGroup> select(@NonNull Collection<UserGroup> selected,
                                         @NonNull UserGroup toAdd,
                                         boolean multiple) {
        if (!multiple) {
            return List.of(toAdd);
        }

        return selected.stream().anyMatch(userGroup -> isSame(userGroup, toAdd))
                ? List.copyOf(selected)
                : Stream.concat(selected.stream(), Stream.of(toAdd)).toList();
    }

    @NonNull
    public static List<UserGroup> remove(@NonNull Collection<UserGroup> selected,
                                         @NonNull UserGroup toRemove) {
        return selected.stream()
                .filter(userGroup -> !isSame(userGroup, toRemove))
                .toList();
    }

    /// A user and a group may have the same ID
    private static boolean isSame(@NonNull UserGroup first, @NonNull UserGroup second) {
        return first.getType() == second.getType()
                && Objects.equals(first.getRemoteId(), second.getRemoteId());
    }

    /// @return only those entries which can be selected in a column with the given `attributes`
    @NonNull
    public static List<UserGroup> filterAllowed(@NonNull List<UserGroup> userGroups, @NonNull UserGroupAttributes attributes) {
        return userGroups.stream()
                .filter(userGroup -> switch (userGroup.getType()) {
                    case USER -> attributes.usergroupSelectUsers();
                    case GROUP -> attributes.usergroupSelectGroups();
                    case TEAM -> attributes.usergroupSelectTeams();
                    case UNKNOWN -> true;
                })
                .limit(attributes.usergroupMultipleItems() ? Long.MAX_VALUE : 1)
                .toList();
    }

    @NonNull
    public static String getLabel(@NonNull UserGroup userGroup) {
        return Optional.ofNullable(userGroup.getDisplayName())
                .filter(not(String::isBlank))
                .or(() -> Optional.ofNullable(userGroup.getRemoteId()))
                .orElse("");
    }

    /// Users are formatted as mentions, which get rendered with their avatar. This is not possible for groups and teams.
    @Nullable
    public static String toMarkdown(@NonNull Collection<UserGroup> userGroups) {
        return userGroups.isEmpty()
                ? null
                : userGroups.stream()
                .map(userGroup -> userGroup.getType() == EUserGroupType.USER
                        ? "@" + userGroup.getRemoteId()
                        : getLabel(userGroup))
                .collect(Collectors.joining(", "));
    }
}

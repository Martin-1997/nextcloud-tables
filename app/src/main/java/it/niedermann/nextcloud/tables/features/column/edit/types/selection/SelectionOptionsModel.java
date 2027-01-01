package it.niedermann.nextcloud.tables.features.column.edit.types.selection;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.entity.SelectionOption;

/// Holds the [SelectionOption]s while they are being edited.
/// Options are compared by identity because their label changes while typing and new options do not have an ID yet.
class SelectionOptionsModel {

    private final boolean multipleDefaults;
    private final List<SelectionOption> options = new ArrayList<>();
    private final Set<SelectionOption> defaults = Collections.newSetFromMap(new IdentityHashMap<>());
    private long maxRemoteId = -1L;

    SelectionOptionsModel(boolean multipleDefaults) {
        this.multipleDefaults = multipleDefaults;
    }

    void set(@NonNull Collection<SelectionOption> newOptions, @NonNull Collection<SelectionOption> newDefaults) {
        options.clear();
        options.addAll(newOptions);
        defaults.clear();
        options.stream()
                .filter(option -> newDefaults.stream().anyMatch(defaultOption -> isSame(option, defaultOption)))
                .limit(multipleDefaults ? Long.MAX_VALUE : 1)
                .forEach(defaults::add);
        maxRemoteId = Stream.concat(Stream.of(maxRemoteId), options.stream().map(SelectionOption::getRemoteId))
                .filter(Objects::nonNull)
                .max(Long::compare)
                .orElse(-1L);
    }

    private boolean isSame(@NonNull SelectionOption a, @NonNull SelectionOption b) {
        return a == b || (a.getRemoteId() != null && a.getRemoteId().equals(b.getRemoteId()));
    }

    @NonNull
    SelectionOption get(int position) {
        return options.get(position);
    }

    int size() {
        return options.size();
    }

    void add() {
        options.add(new SelectionOption());
    }

    void remove(int position) {
        defaults.remove(options.remove(position));
    }

    boolean isDefault(@NonNull SelectionOption option) {
        return defaults.contains(option);
    }

    boolean hasDefault() {
        return !defaults.isEmpty();
    }

    void setDefault(@NonNull SelectionOption option, boolean isDefault) {
        if (!isDefault) {
            defaults.remove(option);
            return;
        }

        if (!multipleDefaults) {
            defaults.clear();
        }
        defaults.add(option);
    }

    void clearDefaults() {
        defaults.clear();
    }

    /// New options without a label are skipped. All others get a remote ID which has not been used by this column
    /// while editing, because rows might still refer to the remote ID of a removed option.
    @NonNull
    ArrayList<SelectionOption> getOptionsToSave() {
        final var result = new ArrayList<SelectionOption>(options.size());
        for (final var option : options) {
            if (option.getRemoteId() == null) {
                if (option.getLabel() == null || option.getLabel().isBlank()) {
                    continue;
                }
                option.setRemoteId(++maxRemoteId);
            }
            result.add(option);
        }
        return result;
    }

    @NonNull
    ArrayList<SelectionOption> getDefaultsToSave() {
        final var result = getOptionsToSave();
        result.removeIf(option -> !isDefault(option));
        return result;
    }
}

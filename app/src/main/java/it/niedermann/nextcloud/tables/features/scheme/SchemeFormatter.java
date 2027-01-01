package it.niedermann.nextcloud.tables.features.scheme;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import java.util.ArrayList;
import java.util.List;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.repository.scheme.SchemeChanges;
import it.niedermann.nextcloud.tables.repository.scheme.TableScheme;

/// Describes schemes and their changes to the user
class SchemeFormatter {

    private final Context context;
    private final List<String> lines = new ArrayList<>();

    private SchemeFormatter(@NonNull Context context) {
        this.context = context;
    }

    @NonNull
    static String format(@NonNull Context context, @NonNull SchemeViewModel.State state) {
        return state.changes() == null
                ? format(context, state.scheme())
                : format(context, state.scheme(), state.changes());
    }

    @NonNull
    private static String format(@NonNull Context context, @NonNull TableScheme scheme) {
        final var formatter = new SchemeFormatter(context);
        formatter.lines.add(context.getString(R.string.scheme_table, scheme.getTitle()));
        formatter.add(R.string.scheme_columns, scheme.getColumns());
        formatter.add(R.string.scheme_views, scheme.getViews());
        return String.join("\n\n", formatter.lines);
    }

    @NonNull
    private static String format(@NonNull Context context, @NonNull TableScheme scheme, @NonNull SchemeChanges changes) {
        if (changes.isEmpty()) {
            return context.getString(R.string.scheme_no_changes);
        }

        final var formatter = new SchemeFormatter(context);
        formatter.add(R.string.scheme_removed_columns, changes.removedColumns());
        formatter.add(R.string.scheme_added_columns, changes.addedColumns());
        formatter.add(R.string.scheme_modified_columns, changes.modifiedColumns());
        formatter.add(R.string.scheme_removed_views, changes.removedViews());
        formatter.add(R.string.scheme_added_views, changes.addedViews());
        formatter.add(R.string.scheme_modified_views, changes.modifiedViews());
        if (changes.properties()) {
            formatter.lines.add(context.getString(R.string.scheme_changed_properties, scheme.getTitle()));
        }
        if (changes.arrangement()) {
            formatter.lines.add(context.getString(R.string.scheme_changed_arrangement));
        }
        return String.join("\n\n", formatter.lines);
    }

    private void add(@StringRes int label, @NonNull List<String> titles) {
        if (!titles.isEmpty()) {
            lines.add(context.getString(label, String.join(", ", titles)));
        }
    }
}

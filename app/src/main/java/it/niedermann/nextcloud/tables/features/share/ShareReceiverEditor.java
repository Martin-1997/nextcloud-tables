package it.niedermann.nextcloud.tables.features.share;

import android.annotation.SuppressLint;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.function.Consumer;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.attributes.UserGroupAttributes;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.features.row.editor.ProposalProvider;
import it.niedermann.nextcloud.tables.features.row.editor.type.usergroup.UserGroupEditor;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsAutocompleteResult;

/// Searches for users, groups and teams
@SuppressLint("ViewConstructor")
public class ShareReceiverEditor extends UserGroupEditor {

    static final UserGroupAttributes ALL_TYPES = new UserGroupAttributes(true, true, true, true, false);
    private final Consumer<OcsAutocompleteResult> onSelected;

    public ShareReceiverEditor(@NonNull Account account,
                               @NonNull Context context,
                               @NonNull ProposalProvider<OcsAutocompleteResult> proposalProvider,
                               @NonNull Consumer<OcsAutocompleteResult> onSelected) {
        this(account, context, context.getString(R.string.share_receiver_hint), ALL_TYPES, proposalProvider, onSelected);
    }

    public ShareReceiverEditor(@NonNull Account account,
                               @NonNull Context context,
                               @NonNull String hint,
                               @NonNull UserGroupAttributes types,
                               @NonNull ProposalProvider<OcsAutocompleteResult> proposalProvider,
                               @NonNull Consumer<OcsAutocompleteResult> onSelected) {
        super(account, context, createColumn(hint, types), proposalProvider);
        this.onSelected = onSelected;
        setFullData(new FullData(EDataType.USERGROUP));
    }

    @NonNull
    private static Column createColumn(@NonNull String hint, @NonNull UserGroupAttributes types) {
        final var column = new Column();
        column.setTitle(hint);
        column.setDataType(EDataType.USERGROUP);
        column.setUserGroupAttributes(types);
        return column;
    }

    @Override
    protected void writeSelectedValueToModel(@Nullable OcsAutocompleteResult proposal) {
        if (proposal != null) {
            onSelected.accept(proposal);
        }
    }
}

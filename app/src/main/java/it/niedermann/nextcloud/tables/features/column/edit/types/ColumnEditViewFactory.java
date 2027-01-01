package it.niedermann.nextcloud.tables.features.column.edit.types;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentManager;
import androidx.viewbinding.ViewBinding;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import it.niedermann.nextcloud.tables.repository.TablesRepository.RelationTarget;
import it.niedermann.nextcloud.tables.features.column.edit.types.relation.RelationManager;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.features.column.edit.SearchProviderSupplier;
import it.niedermann.nextcloud.tables.features.column.edit.types.datetime.DateManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.datetime.DateTimeManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.number.NumberManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.number.ProgressManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.number.StarsManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.selection.SelectionCheckManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.selection.SelectionMultiManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.selection.SelectionSingleManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.text.TextLineManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.text.TextLinkManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.text.TextRichManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.unknown.UnknownManager;
import it.niedermann.nextcloud.tables.features.column.edit.types.usergroup.UserGroupManager;
import it.niedermann.nextcloud.tables.features.row.editor.ProposalProvider;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsAutocompleteResult;

public class ColumnEditViewFactory {

    private final Context context;
    private final FragmentManager fragmentManager;
    private final SearchProviderSupplier searchProviderSupplier;
    private final Account account;
    private final ProposalProvider<OcsAutocompleteResult> autocompleteProposalProvider;
    private final Supplier<CompletableFuture<List<RelationTarget>>> relationTargetsSupplier;

    public ColumnEditViewFactory(
            @NonNull Context context,
            @NonNull FragmentManager fragmentManager,
            @NonNull SearchProviderSupplier searchProviderSupplier,
            @NonNull Account account,
            @NonNull ProposalProvider<OcsAutocompleteResult> autocompleteProposalProvider,
            @NonNull Supplier<CompletableFuture<List<RelationTarget>>> relationTargetsSupplier
    ) {
        this.context = context;
        this.fragmentManager = fragmentManager;
        this.searchProviderSupplier = searchProviderSupplier;
        this.account = account;
        this.autocompleteProposalProvider = autocompleteProposalProvider;
        this.relationTargetsSupplier = relationTargetsSupplier;
    }

    public ColumnEditView<? extends ViewBinding> createColumnEditView(@NonNull EDataType dataType) {
        return switch (dataType) {
            case TEXT_LINE -> new TextLineManager(context, fragmentManager);
            case TEXT_LINK -> new TextLinkManager(context, searchProviderSupplier, fragmentManager);
            case TEXT_LONG, TEXT_RICH -> new TextRichManager(context, fragmentManager);
            case DATETIME, DATETIME_TIME -> new DateTimeManager(context, fragmentManager);
            case DATETIME_DATE -> new DateManager(context, fragmentManager);
            case SELECTION -> new SelectionSingleManager(context, fragmentManager);
            case SELECTION_MULTI -> new SelectionMultiManager(context, fragmentManager);
            case SELECTION_CHECK -> new SelectionCheckManager(context, fragmentManager);
            case NUMBER -> new NumberManager(context, fragmentManager);
            case NUMBER_PROGRESS -> new ProgressManager(context, fragmentManager);
            case NUMBER_STARS -> new StarsManager(context, fragmentManager);
            case USERGROUP -> new UserGroupManager(context, account, autocompleteProposalProvider, fragmentManager);
            case RELATION -> new RelationManager(context, relationTargetsSupplier, fragmentManager);
            case UNKNOWN -> new UnknownManager(context, fragmentManager);
        };
    }
}

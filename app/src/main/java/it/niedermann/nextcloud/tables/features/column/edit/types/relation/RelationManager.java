package it.niedermann.nextcloud.tables.features.column.edit.types.relation;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentManager;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.attributes.RelationAttributes;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.databinding.ManageRelationBinding;
import it.niedermann.nextcloud.tables.features.column.edit.types.ColumnEditView;
import it.niedermann.nextcloud.tables.repository.TablesRepository.RelationTarget;
import it.niedermann.nextcloud.tables.util.TableFormatter;

/// Choose the linked table and the column used as label.
/// The table can not be changed afterwards, because existing cells would link wrong rows.
public class RelationManager extends ColumnEditView<ManageRelationBinding> {

    private List<RelationTarget> targets = List.of();

    public RelationManager(@NonNull Context context) {
        super(context);
    }

    public RelationManager(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public RelationManager(@NonNull Context context,
                           @NonNull Supplier<CompletableFuture<List<RelationTarget>>> targetsSupplier,
                           @Nullable FragmentManager fragmentManager) {
        super(context, ManageRelationBinding.inflate(LayoutInflater.from(context)), fragmentManager);

        binding.target.setOnItemClickListener((parent, view, position, id) -> {
            final var target = targets.get(position);
            setAttributes(new RelationAttributes(
                    RelationAttributes.TARGET_TABLE,
                    target.table().getRemoteId(),
                    target.labelColumns().get(0).getRemoteId()));
        });
        binding.label.setOnItemClickListener((parent, view, position, id) -> getTarget().ifPresent(target -> {
            final var attributes = fullColumn.getColumn().getRelationAttributes();
            setAttributes(new RelationAttributes(
                    attributes.relationTargetType(),
                    attributes.relationTargetRemoteId(),
                    target.labelColumns().get(position).getRemoteId()));
        }));

        targetsSupplier.get().whenCompleteAsync((result, exception) -> {
            targets = result == null ? List.of() : result;
            binding.target.setAdapter(createAdapter(targets.stream()
                    .map(target -> TableFormatter.getTitleWithEmoji(target.table()))
                    .toList()));
            updateViews();
        }, ContextCompat.getMainExecutor(context));
    }

    @Override
    public void setFullColumn(@NonNull FullColumn fullColumn) {
        super.setFullColumn(fullColumn);
        updateViews();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        updateViews();
    }

    @Override
    public boolean isValid() {
        final var attributes = fullColumn.getColumn().getRelationAttributes();
        return attributes.relationTargetRemoteId() != null && attributes.relationLabelColumnRemoteId() != null;
    }

    private void setAttributes(@NonNull RelationAttributes attributes) {
        fullColumn.getColumn().setRelationAttributes(attributes);
        updateViews();
    }

    private void updateViews() {
        if (fullColumn == null) {
            return;
        }

        final var target = getTarget();
        final var labelColumns = target.map(RelationTarget::labelColumns).orElseGet(List::of);
        final var labelColumnRemoteId = fullColumn.getColumn().getRelationAttributes().relationLabelColumnRemoteId();

        binding.target.setText(target.map(RelationTarget::table).map(TableFormatter::getTitleWithEmoji).orElse(null), false);
        binding.targetWrapper.setEnabled(isEnabled() && isCreateMode());

        binding.label.setAdapter(createAdapter(labelColumns.stream().map(Column::getTitle).toList()));
        binding.label.setText(labelColumns.stream()
                .filter(column -> Objects.equals(column.getRemoteId(), labelColumnRemoteId))
                .map(Column::getTitle)
                .findAny()
                .orElse(null), false);
        binding.labelWrapper.setEnabled(isEnabled() && target.isPresent());

        // For example a view or a table that is not shared with the user
        binding.targetNotAvailable.setVisibility(!isCreateMode() && target.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private Optional<RelationTarget> getTarget() {
        final var attributes = fullColumn.getColumn().getRelationAttributes();
        return RelationAttributes.TARGET_TABLE.equals(attributes.relationTargetType())
                ? targets.stream()
                .filter(target -> Objects.equals(target.table().getRemoteId(), attributes.relationTargetRemoteId()))
                .findAny()
                : Optional.empty();
    }

    @NonNull
    private ArrayAdapter<String> createAdapter(@NonNull List<String> items) {
        return new ArrayAdapter<>(getContext(), R.layout.item_option, items);
    }
}

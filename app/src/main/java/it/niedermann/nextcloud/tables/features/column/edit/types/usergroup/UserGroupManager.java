package it.niedermann.nextcloud.tables.features.column.edit.types.usergroup;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CompoundButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;

import java.util.List;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.attributes.UserGroupAttributes;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.databinding.ManageUsergroupBinding;
import it.niedermann.nextcloud.tables.features.column.edit.types.ColumnEditView;
import it.niedermann.nextcloud.tables.features.row.editor.ProposalProvider;
import it.niedermann.nextcloud.tables.features.row.editor.type.usergroup.UserGroupEditor;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsAutocompleteResult;
import it.niedermann.nextcloud.tables.util.UserGroupUtil;

public class UserGroupManager extends ColumnEditView<ManageUsergroupBinding> {

    private List<CompoundButton> types;
    private Column defaultValueColumn;
    private UserGroupEditor defaultValueEditor;
    /// Setting the initial values must not drop parts of the default value
    private boolean initialized = false;

    public UserGroupManager(@NonNull Context context) {
        super(context);
    }

    public UserGroupManager(@NonNull Context context,
                            @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public UserGroupManager(@NonNull Context context,
                            @NonNull Account account,
                            @NonNull ProposalProvider<OcsAutocompleteResult> proposalProvider,
                            @Nullable FragmentManager fragmentManager) {
        super(context, ManageUsergroupBinding.inflate(LayoutInflater.from(context)), fragmentManager);

        types = List.of(binding.users, binding.groups, binding.teams);

        // The editor for cells is used for the default value, too. It searches according to the attributes of this column
        defaultValueColumn = new Column();
        defaultValueColumn.setDataType(EDataType.USERGROUP);
        defaultValueColumn.setTitle(context.getString(R.string.simple_default_value));
        defaultValueEditor = new UserGroupEditor(account, context, defaultValueColumn, proposalProvider);
        binding.defaultValue.addView(defaultValueEditor);

        types.forEach(type -> type.setOnCheckedChangeListener((v, checked) -> onAttributesChanged()));
        binding.selectMultipleItems.setOnCheckedChangeListener((v, checked) -> onAttributesChanged());
    }

    private void onAttributesChanged() {
        if (!initialized) {
            return;
        }

        final var attributes = getAttributes();
        defaultValueColumn.setUserGroupAttributes(attributes);

        final var defaultValue = new FullData(EDataType.USERGROUP);
        defaultValue.setUserGroups(UserGroupUtil.filterAllowed(getDefaultValue().getUserGroups(), attributes));
        defaultValueEditor.setFullData(defaultValue);

        updateViews();
    }

    /// The last checked type can not be unchecked
    private void updateViews() {
        final var checkedTypes = types.stream().filter(CompoundButton::isChecked).count();
        types.forEach(type -> type.setEnabled(isEnabled() && !(type.isChecked() && checkedTypes == 1)));
        binding.selectMultipleItems.setEnabled(isEnabled());
        binding.showUserStatus.setEnabled(isEnabled());
        binding.showUserStatus.setVisibility(binding.users.isChecked() ? View.VISIBLE : View.GONE);
        binding.defaultValue.setVisibility(isEnabled() ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private FullData getDefaultValue() {
        final var fullData = defaultValueEditor.getFullData();
        return fullData == null ? new FullData(EDataType.USERGROUP) : fullData;
    }

    @NonNull
    private UserGroupAttributes getAttributes() {
        return new UserGroupAttributes(
                binding.selectMultipleItems.isChecked(),
                binding.users.isChecked(),
                binding.groups.isChecked(),
                binding.teams.isChecked(),
                binding.users.isChecked() && binding.showUserStatus.isChecked()
        );
    }

    @NonNull
    @Override
    public FullColumn getFullColumn() {
        fullColumn.getColumn().setUserGroupAttributes(getAttributes());
        fullColumn.setDefaultUserGroups(getDefaultValue().getUserGroups());
        return super.getFullColumn();
    }

    @Override
    public void setFullColumn(@NonNull FullColumn fullColumn) {
        super.setFullColumn(fullColumn);

        final var attributes = fullColumn.getColumn().getUserGroupAttributes();
        final var defaultValue = new FullData(EDataType.USERGROUP);
        defaultValue.setUserGroups(fullColumn.getDefaultUserGroups());

        initialized = false;
        binding.groups.setChecked(attributes.usergroupSelectGroups());
        binding.teams.setChecked(attributes.usergroupSelectTeams());
        binding.users.setChecked(attributes.usergroupSelectUsers()
                || !(attributes.usergroupSelectGroups() || attributes.usergroupSelectTeams()));
        binding.selectMultipleItems.setChecked(attributes.usergroupMultipleItems());
        binding.showUserStatus.setChecked(attributes.showUserStatus());
        defaultValueColumn.setUserGroupAttributes(getAttributes());
        defaultValueEditor.setFullData(defaultValue);
        initialized = true;

        updateViews();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        updateViews();
    }
}

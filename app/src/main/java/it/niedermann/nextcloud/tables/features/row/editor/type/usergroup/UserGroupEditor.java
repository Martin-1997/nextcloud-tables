package it.niedermann.nextcloud.tables.features.row.editor.type.usergroup;

import static java.util.function.Predicate.not;

import android.content.Context;
import android.view.View;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.Px;


import java.util.Collections;
import com.google.android.material.chip.Chip;
import it.niedermann.nextcloud.tables.util.UserGroupUtil;
import java.util.Optional;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.features.row.editor.ProposalProvider;
import it.niedermann.nextcloud.tables.features.row.editor.type.AutocompleteEditViewWithDefaultDropdown;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsAutocompleteResult;

public class UserGroupEditor extends AutocompleteEditViewWithDefaultDropdown<OcsAutocompleteResult> {

    public UserGroupEditor(@NonNull Context context) {
        super(context);
    }

    public UserGroupEditor(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public UserGroupEditor(@NonNull Account account,
                           @NonNull Context context,
                           @NonNull Column column,
                           @NonNull ProposalProvider<OcsAutocompleteResult> proposalProvider) {
        super(account, context, column, proposalProvider, R.drawable.ic_baseline_person_24);
    }

    /// @param proposal `null` if the search term has been cleared, which does not affect already selected entries
    @Override
    protected void writeSelectedValueToModel(@Nullable OcsAutocompleteResult proposal) {
        if (proposal == null || fullData == null) {
            return;
        }

        fullData.setUserGroups(UserGroupUtil.select(
                fullData.getUserGroups(),
                mapAutocompleteResultToUserGroup(proposal),
                column.getUserGroupAttributes().usergroupMultipleItems()));
        showSelection();
    }

    @Override
    public void setFullData(@NonNull FullData fullData) {
        super.setFullData(fullData);
        binding.searchWrapper.setHint(column.getTitle());
        showSelection();
    }

    private void showSelection() {
        final var userGroups = Optional.ofNullable(fullData)
                .map(FullData::getUserGroups)
                .orElseGet(Collections::emptyList);

        binding.selection.removeAllViews();
        binding.selection.setVisibility(userGroups.isEmpty() ? View.GONE : View.VISIBLE);

        for (final var userGroup : userGroups) {
            final var label = UserGroupUtil.getLabel(userGroup);
            final var chip = new Chip(getContext());
            chip.setText(label);
            chip.setCloseIconVisible(true);
            chip.setCloseIconContentDescription(getContext().getString(R.string.remove_item, label));
            chip.setOnCloseIconClickListener(v -> {
                fullData.setUserGroups(UserGroupUtil.remove(fullData.getUserGroups(), userGroup));
                showSelection();
                onValueChanged();
            });
            binding.selection.addView(chip);
        }
    }

    @NonNull
    @Override
    public Optional<String> validate() {
        final var errorMessages = super.validate();

        if (errorMessages.isPresent()) {
            return errorMessages;
        }

        final boolean valid = !column.isMandatory() || Optional
                .ofNullable(fullData)
                .map(FullData::getUserGroups)
                .map(usergroups -> !usergroups.isEmpty())
                .orElse(false);

        return valid
                ? Optional.empty()
                : Optional.of(getContext().getString(R.string.validation_mandatory));
    }

    @NonNull
    private UserGroup mapAutocompleteResultToUserGroup(@NonNull OcsAutocompleteResult proposal) {
        final var userGroup = new UserGroup();
        userGroup.setAccountId(account.getId());
        userGroup.setDisplayName(proposal.label());
        userGroup.setRemoteId(proposal.id());
        userGroup.setType(mapAutocompleteSourceToUserGroupType(proposal.source()));
        return userGroup;
    }

    @NonNull
    private EUserGroupType mapAutocompleteSourceToUserGroupType(@Nullable OcsAutocompleteResult.OcsAutocompleteSource source) {
        if (source == null) {
            return EUserGroupType.UNKNOWN;
        }

        return switch (source) {
            case USERS -> EUserGroupType.USER;
            case GROUPS -> EUserGroupType.GROUP;
            case TEAMS -> EUserGroupType.TEAM;
        };
    }

    /// The selection is displayed below the text field which is only used for searching
    @Nullable
    @Override
    protected String fullDataToDropDownString() {
        return null;
    }

    @Override
    protected Optional<String> getTitle(@Nullable OcsAutocompleteResult item) {
        final var optionalItem = Optional.ofNullable(item);

//        final var subline = optionalItem
//                .map(OcsAutocompleteResult::subline)
//                .filter(not(String::isBlank));

        return optionalItem
                .map(OcsAutocompleteResult::label)
                .filter(not(String::isBlank))
                .or(() -> optionalItem
                        .map(OcsAutocompleteResult::id)
                        .filter(not(String::isBlank)));
    }

    @Override
    protected Optional<String> getSubline(@Nullable OcsAutocompleteResult item) {
        return Optional.ofNullable(item)
                .map(OcsAutocompleteResult::subline)
                .filter(not(String::isBlank));
    }

    @Override
    protected Optional<ThumbDescriptor> getThumb(@Nullable OcsAutocompleteResult item, @Px int size) {
        final var optionalItem = Optional.ofNullable(item);
        // The server sends names of CSS classes as icon, only users do have an avatar
        return optionalItem
                .filter(result -> result.source() == OcsAutocompleteResult.OcsAutocompleteSource.USERS)
                .map(OcsAutocompleteResult::id)
                .filter(not(String::isBlank))
                .map(userId -> avatarUtil.getAvatarUrl(account, size, userId))
                .map(url -> new ThumbDescriptor(url,
                        R.drawable.ic_baseline_person_24,
                        it.niedermann.android.markdown.R.drawable.ic_baseline_broken_image_24));

    }
}

package it.niedermann.nextcloud.tables.features.view.edit;

import static java.util.Objects.requireNonNull;

import androidx.annotation.StringRes;
import java.util.Optional;
import java.util.function.Consumer;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EViewLayout;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.emoji2.emojipicker.EmojiViewItem;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.function.LongConsumer;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.databinding.ActivityEditViewBinding;
import it.niedermann.nextcloud.tables.databinding.ItemFilterGroupBinding;
import it.niedermann.nextcloud.tables.features.exception.ExceptionDialogFragment;
import it.niedermann.nextcloud.tables.features.exception.ExceptionHandler;
import it.niedermann.nextcloud.tables.features.table.view.FilterDialogFragment;
import it.niedermann.nextcloud.tables.ui.emojipicker.EmojiPickerBottomSheet;
import it.niedermann.nextcloud.tables.util.FilterFormatter;

/// Creates or edits a [SavedView]
public class EditViewActivity extends AppCompatActivity implements EmojiPickerBottomSheet.EmojiPickerListener {

    private static final String KEY_ACCOUNT = "account";
    private static final String KEY_TABLE = "table";
    private static final String KEY_VIEW = "view";
    private static final String KEY_DRAFT = "draft";
    private static final String KEY_FILTER_GROUP = "filter_group";
    private static final List<Long> META_COLUMNS = List.of(SortRule.META_ID, SortRule.META_CREATED_BY, SortRule.META_CREATED_AT, SortRule.META_LAST_EDIT_BY, SortRule.META_LAST_EDIT_AT);

    private Account account;
    private Table table;
    private SavedView view;
    private ActivityEditViewBinding binding;
    private EditViewViewModel editViewViewModel;
    private FilterFormatter filterFormatter;
    /// `null` until the columns are loaded
    @Nullable
    private ViewDraft draft;
    private List<FullColumn> columns = List.of();
    /// Group the currently edited condition belongs to
    private int filterGroup = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler(this));

        final var intent = getIntent();
        account = (Account) requireNonNull(intent.getSerializableExtra(KEY_ACCOUNT), KEY_ACCOUNT + " must be provided");
        table = (Table) requireNonNull(intent.getSerializableExtra(KEY_TABLE), KEY_TABLE + " must be provided");
        view = (SavedView) requireNonNull(intent.getSerializableExtra(KEY_VIEW), KEY_VIEW + " must be provided");

        binding = ActivityEditViewBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        setTitle(view.getId() == 0 ? getString(R.string.create_view) : getString(R.string.edit_item, view.getTitleWithEmoji()));
        applyInsets(binding.toolbar, false);
        applyInsets(binding.scrollView, true);

        filterFormatter = new FilterFormatter(this);
        editViewViewModel = new ViewModelProvider(this).get(EditViewViewModel.class);

        if (savedInstanceState == null) {
            binding.title.setText(view.getTitle());
            if (!view.getEmoji().isEmpty()) {
                binding.emoji.setText(view.getEmoji());
            }
        } else {
            draft = (ViewDraft) savedInstanceState.getSerializable(KEY_DRAFT);
            filterGroup = savedInstanceState.getInt(KEY_FILTER_GROUP);
            binding.emoji.setText(savedInstanceState.getString(KEY_VIEW));
        }

        binding.emoji.setOnClickListener(v -> new EmojiPickerBottomSheet().show(getSupportFragmentManager(), EmojiPickerBottomSheet.class.getSimpleName()));
        binding.addFilterGroup.setOnClickListener(v -> addCondition(Integer.MAX_VALUE));
        binding.addSort.setOnClickListener(v -> addSort());
        getSupportFragmentManager().setFragmentResultListener(FilterDialogFragment.REQUEST_KEY, this, (key, result) -> {
            if (draft != null) {
                draft.addCondition(filterGroup, FilterDialogFragment.getFilter(result));
                updateFilter();
            }
        });

        editViewViewModel.getColumns(table).whenCompleteAsync((loadedColumns, exception) -> {
            if (exception != null) {
                showException(exception);
            } else if (!isDestroyed()) {
                setColumns(loadedColumns);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void setColumns(@NonNull List<FullColumn> columns) {
        this.columns = columns;
        if (draft == null) {
            draft = new ViewDraft(view, columns);
        }

        final var adapter = new ViewColumnsAdapter(draft, remoteId -> filterFormatter.getTitle(remoteId, columns));
        binding.columns.setAdapter(adapter);
        adapter.createTouchHelper().attachToRecyclerView(binding.columns);
        binding.content.setVisibility(View.VISIBLE);
        updateFilter();
        updateSort();
        setupLayout();
    }

    private void setupLayout() {
        final var draft = requireNonNull(this.draft);
        final var supported = Optional.ofNullable(account.getTablesVersion()).map(TablesVersion::supportsViewLayouts).orElse(false);
        binding.layoutSection.setVisibility(supported ? View.VISIBLE : View.GONE);
        if (!supported) {
            return;
        }

        binding.layout.check(switch (draft.getLayout()) {
            case TABLE -> R.id.layoutTable;
            case TILES -> R.id.layoutTiles;
            case GALLERY -> R.id.layoutGallery;
        });
        binding.layout.setOnCheckedChangeListener((group, checkedId) -> {
            draft.setLayout(checkedId == R.id.layoutTiles ? EViewLayout.TILES : checkedId == R.id.layoutGallery ? EViewLayout.GALLERY : EViewLayout.TABLE);
            updateCardSources();
        });
        binding.cardTitle.setOnClickListener(v -> chooseCardSource(R.string.view_card_title, R.string.view_card_title_automatic, columns, draft::setCardTitleSource));
        binding.cardImage.setOnClickListener(v -> chooseCardSource(R.string.view_card_image, R.string.view_card_image_none, columns.stream()
                .filter(column -> column.getColumn().getDataType() == EDataType.TEXT_LINK)
                .toList(), draft::setCardBackgroundSource));
        updateCardSources();
    }

    private void updateCardSources() {
        final var draft = requireNonNull(this.draft);
        binding.cardSources.setVisibility(draft.getLayout() == EViewLayout.TABLE ? View.GONE : View.VISIBLE);
        binding.cardTitle.setText(getString(R.string.view_card_source, getString(R.string.view_card_title), draft.getCardTitleSource() == null
                ? getString(R.string.view_card_title_automatic)
                : filterFormatter.getTitle(draft.getCardTitleSource(), columns)));
        binding.cardImage.setText(getString(R.string.view_card_source, getString(R.string.view_card_image), draft.getCardBackgroundSource() == null
                ? getString(R.string.view_card_image_none)
                : filterFormatter.getTitle(draft.getCardBackgroundSource(), columns)));
    }

    /// @param none label of the entry which resets the source
    private void chooseCardSource(@StringRes int title, @StringRes int none, @NonNull List<FullColumn> sources, @NonNull Consumer<Long> onSelected) {
        final var synchronizedColumns = sources.stream().filter(column -> column.getColumn().getRemoteId() != null).toList();
        final var labels = Stream.concat(
                Stream.of(getString(none)),
                synchronizedColumns.stream().map(column -> column.getColumn().getTitle())).toArray(String[]::new);
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setItems(labels, (dialog, which) -> {
                    onSelected.accept(which == 0 ? null : synchronizedColumns.get(which - 1).getColumn().getRemoteId());
                    updateCardSources();
                })
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    private void updateFilter() {
        final var draft = requireNonNull(this.draft);
        binding.filterUnsupported.setVisibility(draft.hasHiddenConditions() ? View.VISIBLE : View.GONE);
        binding.filterGroups.removeAllViews();

        final var groups = draft.getFilter();
        for (int i = 0; i < groups.size(); i++) {
            final var position = i;
            final var group = ItemFilterGroupBinding.inflate(getLayoutInflater(), binding.filterGroups, true);
            group.or.setVisibility(position == 0 ? View.GONE : View.VISIBLE);
            group.addCondition.setOnClickListener(v -> addCondition(position));
            groups.get(position).forEach(rule -> group.conditions.addView(createChip(filterFormatter.format(rule, columns), () -> {
                draft.removeCondition(position, rule);
                updateFilter();
            })));
        }
        binding.addFilterGroup.setText(groups.isEmpty() ? R.string.view_add_condition : R.string.view_add_group);
    }

    private void addCondition(int group) {
        final var filterable = columns.stream()
                .filter(column -> column.getColumn().getRemoteId() != null)
                .filter(column -> !FilterOperator.getSupportedOperators(column.getColumn().getDataType()).isEmpty())
                .toList();
        chooseColumn(filterable.stream().map(column -> column.getColumn().getRemoteId()).toList(), remoteId -> filterable.stream()
                .filter(column -> remoteId == requireNonNull(column.getColumn().getRemoteId()))
                .findAny()
                .ifPresent(column -> {
                    filterGroup = group;
                    FilterDialogFragment.newInstance(account, column).show(getSupportFragmentManager(), FilterDialogFragment.class.getSimpleName());
                }));
    }

    private void updateSort() {
        final var draft = requireNonNull(this.draft);
        binding.sort.removeAllViews();
        draft.getSort().forEach(rule -> {
            final var chip = createChip(filterFormatter.format(rule, columns), () -> {
                draft.removeSort(rule);
                updateSort();
            });
            chip.setOnClickListener(v -> {
                draft.toggleSort(rule);
                updateSort();
            });
            binding.sort.addView(chip);
        });
        binding.sortHint.setVisibility(draft.getSort().isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void addSort() {
        final var draft = requireNonNull(this.draft);
        final var used = draft.getSort().stream().map(SortRule::columnRemoteId).toList();
        final var sortable = Stream.concat(
                        columns.stream().map(column -> column.getColumn().getRemoteId()).filter(remoteId -> remoteId != null),
                        META_COLUMNS.stream())
                .filter(remoteId -> !used.contains(remoteId))
                .toList();
        chooseColumn(sortable, remoteId -> {
            draft.addSort(remoteId);
            updateSort();
        });
    }

    private void chooseColumn(@NonNull List<Long> remoteIds, @NonNull LongConsumer onSelected) {
        final var titles = remoteIds.stream().map(remoteId -> filterFormatter.getTitle(remoteId, columns)).toArray(String[]::new);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.choose_column)
                .setItems(titles, (dialog, which) -> onSelected.accept(remoteIds.get(which)))
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    @NonNull
    private Chip createChip(@NonNull String label, @NonNull Runnable onRemove) {
        final var chip = new Chip(this);
        chip.setText(label);
        chip.setCloseIconVisible(true);
        chip.setCloseIconContentDescription(getString(R.string.remove_item, label));
        chip.setOnCloseIconClickListener(v -> onRemove.run());
        return chip;
    }

    private void applyInsets(@NonNull View target, boolean bottom) {
        ViewCompat.setOnApplyWindowInsetsListener(target, (v, windowInsets) -> {
            final var insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            final var mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            mlp.leftMargin = insets.left;
            mlp.rightMargin = insets.right;
            if (bottom) {
                mlp.bottomMargin = insets.bottom;
            }
            v.setLayoutParams(mlp);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    @Override
    public void onEmojiPicked(@NonNull EmojiViewItem emojiViewItem) {
        binding.emoji.setText(emojiViewItem.getEmoji());
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_edit_table, menu);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.save) {
            save();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void save() {
        if (draft == null) {
            return;
        }

        final var title = String.valueOf(binding.title.getText()).trim();
        binding.titleWrapper.setError(title.isEmpty() ? getString(R.string.view_title_required) : null);
        if (title.isEmpty()) {
            return;
        }

        if (!draft.hasSelectedColumns()) {
            Toast.makeText(this, R.string.view_columns_required, Toast.LENGTH_LONG).show();
            return;
        }

        editViewViewModel.save(account, table, draft.toView(title, binding.emoji.getText().toString())).whenCompleteAsync((result, exception) -> {
            if (exception == null) {
                finish();
            } else {
                showException(exception);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void showException(@NonNull Throwable exception) {
        if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            ExceptionDialogFragment.newInstance(exception, account).show(getSupportFragmentManager(), ExceptionDialogFragment.class.getSimpleName());
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(KEY_DRAFT, draft);
        outState.putInt(KEY_FILTER_GROUP, filterGroup);
        outState.putString(KEY_VIEW, binding.emoji.getText().toString());
    }

    /// @param view has the ID `0` if it should be created
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Account account, @NonNull Table table, @NonNull SavedView view) {
        return new Intent(context, EditViewActivity.class)
                .putExtra(KEY_ACCOUNT, account)
                .putExtra(KEY_TABLE, table)
                .putExtra(KEY_VIEW, view);
    }
}

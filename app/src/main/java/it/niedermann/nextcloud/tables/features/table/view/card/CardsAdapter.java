package it.niedermann.nextcloud.tables.features.table.view.card;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.List;
import java.util.stream.Collectors;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.databinding.ItemCardBinding;
import it.niedermann.nextcloud.tables.util.FilePreviewUtil;

public class CardsAdapter extends RecyclerView.Adapter<CardsAdapter.ViewHolder> {

    private static final int PREVIEW_SIZE = 512;

    private final Listener listener;
    private Account account;
    private List<Card> cards = List.of();

    public CardsAdapter(@NonNull Listener listener) {
        this.listener = listener;
        setHasStableIds(true);
    }

    public void setItems(@NonNull Account account, @NonNull List<Card> cards) {
        this.account = account;
        this.cards = cards;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemCardBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        final var card = cards.get(position);
        final var binding = holder.binding;

        binding.title.setText(card.title().isEmpty() ? binding.getRoot().getContext().getString(R.string.view_card_untitled) : card.title());
        binding.details.setText(card.details().stream()
                .map(detail -> detail.label() + ": " + detail.value())
                .collect(Collectors.joining("\n")));
        binding.details.setVisibility(card.details().isEmpty() ? View.GONE : View.VISIBLE);
        binding.image.setVisibility(card.imageFileId() == null ? View.GONE : View.VISIBLE);
        if (card.imageFileId() == null) {
            Glide.with(binding.image).clear(binding.image);
        } else {
            Glide.with(binding.image)
                    .load(FilePreviewUtil.getPreviewUrl(account, card.imageFileId(), PREVIEW_SIZE))
                    .error(it.niedermann.android.markdown.R.drawable.ic_baseline_broken_image_24)
                    .centerCrop()
                    .into(binding.image);
        }

        binding.getRoot().setOnClickListener(v -> listener.onCardClicked(card.row()));
        binding.getRoot().setOnLongClickListener(v -> {
            listener.onCardLongClicked(v, card.row());
            return true;
        });
    }

    @Override
    public long getItemId(int position) {
        return cards.get(position).row().getRow().getId();
    }

    @Override
    public int getItemCount() {
        return cards.size();
    }

    public interface Listener {
        void onCardClicked(@NonNull FullRow row);

        void onCardLongClicked(@NonNull View anchor, @NonNull FullRow row);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemCardBinding binding;

        public ViewHolder(@NonNull ItemCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}

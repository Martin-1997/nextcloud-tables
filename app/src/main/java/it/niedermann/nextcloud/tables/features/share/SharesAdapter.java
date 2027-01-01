package it.niedermann.nextcloud.tables.features.share;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.databinding.ItemShareBinding;
import it.niedermann.nextcloud.tables.repository.share.Share;
import it.niedermann.nextcloud.tables.repository.share.ShareType;

public class SharesAdapter extends RecyclerView.Adapter<SharesAdapter.ViewHolder> {

    private final List<Share> shares = new ArrayList<>();
    private final Listener listener;

    public SharesAdapter(@NonNull Listener listener) {
        this.listener = listener;
        setHasStableIds(true);
    }

    public void setItems(@NonNull List<Share> shares) {
        this.shares.clear();
        this.shares.addAll(shares);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemShareBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        final var share = shares.get(position);
        final var binding = holder.binding;
        final var context = binding.getRoot().getContext();
        final var title = ShareFormatter.getTitle(context, share);
        binding.title.setText(title);
        binding.description.setText(ShareFormatter.getDescription(context, share));
        binding.copyLink.setVisibility(share.type() == ShareType.LINK ? View.VISIBLE : View.GONE);
        binding.copyLink.setOnClickListener(v -> listener.onCopyLink(share));
        binding.remove.setContentDescription(context.getString(R.string.remove_item, title));
        binding.remove.setOnClickListener(v -> listener.onRemove(share));
        binding.getRoot().setOnClickListener(v -> listener.onEditPermissions(share));
    }

    @Override
    public long getItemId(int position) {
        return shares.get(position).id();
    }

    @Override
    public int getItemCount() {
        return shares.size();
    }

    public interface Listener {
        void onEditPermissions(@NonNull Share share);

        void onCopyLink(@NonNull Share share);

        void onRemove(@NonNull Share share);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemShareBinding binding;

        public ViewHolder(@NonNull ItemShareBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}

package it.niedermann.nextcloud.tables.features.history;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import it.niedermann.nextcloud.tables.databinding.ItemActivityBinding;
import it.niedermann.nextcloud.tables.repository.activity.Activity;

public class HistoryAdapter extends ListAdapter<Activity, HistoryAdapter.ViewHolder> {

    public HistoryAdapter() {
        super(new DiffUtil.ItemCallback<>() {
            @Override
            public boolean areItemsTheSame(@NonNull Activity oldItem, @NonNull Activity newItem) {
                return oldItem.id() == newItem.id();
            }

            @Override
            public boolean areContentsTheSame(@NonNull Activity oldItem, @NonNull Activity newItem) {
                return oldItem.equals(newItem);
            }
        });
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemActivityBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        final var activity = getItem(position);
        final var dateTime = activity.dateTime();
        holder.binding.text.setText(activity.text());
        holder.binding.dateTime.setVisibility(dateTime == null ? View.GONE : View.VISIBLE);
        holder.binding.dateTime.setText(dateTime == null ? null : DateUtils.getRelativeDateTimeString(
                holder.binding.getRoot().getContext(), dateTime.toEpochMilli(), DateUtils.MINUTE_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0));
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemActivityBinding binding;

        public ViewHolder(@NonNull ItemActivityBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}

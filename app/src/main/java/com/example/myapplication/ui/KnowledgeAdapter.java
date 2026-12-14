package com.example.myapplication.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.example.myapplication.R;
import com.example.myapplication.data.KnowledgeEntry;
import com.example.myapplication.util.FileStorageHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;

/**
 * Efficient RecyclerView ListAdapter with ViewHolder recycling and DiffUtil updates.
 */
public class KnowledgeAdapter extends ListAdapter<KnowledgeEntry, KnowledgeAdapter.ViewHolder> {

    public interface Listener {
        void onOpen(KnowledgeEntry entry);
        void onReview(KnowledgeEntry entry);
        void onTogglePin(KnowledgeEntry entry);
        void onDelete(KnowledgeEntry entry);
    }

    private final Listener listener;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM d, HH:mm", Locale.getDefault());

    public KnowledgeAdapter(@NonNull Listener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    private static final DiffUtil.ItemCallback<KnowledgeEntry> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<KnowledgeEntry>() {
                @Override
                public boolean areItemsTheSame(@NonNull KnowledgeEntry oldItem, @NonNull KnowledgeEntry newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull KnowledgeEntry oldItem, @NonNull KnowledgeEntry newItem) {
                    return oldItem.title.equals(newItem.title)
                            && oldItem.category.equals(newItem.category)
                            && oldItem.tags.equals(newItem.tags)
                            && oldItem.summary.equals(newItem.summary)
                            && Objects.equals(oldItem.attachmentPath, newItem.attachmentPath)
                            && oldItem.isPinned == newItem.isPinned
                            && oldItem.reviewCount == newItem.reviewCount
                            && oldItem.updatedAt == newItem.updatedAt
                            && oldItem.isSynced == newItem.isSynced;
                }
            };

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_knowledge_entry, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), listener, dateFormat);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final MaterialCardView cardEntry;
        private final View viewAccentBar;
        private final TextView tvTitle;
        private final TextView tvSyncBadge;
        private final TextView tvCategory;
        private final TextView tvTags;
        private final TextView tvSummary;
        private final TextView tvAttachmentBadge;
        private final TextView tvMeta;
        private final MaterialButton btnReview;
        private final ImageButton btnPin;
        private final ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardEntry = itemView.findViewById(R.id.cardEntry);
            viewAccentBar = itemView.findViewById(R.id.viewAccentBar);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvSyncBadge = itemView.findViewById(R.id.tvSyncBadge);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvTags = itemView.findViewById(R.id.tvTags);
            tvSummary = itemView.findViewById(R.id.tvSummary);
            tvAttachmentBadge = itemView.findViewById(R.id.tvAttachmentBadge);
            tvMeta = itemView.findViewById(R.id.tvMeta);
            btnReview = itemView.findViewById(R.id.btnReview);
            btnPin = itemView.findViewById(R.id.btnPin);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }

        void bind(KnowledgeEntry entry, Listener listener, SimpleDateFormat dateFormat) {
            Context ctx = itemView.getContext();
            tvTitle.setText(entry.title);

            if (entry.isSynced) {
                tvSyncBadge.setText(R.string.status_synced);
                tvSyncBadge.setBackgroundResource(R.drawable.bg_badge_synced);
                tvSyncBadge.setTextColor(ContextCompat.getColor(ctx, R.color.synced_text));
            } else {
                tvSyncBadge.setText(R.string.status_pending);
                tvSyncBadge.setBackgroundResource(R.drawable.bg_badge_pending);
                tvSyncBadge.setTextColor(ContextCompat.getColor(ctx, R.color.pending_text));
            }

            tvCategory.setText(entry.category);
            if (entry.tags.isEmpty()) {
                tvTags.setVisibility(View.GONE);
            } else {
                tvTags.setVisibility(View.VISIBLE);
                tvTags.setText(entry.tags);
            }
            tvSummary.setText(entry.summary);

            if (entry.attachmentPath != null && !entry.attachmentPath.isEmpty()) {
                tvAttachmentBadge.setVisibility(View.VISIBLE);
                tvAttachmentBadge.setText(ctx.getString(
                        R.string.attachment_format,
                        FileStorageHelper.getDisplayName(entry.attachmentPath)));
            } else {
                tvAttachmentBadge.setVisibility(View.GONE);
            }

            String reviews = ctx.getString(R.string.reviews_count_format, entry.reviewCount);
            String updated = ctx.getString(R.string.updated_at_format, dateFormat.format(new Date(entry.updatedAt)));
            tvMeta.setText(reviews + " • " + updated);

            int accentColor = ContextCompat.getColor(ctx, entry.isPinned
                    ? R.color.pinned_accent
                    : (entry.isSynced ? R.color.synced_text : R.color.pending_text));
            viewAccentBar.setBackgroundColor(accentColor);
            cardEntry.setStrokeColor(ContextCompat.getColor(ctx,
                    entry.isPinned ? R.color.pinned_accent : R.color.card_stroke));
            int pinColor = ContextCompat.getColor(ctx, entry.isPinned ? R.color.pinned_accent : R.color.subtle_text);
            btnPin.setImageTintList(ColorStateList.valueOf(pinColor));
            btnPin.setContentDescription(ctx.getString(entry.isPinned ? R.string.unpin_entry : R.string.pin_entry));

            itemView.setOnClickListener(v -> listener.onOpen(entry));
            btnReview.setOnClickListener(v -> listener.onReview(entry));
            btnPin.setOnClickListener(v -> listener.onTogglePin(entry));
            btnDelete.setOnClickListener(v -> listener.onDelete(entry));
        }
    }
}

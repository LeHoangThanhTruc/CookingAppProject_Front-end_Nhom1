package com.example.cookingapp;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

public class CreatePostMediaAdapter extends
        RecyclerView.Adapter<CreatePostMediaAdapter.MediaViewHolder> {

    public interface OnMediaActionListener {

        void onRemoveMedia(SelectedPostMedia media);

        void onPreviewMedia(SelectedPostMedia media);
    }

    private final List<SelectedPostMedia> mediaList =
            new ArrayList<>();

    private final OnMediaActionListener listener;

    private boolean actionsEnabled = true;

    public CreatePostMediaAdapter(
            OnMediaActionListener listener
    ) {
        this.listener = listener;
    }

    public void setItems(List<SelectedPostMedia> items) {

        mediaList.clear();

        if (items != null) {
            mediaList.addAll(items);
        }

        notifyDataSetChanged();
    }

    public void setActionsEnabled(boolean enabled) {

        actionsEnabled = enabled;

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MediaViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_create_post_media,
                        parent,
                        false
                );

        return new MediaViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull MediaViewHolder holder,
            int position
    ) {

        SelectedPostMedia media = mediaList.get(position);

        // Hiển thị ảnh hoặc thumbnail video
        Glide.with(holder.itemView)
                .load(media.getUri())
                .centerCrop()
                .into(holder.imgMedia);

        // Hiển thị biểu tượng dành riêng cho video
        holder.imgVideoPlay.setVisibility(
                media.isVideo() ? View.VISIBLE : View.GONE
        );

        holder.tvMediaType.setVisibility(
                media.isVideo() ? View.VISIBLE : View.GONE
        );

        holder.btnRemove.setEnabled(actionsEnabled);

        holder.btnRemove.setAlpha(
                actionsEnabled ? 1f : 0.5f
        );

        // Xóa media khỏi danh sách
        holder.btnRemove.setOnClickListener(v -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (!actionsEnabled
                    || currentPosition == RecyclerView.NO_POSITION
                    || listener == null) {
                return;
            }

            listener.onRemoveMedia(
                    mediaList.get(currentPosition)
            );
        });

        // Xem trước media
        View.OnClickListener previewListener = v -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (!actionsEnabled
                    || currentPosition == RecyclerView.NO_POSITION
                    || listener == null) {
                return;
            }

            listener.onPreviewMedia(
                    mediaList.get(currentPosition)
            );
        };

        holder.imgMedia.setOnClickListener(previewListener);

        holder.imgVideoPlay.setOnClickListener(
                previewListener
        );
    }

    @Override
    public int getItemCount() {
        return mediaList.size();
    }

    @Override
    public void onViewRecycled(
            @NonNull MediaViewHolder holder
    ) {

        Glide.with(holder.itemView)
                .clear(holder.imgMedia);

        super.onViewRecycled(holder);
    }

    static class MediaViewHolder
            extends RecyclerView.ViewHolder {

        ImageView imgMedia;

        TextView imgVideoPlay;
        TextView tvMediaType;
        TextView btnRemove;

        public MediaViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            imgMedia = itemView.findViewById(
                    R.id.imgSelectedPostMedia
            );

            imgVideoPlay = itemView.findViewById(
                    R.id.imgSelectedVideoPlay
            );

            tvMediaType = itemView.findViewById(
                    R.id.tvSelectedMediaType
            );

            btnRemove = itemView.findViewById(
                    R.id.btnRemoveSelectedMedia
            );
        }
    }
}

package com.example.cookingapp;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class FriendRequestAdapter extends
        RecyclerView.Adapter<FriendRequestAdapter.RequestViewHolder> {

    public interface OnFriendRequestActionListener {

        void onAccept(ApiService.FriendRequestItem item);

        void onReject(ApiService.FriendRequestItem item);

        void onCancel(ApiService.FriendRequestItem item);
    }

    private final Context context;

    private final List<ApiService.FriendRequestItem> items =
            new ArrayList<>();

    private final OnFriendRequestActionListener listener;

    private boolean receivedMode = true;
    private boolean actionPending = false;

    public FriendRequestAdapter(
            Context context,
            OnFriendRequestActionListener listener) {

        this.context = context;
        this.listener = listener;
    }

    // Cập nhật danh sách và chế độ hiển thị
    public void setItems(
            List<ApiService.FriendRequestItem> newItems,
            boolean receivedMode) {

        this.receivedMode = receivedMode;

        items.clear();

        if (newItems != null) {
            items.addAll(newItems);
        }

        notifyDataSetChanged();
    }

    // Vô hiệu hóa thao tác trong lúc API đang xử lý
    public void setActionPending(boolean pending) {

        actionPending = pending;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RequestViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_friend_request,
                        parent,
                        false
                );

        return new RequestViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull RequestViewHolder holder,
            int position) {

        ApiService.FriendRequestItem item = items.get(position);

        // Hiển thị họ tên và username
        holder.name.setText(
                ProfileActivitySupport.valueOrFallback(
                        item.full_name,
                        item.username
                )
        );

        holder.username.setText(
                item.username == null
                        ? ""
                        : "@" + item.username
        );

        // Hiển thị avatar
        ProfileImageLoader.load(
                holder.avatar,
                item.avatar_url
        );

        // Xác định người dùng cần mở trang cá nhân
        final int profileUserId = receivedMode
                ? item.user_id
                : item.friend_id;

        View.OnClickListener openProfile = v -> {

            if (actionPending || profileUserId <= 0) {
                return;
            }

            Intent intent =
                    Frame25MyProfileActivity.createIntent(
                            context,
                            profileUserId
                    );

            context.startActivity(intent);
        };

        holder.avatar.setOnClickListener(openProfile);
        holder.name.setOnClickListener(openProfile);

        // Đặt lại trạng thái trước khi tái sử dụng ViewHolder
        holder.primaryButton.setEnabled(!actionPending);
        holder.secondaryButton.setEnabled(!actionPending);

        holder.primaryButton.setBackgroundTintList(null);
        holder.primaryButton.setTextColor(Color.WHITE);

        holder.primaryButton.setOnClickListener(null);
        holder.secondaryButton.setOnClickListener(null);

        if (receivedMode) {

            // TAB ĐÃ NHẬN
            holder.primaryButton.setText("Chấp nhận");

            holder.secondaryButton.setVisibility(View.VISIBLE);
            holder.secondaryButton.setText("Từ chối");

            // Thiết lập background riêng
            holder.secondaryButton.setBackgroundResource(
                    R.drawable.bg_friend_request_reject
            );

            // Ép màu nền đỏ khi hiển thị
            androidx.core.view.ViewCompat.setBackgroundTintList(
                    holder.secondaryButton,
                    ColorStateList.valueOf(Color.parseColor("#D32F2F"))
            );

            // Màu chữ trắng
            holder.secondaryButton.setTextColor(Color.WHITE);

            holder.primaryButton.setOnClickListener(v -> {

                if (!actionPending
                        && holder.getBindingAdapterPosition()
                        != RecyclerView.NO_POSITION) {

                    listener.onAccept(item);
                }
            });

            holder.secondaryButton.setOnClickListener(v -> {

                if (!actionPending
                        && holder.getBindingAdapterPosition()
                        != RecyclerView.NO_POSITION) {

                    listener.onReject(item);
                }
            });

        } else {

            // TAB ĐÃ GỬI
            holder.primaryButton.setText("Thu hồi lời mời");

            holder.primaryButton.setBackgroundTintList(
                    ColorStateList.valueOf(
                            Color.parseColor("#DFE8D9")
                    )
            );

            holder.primaryButton.setTextColor(
                    Color.parseColor("#315638")
            );

            holder.secondaryButton.setVisibility(View.GONE);

            holder.primaryButton.setOnClickListener(v -> {

                if (!actionPending
                        && holder.getBindingAdapterPosition()
                        != RecyclerView.NO_POSITION) {

                    listener.onCancel(item);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class RequestViewHolder
            extends RecyclerView.ViewHolder {

        ImageView avatar;
        TextView name;
        TextView username;

        Button primaryButton;
        Button secondaryButton;

        public RequestViewHolder(@NonNull View itemView) {

            super(itemView);

            avatar = itemView.findViewById(
                    R.id.imgFriendRequestAvatar
            );

            name = itemView.findViewById(
                    R.id.tvFriendRequestName
            );

            username = itemView.findViewById(
                    R.id.tvFriendRequestUsername
            );

            primaryButton = itemView.findViewById(
                    R.id.btnPrimaryFriendRequest
            );

            secondaryButton = itemView.findViewById(
                    R.id.btnSecondaryFriendRequest
            );
        }
    }
}
package com.example.cookingapp;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FriendAdapter extends
        RecyclerView.Adapter<FriendAdapter.FriendViewHolder> {

    // Callback yêu cầu hủy kết bạn
    public interface OnRemoveFriendListener {
        void onRemoveFriend(ApiService.FriendItem friend);
    }

    private final Context context;

    private final boolean ownList;

    private final OnRemoveFriendListener removeListener;

    // Danh sách gốc nhận từ Backend
    private final List<ApiService.FriendItem> allFriends =
            new ArrayList<>();

    // Danh sách đang hiển thị
    private final List<ApiService.FriendItem> friends =
            new ArrayList<>();

    private String currentQuery = "";

    private boolean actionPending = false;


    public FriendAdapter(
            Context context,
            boolean ownList,
            OnRemoveFriendListener removeListener) {

        this.context = context;
        this.ownList = ownList;
        this.removeListener = removeListener;
    }


    // Cập nhật dữ liệu từ Backend
    public void setItems(List<ApiService.FriendItem> items) {

        allFriends.clear();

        if (items != null) {
            allFriends.addAll(items);
        }

        filter(currentQuery);
    }


    // Chuẩn hóa chữ hoa, chữ thường và dấu tiếng Việt
    private String normalize(String value) {

        if (value == null) {
            return "";
        }

        return Normalizer.normalize(
                        value,
                        Normalizer.Form.NFD
                )
                .replaceAll("\\p{M}+", "")
                .replace("đ", "d")
                .replace("Đ", "D")
                .toLowerCase(Locale.ROOT)
                .trim();
    }


    // Tìm kiếm bạn bè
    public void filter(String query) {

        currentQuery = query == null ? "" : query;

        String keyword = normalize(currentQuery);

        if (keyword.startsWith("@")) {
            keyword = keyword.substring(1);
        }

        friends.clear();

        for (ApiService.FriendItem friend : allFriends) {

            String fullName = normalize(friend.full_name);
            String username = normalize(friend.username);

            if (keyword.isEmpty()
                    || fullName.contains(keyword)
                    || username.contains(keyword)) {

                friends.add(friend);
            }
        }

        notifyDataSetChanged();
    }


    // Tổng số bạn bè trước khi tìm kiếm
    public int getTotalCount() {
        return allFriends.size();
    }


    // Khóa menu khi đang xử lý hủy kết bạn
    public void setActionPending(boolean pending) {

        actionPending = pending;

        notifyDataSetChanged();
    }


    // Xóa khỏi danh sách sau khi Backend xác nhận
    public void removeFriendById(int friendId) {

        for (int i = allFriends.size() - 1; i >= 0; i--) {

            if (allFriends.get(i).id == friendId) {
                allFriends.remove(i);
            }
        }

        filter(currentQuery);
    }


    @NonNull
    @Override
    public FriendViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_friend,
                        parent,
                        false
                );

        return new FriendViewHolder(view);
    }


    @Override
    public void onBindViewHolder(
            @NonNull FriendViewHolder holder,
            int position) {

        ApiService.FriendItem friend = friends.get(position);

        // Họ tên
        holder.name.setText(
                ProfileActivitySupport.valueOrFallback(
                        friend.full_name,
                        friend.username
                )
        );

        // Username
        holder.username.setText(
                friend.username == null
                        ? ""
                        : "@" + friend.username
        );

        // Avatar
        ProfileImageLoader.load(
                holder.avatar,
                friend.avatar_url
        );

        // Mở trang cá nhân
        View.OnClickListener openProfile = v -> {

            int adapterPosition =
                    holder.getBindingAdapterPosition();

            if (adapterPosition == RecyclerView.NO_POSITION) {
                return;
            }

            ApiService.FriendItem selectedFriend =
                    friends.get(adapterPosition);

            if (selectedFriend.id <= 0) {
                return;
            }

            Intent intent =
                    Frame25MyProfileActivity.createIntent(
                            context,
                            selectedFriend.id
                    );

            context.startActivity(intent);
        };

        holder.avatar.setOnClickListener(openProfile);
        holder.name.setOnClickListener(openProfile);
        holder.username.setOnClickListener(openProfile);
        holder.itemView.setOnClickListener(openProfile);

        // Phân quyền hiển thị menu
        holder.more.setVisibility(
                ownList ? View.VISIBLE : View.GONE
        );

        holder.arrow.setVisibility(
                ownList ? View.GONE : View.VISIBLE
        );

        holder.more.setEnabled(!actionPending);

        holder.more.setAlpha(
                actionPending ? 0.5f : 1.0f
        );

        holder.more.setOnClickListener(v -> {

            if (!ownList || actionPending) {
                return;
            }

            int adapterPosition =
                    holder.getBindingAdapterPosition();

            if (adapterPosition == RecyclerView.NO_POSITION) {
                return;
            }

            showFriendMenu(
                    holder.more,
                    friends.get(adapterPosition)
            );
        });
    }


    // Menu dấu ba chấm
    private void showFriendMenu(
            View anchor,
            ApiService.FriendItem friend) {

        PopupMenu popup = new PopupMenu(context, anchor);

        popup.getMenu().add("Hủy kết bạn");

        popup.setOnMenuItemClickListener(item -> {

            if (ownList
                    && !actionPending
                    && removeListener != null) {

                removeListener.onRemoveFriend(friend);
            }

            return true;
        });

        popup.show();
    }


    @Override
    public int getItemCount() {
        return friends.size();
    }


    static class FriendViewHolder
            extends RecyclerView.ViewHolder {

        ImageView avatar;
        TextView name;
        TextView username;
        TextView more;
        TextView arrow;

        public FriendViewHolder(@NonNull View itemView) {

            super(itemView);

            avatar = itemView.findViewById(
                    R.id.imgFriendAvatar
            );

            name = itemView.findViewById(
                    R.id.tvFriendName
            );

            username = itemView.findViewById(
                    R.id.tvFriendUsername
            );

            more = itemView.findViewById(
                    R.id.btnFriendMore
            );

            arrow = itemView.findViewById(
                    R.id.imgFriendArrow
            );
        }
    }
}
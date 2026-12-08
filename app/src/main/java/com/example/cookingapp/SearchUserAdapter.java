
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

public class SearchUserAdapter
        extends RecyclerView.Adapter<SearchUserAdapter.UserViewHolder> {

    private final List<ApiService.SearchUserItem> items =
            new ArrayList<>();

    public void setItems(
            List<ApiService.SearchUserItem> data,
            boolean append
    ) {
        if (!append) {
            items.clear();
        }

        if (data != null) {
            items.addAll(data);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_search_user,
                        parent,
                        false
                );

        return new UserViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull UserViewHolder holder,
            int position
    ) {
        ApiService.SearchUserItem user =
                items.get(position);

        holder.username.setText(
                user.username == null
                        ? ""
                        : "@" + user.username
        );

        holder.fullName.setText(
                user.full_name == null
                        ? ""
                        : user.full_name
        );

        Glide.with(holder.itemView)
                .load(ApiClient.resolveUrl(user.avatar_url))
                .placeholder(R.drawable.ic_panda_avatar)
                .error(R.drawable.ic_panda_avatar)
                .circleCrop()
                .into(holder.avatar);

        holder.itemView.setOnClickListener(v -> {
            if (user.user_id <= 0) {
                return;
            }

            v.getContext().startActivity(
                    Frame25MyProfileActivity.createIntent(
                            v.getContext(),
                            user.user_id
                    )
            );
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class UserViewHolder
            extends RecyclerView.ViewHolder {

        ImageView avatar;
        TextView username;
        TextView fullName;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);

            avatar = itemView.findViewById(
                    R.id.imgSearchAvatar
            );

            username = itemView.findViewById(
                    R.id.tvSearchUsername
            );

            fullName = itemView.findViewById(
                    R.id.tvSearchFullName
            );
        }
    }
}

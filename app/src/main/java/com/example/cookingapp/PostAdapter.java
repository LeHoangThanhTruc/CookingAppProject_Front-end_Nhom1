package com.example.cookingapp;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
//Màn hình chính
public class PostAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_REGULAR = 1;
    private static final int VIEW_TYPE_RECIPE = 2;
    private static final int VIEW_TYPE_SHARED = 3;

    private final Context context;
    private final List<Post> postList;
    private ActivityResultLauncher<Intent> postDetailLauncher;
    private final Set<Integer> pendingSavePosts = new HashSet<>();
    public interface OnPostSaveChangedListener {
        void onPostSaveChanged(int postId, boolean isSaved);
    }

    private OnPostSaveChangedListener postSaveChangedListener;

    public void setOnPostSaveChangedListener(
            OnPostSaveChangedListener listener
    ) {
        this.postSaveChangedListener = listener;
    }

    public PostAdapter(Context context, List<Post> postList) {
        this.context = context;
        this.postList = postList;
    }

    public PostAdapter(Context context, List<Post> postList, ActivityResultLauncher<Intent> postDetailLauncher) {
        this.context = context;
        this.postList = postList;
        this.postDetailLauncher = postDetailLauncher;
    }

    @Override
    public int getItemViewType(int position) {
        String postType = postList.get(position).getPostType();

        if ("RECIPE".equals(postType)) {
            return VIEW_TYPE_RECIPE;
        }

        if ("SHARED".equals(postType)) {
            return VIEW_TYPE_SHARED;
        }

        return VIEW_TYPE_REGULAR;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        LayoutInflater inflater =
                LayoutInflater.from(parent.getContext());

        if (viewType == VIEW_TYPE_RECIPE) {

            View view = inflater.inflate(
                    R.layout.item_post_recipe, parent, false);

            return new RecipeViewHolder(view);

        } else if (viewType == VIEW_TYPE_SHARED) {

            View view = inflater.inflate(
                    R.layout.item_post_shared, parent, false);

            return new SharedViewHolder(view);

        } else {

            View view = inflater.inflate(
                    R.layout.item_post, parent, false);

            return new RegularViewHolder(view);
        }
    }


    @Override
    public void onBindViewHolder(
            @NonNull RecyclerView.ViewHolder holder,
            int position
    ) {
        Post post = postList.get(position);

        if (holder instanceof RecipeViewHolder) {

            ((RecipeViewHolder) holder).bind(
                    post, context, postDetailLauncher);

        } else if (holder instanceof SharedViewHolder) {

            ((SharedViewHolder) holder).bind(
                    post, context, postDetailLauncher);

        } else if (holder instanceof RegularViewHolder) {

            ((RegularViewHolder) holder).bind(
                    post, context, postDetailLauncher);
        }

        bindSaveAction(holder, post);
    }

    @Override
    public void onBindViewHolder(
            @NonNull RecyclerView.ViewHolder holder,
            int position,
            @NonNull List<Object> payloads
    ) {
        if (payloads.size() == 1
                && payloads.contains("SAVE_STATE")) {

            Post post = postList.get(position);

            bindSaveAction(holder, post);

            return;
        }

        super.onBindViewHolder(holder, position, payloads);
    }



    @Override
    public int getItemCount() {
        return postList != null ? postList.size() : 0;
    }

    public void updateCommentCount(int postId, int newCommentCount) {
        if (postList != null) {
            for (int i = 0; i < postList.size(); i++) {
                Post post = postList.get(i);
                if (post.getPostId() == postId) {
                    post.setCommentCount(newCommentCount);
                    notifyItemChanged(i);
                    break;
                }
            }
        }
    }

    public void updatePostStats(int postId, int newCommentCount, int newLikeCount, boolean isLiked) {
        if (postList != null) {
            for (int i = 0; i < postList.size(); i++) {
                Post p = postList.get(i);
                if (p.getPostId() == postId) {
                    if (newCommentCount != -1) p.setCommentCount(newCommentCount);
                    if (newLikeCount != -1) p.setLikeCount(newLikeCount);
                    p.setLiked(isLiked);
                    notifyItemChanged(i);
                    break;
                }
            }
        }
    }

    // ================= XỬ LÝ SAVE / UNSAVE =================

    private void updateSaveUI(
            View btnSave,
            ImageView imgSave,
            Post post
    ) {
        imgSave.setImageResource(
                post.isSaved()
                        ? R.drawable.save_icon_filled
                        : R.drawable.save_icon
        );

        btnSave.setContentDescription(
                post.isSaved()
                        ? "Bỏ lưu bài viết"
                        : "Lưu bài viết"
        );

        btnSave.setEnabled(
                !pendingSavePosts.contains(post.getPostId())
        );
    }

    private void bindSaveAction(
            RecyclerView.ViewHolder holder,
            Post post
    ) {
        View btnSave = holder.itemView.findViewById(R.id.btnSave);

        ImageView imgSave =
                holder.itemView.findViewById(R.id.imgSave);

        if (btnSave == null || imgSave == null) {
            return;
        }

        updateSaveUI(btnSave, imgSave, post);

        btnSave.setOnClickListener(v -> {

            int position = holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION
                    || position >= postList.size()) {
                return;
            }

            Post currentPost = postList.get(position);

            int postId = currentPost.getPostId();

            if (pendingSavePosts.contains(postId)) {
                return;
            }

            boolean targetSaved = !currentPost.isSaved();

            pendingSavePosts.add(postId);

            btnSave.setEnabled(false);

            ApiService apiService =
                    ApiClient.getAuthenticatedClient(context)
                            .create(ApiService.class);

            Call<Void> call = targetSaved
                    ? apiService.savePost(postId)
                    : apiService.unsavePost(postId);

            call.enqueue(new Callback<Void>() {

                @Override
                public void onResponse(
                        Call<Void> call,
                        Response<Void> response
                ) {
                    pendingSavePosts.remove(postId);

                    if (response.isSuccessful()) {

                        currentPost.setSaved(targetSaved);

                        updatePostSavedState(postId, targetSaved);
                        if (postSaveChangedListener != null) {
                            postSaveChangedListener.onPostSaveChanged(
                                    postId,
                                    targetSaved
                            );
                        }

                        Toast.makeText(
                                context,
                                targetSaved
                                        ? "Đã lưu bài viết"
                                        : "Đã bỏ lưu bài viết",
                                Toast.LENGTH_SHORT
                        ).show();

                    } else {

                        refreshSaveButton(postId);

                        Toast.makeText(
                                context,
                                "Không thể thực hiện thao tác lưu bài viết",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }

                @Override
                public void onFailure(
                        Call<Void> call,
                        Throwable t
                ) {
                    pendingSavePosts.remove(postId);

                    refreshSaveButton(postId);

                    Toast.makeText(
                            context,
                            "Lỗi kết nối máy chủ",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        });
    }

    public void updatePostSavedState(
            int postId,
            boolean isSaved
    ) {
        for (int i = 0; i < postList.size(); i++) {

            Post post = postList.get(i);

            boolean changed = false;

            if (post.getPostId() == postId) {
                post.setSaved(isSaved);
                changed = true;
            }

            Post originalPost = post.getOriginalPost();

            if (originalPost != null
                    && originalPost.getPostId() == postId) {

                originalPost.setSaved(isSaved);
                changed = true;
            }

            if (changed) {
                notifyItemChanged(i, "SAVE_STATE");
            }
        }
    }

    private void refreshSaveButton(int postId) {

        for (int i = 0; i < postList.size(); i++) {

            if (postList.get(i).getPostId() == postId) {
                notifyItemChanged(i, "SAVE_STATE");
            }
        }
    }

    // ================= MỞ TRANG CÁ NHÂN =================

    private static void bindAuthorClick(
            Context context,
            Post.Author author,
            View avatar,
            View authorName
    ) {
        View.OnClickListener listener = null;

        if (author != null && author.getUserId() > 0) {

            int userId = author.getUserId();

            listener = v -> {
                Intent intent =
                        Frame25MyProfileActivity.createIntent(
                                context,
                                userId
                        );

                context.startActivity(intent);
            };
        }

        if (avatar != null) {
            avatar.setOnClickListener(listener);
            avatar.setClickable(listener != null);
        }

        if (authorName != null) {
            authorName.setOnClickListener(listener);
            authorName.setClickable(listener != null);
        }
    }
    public static String getTimeAgo(String createdAtStr) {
        if (createdAtStr == null || createdAtStr.isEmpty()) return "";
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        try {
            Date postDate = sdf.parse(createdAtStr);
            if (postDate == null) return createdAtStr;
            long timeInMillis = postDate.getTime();
            long now = System.currentTimeMillis();
            long diff = (now - timeInMillis) / 1000;

            if (diff < 60) return "Vừa xong";
            if (diff < 3600) return (diff / 60) + " phút trước";
            if (diff < 86400) return (diff / 3600) + " giờ trước";
            if (diff < 2592000) return (diff / 86400) + " ngày trước";
            return (diff / 2592000) + " tháng trước";
        } catch (Exception e) {
            return createdAtStr;
        }
    }

// ================= ViewHolder Bài chia sẻ =================

    static class SharedViewHolder extends RecyclerView.ViewHolder {

        private Post boundPost;

        // Thông tin người chia sẻ
        TextView tvAuthor, tvTimeAgo, tvCaption, btnToggleCaption;
        ImageView imgAvatar, imgPrivacy;

        // Thanh tương tác
        TextView tvLikes, tvCommentCount, tvShareCount;
        ImageView imgLike, imgSave;
        LinearLayout btnLike, btnComment, btnShare, btnSave;

        // Thông tin bài viết gốc
        LinearLayout containerOriginalPost;
        TextView tvOriginalUnavailable;
        ImageView imgOriginalAvatar, imgOriginalPrivacy;

        TextView tvOriginalAuthorName;
        TextView tvOriginalTimeAgo;
        TextView tvOriginalCaption;

        // Media bài viết gốc
        FrameLayout containerOriginalMedia;
        GridLayout gridOriginalMedia;
        ImageView[] originalImages;
        RelativeLayout layoutOriginalMediaOverlay;
        TextView tvOriginalMoreMediaCount;

        LinearLayout layoutOriginalAttachment;
        TextView tvOriginalAttachmentUrl;

        // Thông tin công thức
        TextView tvOriginalRecipeTitle;
        ImageView imgOriginalRecipeCover;
        LinearLayout layoutOriginalRecipeInfo;

        TextView tvOriginalServings;
        TextView tvOriginalCookingTime;
        TextView tvOriginalDifficulty;

        public SharedViewHolder(@NonNull View itemView) {
            super(itemView);

            // Header người chia sẻ
            tvAuthor = itemView.findViewById(R.id.tvAuthorName);
            tvTimeAgo = itemView.findViewById(R.id.tvTimeAgo);
            tvCaption = itemView.findViewById(R.id.tvCaption);
            btnToggleCaption = itemView.findViewById(R.id.btnToggleCaption);

            imgAvatar = itemView.findViewById(R.id.imgAvatar);
            imgPrivacy = itemView.findViewById(R.id.imgPrivacy);

            // Thanh tương tác
            tvLikes = itemView.findViewById(R.id.tvLikeCount);
            tvCommentCount = itemView.findViewById(R.id.tvCommentCount);
            tvShareCount = itemView.findViewById(R.id.tvShareCount);

            imgLike = itemView.findViewById(R.id.imgLike);
            imgSave = itemView.findViewById(R.id.imgSave);

            btnLike = itemView.findViewById(R.id.btnLike);
            btnComment = itemView.findViewById(R.id.btnComment);
            btnShare = itemView.findViewById(R.id.btnShare);
            btnSave = itemView.findViewById(R.id.btnSave);

            // Header bài viết gốc
            containerOriginalPost =
                    itemView.findViewById(R.id.containerOriginalPost);

            tvOriginalUnavailable =
                    itemView.findViewById(R.id.tvOriginalUnavailable);

            imgOriginalAvatar =
                    itemView.findViewById(R.id.imgOriginalAvatar);

            imgOriginalPrivacy =
                    itemView.findViewById(R.id.imgOriginalPrivacy);

            tvOriginalAuthorName =
                    itemView.findViewById(R.id.tvOriginalAuthorName);

            tvOriginalTimeAgo =
                    itemView.findViewById(R.id.tvOriginalTimeAgo);

            tvOriginalCaption =
                    itemView.findViewById(R.id.tvOriginalCaption);

            // Media bài viết gốc
            containerOriginalMedia =
                    itemView.findViewById(R.id.containerOriginalMedia);

            gridOriginalMedia =
                    itemView.findViewById(R.id.gridOriginalMedia);

            originalImages = new ImageView[]{
                    itemView.findViewById(R.id.imgOriginalMedia1),
                    itemView.findViewById(R.id.imgOriginalMedia2),
                    itemView.findViewById(R.id.imgOriginalMedia3),
                    itemView.findViewById(R.id.imgOriginalMedia4)
            };

            layoutOriginalMediaOverlay =
                    itemView.findViewById(R.id.layoutOriginalMediaOverlay);

            tvOriginalMoreMediaCount =
                    itemView.findViewById(R.id.tvOriginalMoreMediaCount);

            layoutOriginalAttachment =
                    itemView.findViewById(R.id.layoutOriginalAttachment);

            tvOriginalAttachmentUrl =
                    itemView.findViewById(R.id.tvOriginalAttachmentUrl);

            // Thông tin bài công thức
            tvOriginalRecipeTitle =
                    itemView.findViewById(R.id.tvOriginalRecipeTitle);

            imgOriginalRecipeCover =
                    itemView.findViewById(R.id.imgOriginalRecipeCover);

            layoutOriginalRecipeInfo =
                    itemView.findViewById(R.id.layoutOriginalRecipeInfo);

            tvOriginalServings =
                    itemView.findViewById(R.id.tvOriginalServings);

            tvOriginalCookingTime =
                    itemView.findViewById(R.id.tvOriginalCookingTime);

            tvOriginalDifficulty =
                    itemView.findViewById(R.id.tvOriginalDifficulty);
        }

        // ================= BIND DỮ LIỆU =================

        public void bind(
                Post post,
                Context context,
                ActivityResultLauncher<Intent> launcher) {

            boundPost = post;

            bindSharedHeader(post, context);
            bindSharedCaption(post);
            bindOriginalPost(post.getOriginalPost(), context, launcher);
            bindActions(post, context);
        }

        // ================= HEADER NGƯỜI CHIA SẺ =================

        private void bindSharedHeader(Post post, Context context) {

            Post.Author author = post.getAuthor();

            tvAuthor.setText(
                    author != null ? author.getFullName() : ""
            );

            Glide.with(context)
                    .load(author != null
                            ? ApiClient.resolveUrl(author.getAvatarUrl())
                            : null)
                    .placeholder(R.drawable.bxs_user)
                    .error(R.drawable.bxs_user)
                    .into(imgAvatar);

            tvTimeAgo.setText(getTimeAgo(post.getCreatedAt()));

            bindPrivacyIcon(imgPrivacy, post.getPrivacy());
            bindAuthorClick(
                    context,
                    author,
                    imgAvatar,
                    tvAuthor
            );
        }

        // ================= CAPTION NGƯỜI CHIA SẺ =================

        private void bindSharedCaption(Post post) {

            String caption = post.getCaption();

            tvCaption.setMaxLines(3);
            tvCaption.setEllipsize(android.text.TextUtils.TruncateAt.END);

            btnToggleCaption.setVisibility(View.GONE);
            btnToggleCaption.setText("Xem thêm");

            if (caption == null || caption.trim().isEmpty()) {
                tvCaption.setText("");
                tvCaption.setVisibility(View.GONE);
                return;
            }

            tvCaption.setVisibility(View.VISIBLE);
            tvCaption.setText(caption);

            tvCaption.post(() -> {

                if (boundPost != post) return;

                android.text.Layout layout = tvCaption.getLayout();

                if (layout != null && layout.getLineCount() > 0) {

                    int lastLine = layout.getLineCount() - 1;

                    btnToggleCaption.setVisibility(
                            layout.getEllipsisCount(lastLine) > 0
                                    ? View.VISIBLE
                                    : View.GONE
                    );
                }
            });

            btnToggleCaption.setOnClickListener(v -> {

                if (tvCaption.getMaxLines() == 3) {

                    tvCaption.setMaxLines(Integer.MAX_VALUE);
                    tvCaption.setEllipsize(null);
                    btnToggleCaption.setText("Thu gọn");

                } else {

                    tvCaption.setMaxLines(3);
                    tvCaption.setEllipsize(
                            android.text.TextUtils.TruncateAt.END);

                    btnToggleCaption.setText("Xem thêm");
                }
            });
        }

        // ================= ICON QUYỀN XEM =================

        private void bindPrivacyIcon(ImageView image, String privacy) {

            if (image == null) {
                return;
            }

            image.setVisibility(View.VISIBLE);

            if ("ONLY_ME".equals(privacy)) {

                image.setImageResource(R.drawable.ic_lock);

            } else if ("FRIENDS".equals(privacy)) {

                image.setImageResource(R.drawable.friends);

            } else if ("PUBLIC".equals(privacy)) {

                image.setImageResource(R.drawable.public_globe);

            } else {

                image.setImageDrawable(null);
                image.setVisibility(View.GONE);
            }
        }

        // ================= BÀI VIẾT GỐC =================

        private void bindOriginalPost(
                Post original,
                Context context,
                ActivityResultLauncher<Intent> launcher) {

            resetOriginalViews();
            bindAuthorClick(
                    context,
                    original != null ? original.getAuthor() : null,
                    imgOriginalAvatar,
                    tvOriginalAuthorName
            );

            if (original == null) {

                containerOriginalPost.setVisibility(View.GONE);
                tvOriginalUnavailable.setVisibility(View.VISIBLE);
                containerOriginalPost.setOnClickListener(null);

                return;
            }

            containerOriginalPost.setVisibility(View.VISIBLE);
            tvOriginalUnavailable.setVisibility(View.GONE);

            Post.Author author = original.getAuthor();

            tvOriginalAuthorName.setText(
                    author != null ? author.getFullName() : ""
            );

            Glide.with(context)
                    .load(author != null
                            ? ApiClient.resolveUrl(author.getAvatarUrl())
                            : null)
                    .placeholder(R.drawable.bxs_user)
                    .error(R.drawable.bxs_user)
                    .into(imgOriginalAvatar);

            tvOriginalTimeAgo.setText(
                    getTimeAgo(original.getCreatedAt())
            );

            bindPrivacyIcon(
                    imgOriginalPrivacy,
                    original.getPrivacy()
            );

            String caption = original.getCaption();

            tvOriginalCaption.setText(caption);

            tvOriginalCaption.setVisibility(
                    caption != null && !caption.trim().isEmpty()
                            ? View.VISIBLE
                            : View.GONE
            );

            // Phân loại nội dung bài viết gốc
            if ("RECIPE".equals(original.getPostType())) {

                bindOriginalRecipe(original, context);

            } else {

                bindOriginalMedia(original, context);
            }

            // Nhấn vào toàn bộ khung để mở bài viết gốc
            containerOriginalPost.setOnClickListener(v ->
                    openOriginalPost(original, context, launcher)
            );
        }

        // ================= RESET VIEW =================

        private void resetOriginalViews() {

            tvOriginalRecipeTitle.setVisibility(View.GONE);
            tvOriginalCaption.setVisibility(View.GONE);

            containerOriginalMedia.setVisibility(View.GONE);
            gridOriginalMedia.setVisibility(View.GONE);

            imgOriginalRecipeCover.setVisibility(View.GONE);
            layoutOriginalRecipeInfo.setVisibility(View.GONE);

            layoutOriginalAttachment.setVisibility(View.GONE);
            layoutOriginalMediaOverlay.setVisibility(View.GONE);

            tvOriginalMoreMediaCount.setVisibility(View.GONE);

            for (ImageView image : originalImages) {

                Glide.with(image).clear(image);

                image.setImageDrawable(null);
                image.setForeground(null);
                image.setVisibility(View.GONE);
                image.setOnClickListener(null);
                image.setClickable(false);
            }

            Glide.with(imgOriginalRecipeCover)
                    .clear(imgOriginalRecipeCover);

            imgOriginalRecipeCover.setImageDrawable(null);
        }
        private void resetOriginalGrid() {

            // Khôi phục vị trí mặc định của 4 ô
            setGridCell(originalImages[0], 0, 0, 1, 1);
            setGridCell(originalImages[1], 0, 1, 1, 1);
            setGridCell(originalImages[2], 1, 0, 1, 1);

            setGridCell(
                    layoutOriginalMediaOverlay,
                    1, 1, 1, 1
            );

            // Ẩn toàn bộ media cũ
            for (ImageView image : originalImages) {
                Glide.with(image).clear(image);
                image.setImageDrawable(null);
                image.setVisibility(View.GONE);
            }

            layoutOriginalMediaOverlay.setVisibility(View.GONE);

            // Reset lớp phủ +N
            tvOriginalMoreMediaCount.setVisibility(View.GONE);
            tvOriginalMoreMediaCount.setText("");

            gridOriginalMedia.setVisibility(View.GONE);
            containerOriginalMedia.setVisibility(View.GONE);
            layoutOriginalAttachment.setVisibility(View.GONE);
        }
        // ================= MEDIA BÀI THƯỜNG =================


        private void bindOriginalMedia(Post original, Context context) {

            // Reset bố cục trước khi bind dữ liệu mới
            resetOriginalGrid();

            List<Post.Media> mediaList = original.getMediaList();

            if (mediaList == null || mediaList.isEmpty()) {
                return;
            }

            java.util.ArrayList<Post.Media> visualMedia =
                    new java.util.ArrayList<>();

            Post.Media attachment = null;

            for (Post.Media media : mediaList) {

                if (media == null) continue;

                String type = media.getMediaType();

                if ("IMAGE".equalsIgnoreCase(type)
                        || "VIDEO".equalsIgnoreCase(type)) {

                    visualMedia.add(media);

                } else if (attachment == null) {

                    attachment = media;
                }
            }

            // Trường hợp chỉ có file đính kèm
            if (visualMedia.isEmpty()) {

                if (attachment != null) {

                    containerOriginalMedia.setVisibility(View.VISIBLE);
                    layoutOriginalAttachment.setVisibility(View.VISIBLE);

                    tvOriginalAttachmentUrl.setText(
                            attachment.getUrl()
                    );
                }

                return;
            }

            int total = visualMedia.size();
            int visibleCount = Math.min(total, 4);

            // =========================================
            // BỐ TRÍ GRID TRƯỚC KHI HIỂN THỊ MEDIA
            // =========================================

            if (visibleCount == 1) {

                setGridCell(
                        originalImages[0],
                        0, 0, 2, 2
                );

            } else if (visibleCount == 2) {

                setGridCell(
                        originalImages[0],
                        0, 0, 2, 1
                );

                setGridCell(
                        originalImages[1],
                        0, 1, 2, 1
                );

            } else if (visibleCount == 3) {

                setGridCell(
                        originalImages[0],
                        0, 0, 2, 1
                );

                setGridCell(
                        originalImages[1],
                        0, 1, 1, 1
                );

                setGridCell(
                        originalImages[2],
                        1, 1, 1, 1
                );

            } else {

                setGridCell(
                        originalImages[0],
                        0, 0, 1, 1
                );

                setGridCell(
                        originalImages[1],
                        0, 1, 1, 1
                );

                setGridCell(
                        originalImages[2],
                        1, 0, 1, 1
                );

                setGridCell(
                        layoutOriginalMediaOverlay,
                        1, 1, 1, 1
                );
            }

            // =========================================
            // TẢI VÀ HIỂN THỊ MEDIA
            // =========================================

            for (int i = 0; i < visibleCount; i++) {

                ImageView image = originalImages[i];
                Post.Media media = visualMedia.get(i);

                Glide.with(context)
                        .load(ApiClient.resolveUrl(media.getUrl()))
                        .centerCrop()
                        .placeholder(R.drawable.bg_figma_card)
                        .error(R.drawable.bg_figma_card)
                        .into(image);

                image.setVisibility(View.VISIBLE);

                if (i == 3) {

                    layoutOriginalMediaOverlay.setVisibility(
                            View.VISIBLE
                    );
                }
            }

            // Hiển thị số lượng media còn lại
            if (total > 4) {

                tvOriginalMoreMediaCount.setText(
                        "+" + (total - 4)
                );

                tvOriginalMoreMediaCount.setVisibility(
                        View.VISIBLE
                );
            }

            // Chỉ hiển thị Grid sau khi bố trí hoàn tất
            gridOriginalMedia.setVisibility(View.VISIBLE);
            containerOriginalMedia.setVisibility(View.VISIBLE);
        }


        // ================= BỐ TRÍ GRID MEDIA =================

        private void setGridCell(
                View view,
                int row,
                int column,
                int rowSpan,
                int columnSpan) {

            GridLayout.LayoutParams params =
                    new GridLayout.LayoutParams();

            params.width = 0;
            params.height = 0;

            params.rowSpec = GridLayout.spec(
                    row, rowSpan, GridLayout.FILL, 1f
            );

            params.columnSpec = GridLayout.spec(
                    column, columnSpan, GridLayout.FILL, 1f
            );

            params.setMargins(1, 1, 1, 1);

            view.setLayoutParams(params);
        }

        // ================= BÀI CÔNG THỨC GỐC =================

        private void bindOriginalRecipe(Post original, Context context) {

            Post.RecipeDetails recipe = original.getRecipeDetails();

            if (recipe == null) {

                bindOriginalMedia(original, context);
                return;
            }

            tvOriginalRecipeTitle.setVisibility(View.VISIBLE);
            tvOriginalRecipeTitle.setText(recipe.getTitle());

            String coverUrl = recipe.getCoverImageUrl();

            if (coverUrl != null && !coverUrl.trim().isEmpty()) {

                containerOriginalMedia.setVisibility(View.VISIBLE);
                imgOriginalRecipeCover.setVisibility(View.VISIBLE);

                Glide.with(context)
                        .load(ApiClient.resolveUrl(coverUrl))
                        .centerCrop()
                        .placeholder(R.drawable.bg_figma_card)
                        .error(R.drawable.bg_figma_card)
                        .into(imgOriginalRecipeCover);
            }

            layoutOriginalRecipeInfo.setVisibility(View.VISIBLE);

            int servings = recipe.getServings();
            int servingsTo = recipe.getServingsTo();

            if (servingsTo > servings) {

                tvOriginalServings.setText(
                        servings + "-" + servingsTo + " người"
                );

            } else {

                tvOriginalServings.setText(
                        servings + " người"
                );
            }

            String timeUnit = recipe.getCookingTimeUnit();

            if (timeUnit == null || timeUnit.isEmpty()) {
                timeUnit = "phút";
            }

            tvOriginalCookingTime.setText(
                    recipe.getCookingTime() + " " + timeUnit
            );

            tvOriginalDifficulty.setText(
                    recipe.getDifficulty()
            );
        }

        // ================= MỞ BÀI VIẾT GỐC =================

        private void openOriginalPost(
                Post original,
                Context context,
                ActivityResultLauncher<Intent> launcher) {

            if (original == null || original.getPostId() <= 0) {

                Toast.makeText(
                        context,
                        "Không tìm thấy bài viết gốc",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            try {

                Intent intent = new Intent(
                        context,
                        PostDetailActivity.class
                );

                intent.putExtra("POST_DATA", original);

                if (launcher != null) {

                    launcher.launch(intent);

                } else {

                    context.startActivity(intent);
                }

            } catch (Exception e) {

                Toast.makeText(
                        context,
                        "Không thể mở bài viết gốc",
                        Toast.LENGTH_SHORT
                ).show();
            }
        }

        // ================= THANH TƯƠNG TÁC =================

        private void bindActions(Post post, Context context) {

            updateLikeUI(post);

            tvCommentCount.setText(
                    String.valueOf(post.getCommentCount())
            );

            tvShareCount.setText(
                    String.valueOf(post.getShareCount())
            );

            btnLike.setEnabled(true);

            // LIKE
            btnLike.setOnClickListener(v -> {

                btnLike.setEnabled(false);

                ApiService apiService =
                        ApiClient.getAuthenticatedClient(context)
                                .create(ApiService.class);

                apiService.toggleLike(post.getPostId(), 1)
                        .enqueue(new Callback<Void>() {

                            @Override
                            public void onResponse(
                                    Call<Void> call,
                                    Response<Void> response) {

                                if (response.isSuccessful()) {

                                    boolean liked = !post.isLiked();

                                    post.setLiked(liked);

                                    post.setLikeCount(
                                            Math.max(
                                                    0,
                                                    post.getLikeCount()
                                                            + (liked ? 1 : -1)
                                            )
                                    );

                                } else {

                                    Toast.makeText(
                                            context,
                                            "Không thể thả tim bài viết",
                                            Toast.LENGTH_SHORT
                                    ).show();
                                }

                                if (boundPost == post) {

                                    btnLike.setEnabled(true);
                                    updateLikeUI(post);
                                }
                            }

                            @Override
                            public void onFailure(
                                    Call<Void> call,
                                    Throwable t) {

                                if (boundPost == post) {
                                    btnLike.setEnabled(true);
                                }

                                Toast.makeText(
                                        context,
                                        "Không kết nối được máy chủ",
                                        Toast.LENGTH_SHORT
                                ).show();
                            }
                        });
            });

            // COMMENT
            btnComment.setOnClickListener(v -> {

                if (context instanceof androidx.fragment.app.FragmentActivity) {

                    CommentBottomSheetDialogFragment sheet =
                            new CommentBottomSheetDialogFragment(
                                    post.getPostId()
                            );

                    sheet.show(
                            ((androidx.fragment.app.FragmentActivity) context)
                                    .getSupportFragmentManager(),
                            "CommentSheet"
                    );
                }
            });

            // SHARE
            btnShare.setOnClickListener(v -> {

                if (context instanceof androidx.fragment.app.FragmentActivity) {

                    ShareBottomSheetDialogFragment sheet =
                            new ShareBottomSheetDialogFragment(
                                    post.getPostId()
                            );

                    sheet.show(
                            ((androidx.fragment.app.FragmentActivity) context)
                                    .getSupportFragmentManager(),
                            "ShareSheet"
                    );
                }
            });
        }

        // ================= CẬP NHẬT GIAO DIỆN LIKE =================

        private void updateLikeUI(Post post) {

            tvLikes.setText(
                    String.valueOf(post.getLikeCount())
            );

            imgLike.clearColorFilter();

            imgLike.setImageResource(
                    post.isLiked()
                            ? R.drawable.heart_red
                            : R.drawable.heart
            );
        }
    }

    // ================= 1. ViewHolder Bài đăng thường (Regular) =================
    static class RegularViewHolder extends RecyclerView.ViewHolder {
        TextView tvAuthor, tvCaption, tvLikes, tvTimeAgo, tvShareCount, tvCommentCount, btnToggleCaption;
        ImageView imgAvatar, imgPrivacy, imgLike, imgSave;
        LinearLayout btnLike, btnComment, btnShare, btnSave;

        FrameLayout containerMedia;
        GridLayout gridMedia;
        ImageView imgMedia1, imgMedia2, imgMedia3, imgMedia4;
        RelativeLayout layoutMediaOverlay;
        TextView tvMoreMediaCount;
        LinearLayout layoutAttachmentFile;
        TextView tvAttachmentUrl;

        public RegularViewHolder(@NonNull View itemView) {
            super(itemView);
            imgAvatar = itemView.findViewById(R.id.imgAvatar);
            tvAuthor = itemView.findViewById(R.id.tvAuthorName);
            tvCaption = itemView.findViewById(R.id.tvCaption);
            btnToggleCaption = itemView.findViewById(R.id.btnToggleCaption);
            tvLikes = itemView.findViewById(R.id.tvLikeCount);
            tvTimeAgo = itemView.findViewById(R.id.tvTimeAgo);
            imgPrivacy = itemView.findViewById(R.id.imgPrivacy);

            containerMedia = itemView.findViewById(R.id.containerMedia);

            gridMedia = itemView.findViewById(R.id.gridMedia);
            imgMedia1 = itemView.findViewById(R.id.imgMedia1);
            imgMedia2 = itemView.findViewById(R.id.imgMedia2);
            imgMedia3 = itemView.findViewById(R.id.imgMedia3);
            imgMedia4 = itemView.findViewById(R.id.imgMedia4);
            layoutMediaOverlay = itemView.findViewById(R.id.layoutMediaOverlay);
            tvMoreMediaCount = itemView.findViewById(R.id.tvMoreMediaCount);

            btnLike = itemView.findViewById(R.id.btnLike);
            imgLike = itemView.findViewById(R.id.imgLike);

            btnComment = itemView.findViewById(R.id.btnComment);
            tvCommentCount = itemView.findViewById(R.id.tvCommentCount);

            btnShare = itemView.findViewById(R.id.btnShare);
            tvShareCount = itemView.findViewById(R.id.tvShareCount);

            btnSave = itemView.findViewById(R.id.btnSave);
            imgSave = itemView.findViewById(R.id.imgSave);

            layoutAttachmentFile = itemView.findViewById(R.id.layoutAttachmentFile);
            tvAttachmentUrl = itemView.findViewById(R.id.tvAttachmentUrl);
        }

        private void setupMedia(Post post, Context context, ActivityResultLauncher<Intent> launcher) {
            boolean hasCaption = post.getCaption() != null && !post.getCaption().trim().isEmpty();
            boolean hasMedia = post.getMediaList() != null && !post.getMediaList().isEmpty();

            if (hasCaption) {
                if (tvCaption != null) {
                    tvCaption.setVisibility(View.VISIBLE);
                    tvCaption.setText(post.getCaption());
                }
            } else {
                if (tvCaption != null) tvCaption.setVisibility(View.GONE);
            }

            if (containerMedia != null) {
                containerMedia.setVisibility(hasMedia ? View.VISIBLE : View.GONE);
            }

            if (hasMedia) {
                List<Post.Media> mediaList = post.getMediaList();
                Post.Media firstMedia = mediaList.get(0);
                String mediaType = firstMedia.getMediaType() != null ? firstMedia.getMediaType().toUpperCase(java.util.Locale.ROOT) : "IMAGE";

                if (!mediaType.contains("IMAGE") && !mediaType.contains("VIDEO")) {
                    if (gridMedia != null) gridMedia.setVisibility(View.GONE);
                    if (layoutAttachmentFile != null && tvAttachmentUrl != null) {
                        layoutAttachmentFile.setVisibility(View.VISIBLE);
                        tvAttachmentUrl.setText(firstMedia.getUrl());
                        layoutAttachmentFile.setOnClickListener(v -> handleMediaClick(context, firstMedia, post, launcher));
                    }
                    return;
                }
                if (gridMedia != null) gridMedia.setVisibility(View.VISIBLE);
                if (layoutAttachmentFile != null) layoutAttachmentFile.setVisibility(View.GONE);

                resetMediaViews();
                int total = mediaList.size();

                // Điều chỉnh bố cục theo số lượng media
                configureMediaGrid(total);

                if (total == 1) {
                    bindMediaItem(context, mediaList.get(0), imgMedia1, post, launcher);
                } else if (total == 2) {
                    bindMediaItem(context, mediaList.get(0), imgMedia1, post, launcher);
                    bindMediaItem(context, mediaList.get(1), imgMedia2, post, launcher);
                } else if (total == 3) {
                    bindMediaItem(context, mediaList.get(0), imgMedia1, post, launcher);
                    bindMediaItem(context, mediaList.get(1), imgMedia2, post, launcher);
                    bindMediaItem(context, mediaList.get(2), imgMedia3, post, launcher);
                } else if (total >= 4) {
                    bindMediaItem(context, mediaList.get(0), imgMedia1, post, launcher);
                    bindMediaItem(context, mediaList.get(1), imgMedia2, post, launcher);
                    bindMediaItem(context, mediaList.get(2), imgMedia3, post, launcher);
                    bindMediaItem(context, mediaList.get(3), imgMedia4, post, launcher);

                    if (layoutMediaOverlay != null) layoutMediaOverlay.setVisibility(View.VISIBLE);
                    if (total > 4 && tvMoreMediaCount != null) {
                        tvMoreMediaCount.setVisibility(View.VISIBLE);
                        UiText.set(tvMoreMediaCount, R.string.ui_1_s_2, (total - 3));
                    }
                    if (layoutMediaOverlay != null) {
                        layoutMediaOverlay.setOnClickListener(v -> handleMediaClick(context, mediaList.get(3), post, launcher));
                    }
                }
            } else {
                if (gridMedia != null) gridMedia.setVisibility(View.GONE);
            }
        }

        private void bindMediaItem(Context context, Post.Media media, ImageView imageView, Post post, ActivityResultLauncher<Intent> launcher) {
            if (imageView == null) return;
            imageView.setVisibility(View.VISIBLE);

            Glide.with(context)
                    .load(ApiClient.resolveUrl(media.getUrl()))
                    .placeholder(R.drawable.public_globe)
                    .into(imageView);

            String type = media.getMediaType() != null ? media.getMediaType().toUpperCase(java.util.Locale.ROOT) : "";
            if (type.contains("VIDEO") || media.getUrl().toLowerCase(java.util.Locale.ROOT).endsWith(".mp4")) {
                android.graphics.drawable.Drawable playIcon = androidx.core.content.ContextCompat.getDrawable(context, android.R.drawable.ic_media_play);
                if (playIcon != null) {
                    android.graphics.drawable.LayerDrawable layerDrawable = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{playIcon});
                    int sizeInPx = (int) (48 * context.getResources().getDisplayMetrics().density);
                    layerDrawable.setLayerSize(0, sizeInPx, sizeInPx);
                    layerDrawable.setLayerGravity(0, android.view.Gravity.CENTER);
                    imageView.setForeground(layerDrawable);
                }
            } else {
                imageView.setForeground(null);
            }

            imageView.setOnClickListener(v -> handleMediaClick(context, media, post, launcher));
        }

        private void handleMediaClick(Context context, Post.Media media, Post post, ActivityResultLauncher<Intent> launcher) {
            if (context == null || media == null || media.getUrl() == null) return;

            String url = ApiClient.resolveUrl(media.getUrl());

            if (url == null || url.isEmpty()) return;
            String type = media.getMediaType() != null ? media.getMediaType().toUpperCase(java.util.Locale.ROOT) : "";

            if (type.contains("VIDEO") || url.toLowerCase(java.util.Locale.ROOT).endsWith(".mp4") || url.contains("xlsx")) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(Uri.parse(url), url.toLowerCase(java.util.Locale.ROOT).endsWith(".mp4") ? "video/*" : "*/*");
                    context.startActivity(intent);
                } catch (Exception e) {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    context.startActivity(browserIntent);
                }
            } else {
                try {
                    Intent intent = new Intent(context, PostDetailActivity.class);
                    intent.putExtra("POST_DATA", post);
                    if (launcher != null) {
                        launcher.launch(intent);
                    } else {
                        context.startActivity(intent);
                    }
                } catch (Exception e) {
                    Toast.makeText(context, "Không thể mở chi tiết bài viết", Toast.LENGTH_SHORT).show();
                }
            }
        }
        // Điều chỉnh vị trí và kích thước của từng ô media
        private void setMediaGridCell(
                View view,
                int row,
                int column,
                int rowSpan,
                int columnSpan
        ) {
            if (view == null) return;

            GridLayout.LayoutParams params =
                    (GridLayout.LayoutParams) view.getLayoutParams();

            params.width = 0;
            params.height = 0;

            params.rowSpec = GridLayout.spec(
                    row,
                    rowSpan,
                    GridLayout.FILL,
                    1f
            );

            params.columnSpec = GridLayout.spec(
                    column,
                    columnSpan,
                    GridLayout.FILL,
                    1f
            );

            view.setLayoutParams(params);
        }

        // Thiết lập bố cục theo số lượng ảnh/video
        private void configureMediaGrid(int total) {
            if (gridMedia == null) return;

            // Reset về bố cục mặc định 2x2
            setMediaGridCell(imgMedia1, 0, 0, 1, 1);
            setMediaGridCell(imgMedia2, 0, 1, 1, 1);
            setMediaGridCell(imgMedia3, 1, 0, 1, 1);
            setMediaGridCell(layoutMediaOverlay, 1, 1, 1, 1);

            if (total == 1) {

                // Một media chiếm toàn bộ GridLayout
                setMediaGridCell(imgMedia1, 0, 0, 2, 2);

            } else if (total == 2) {

                // Hai media nằm cạnh nhau
                setMediaGridCell(imgMedia1, 0, 0, 2, 1);
                setMediaGridCell(imgMedia2, 0, 1, 2, 1);

            } else if (total == 3) {

                // Media đầu tiên chiếm toàn bộ cột trái
                setMediaGridCell(imgMedia1, 0, 0, 2, 1);

                // Hai media còn lại nằm ở cột phải
                setMediaGridCell(imgMedia2, 0, 1, 1, 1);
                setMediaGridCell(imgMedia3, 1, 1, 1, 1);
            }

            gridMedia.requestLayout();
        }
        private void resetMediaViews() {
            if (imgMedia1 != null) imgMedia1.setVisibility(View.GONE);
            if (imgMedia2 != null) imgMedia2.setVisibility(View.GONE);
            if (imgMedia3 != null) imgMedia3.setVisibility(View.GONE);
            if (imgMedia4 != null) imgMedia4.setVisibility(View.GONE);

            if (layoutMediaOverlay != null) layoutMediaOverlay.setVisibility(View.GONE);
            if (tvMoreMediaCount != null) tvMoreMediaCount.setVisibility(View.GONE);
        }

        public void bind(Post post, Context context, ActivityResultLauncher<Intent> launcher) {
            if (post.getAuthor() != null) {
                if (tvAuthor != null) tvAuthor.setText(post.getAuthor().getFullName());
                if (imgAvatar != null && post.getAuthor().getAvatarUrl() != null) {
                    Glide.with(context)
                            .load(post.getAuthor().getAvatarUrl())
                            .placeholder(R.drawable.bxs_user)
                            .into(imgAvatar);
                }
            }
            bindAuthorClick(
                    context,
                    post.getAuthor(),
                    imgAvatar,
                    tvAuthor
            );
            setupMedia(post, context, launcher);

            if (tvLikes != null) tvLikes.setText(String.valueOf(post.getLikeCount()));
            if (tvShareCount != null) tvShareCount.setText(String.valueOf(post.getShareCount()));
            if (tvCommentCount != null) tvCommentCount.setText(String.valueOf(post.getCommentCount()));
            if (tvTimeAgo != null) tvTimeAgo.setText(getTimeAgo(post.getCreatedAt()));

            if (tvCaption != null && post.getCaption() != null) {
                tvCaption.post(() -> {
                    if (tvCaption.getLineCount() > 3) {
                        if (btnToggleCaption != null) btnToggleCaption.setVisibility(View.VISIBLE);
                    } else {
                        if (btnToggleCaption != null) btnToggleCaption.setVisibility(View.GONE);
                    }
                });

                if (btnToggleCaption != null) {
                    btnToggleCaption.setOnClickListener(v -> {
                        if (tvCaption.getMaxLines() == 3) {
                            tvCaption.setMaxLines(Integer.MAX_VALUE);
                            btnToggleCaption.setText(R.string.ui_thu_gon);
                        } else {
                            tvCaption.setMaxLines(3);
                            btnToggleCaption.setText(R.string.ui_xem_them);
                        }
                    });
                }
            }

            if (imgPrivacy != null && post.getPrivacy() != null) {
                switch (post.getPrivacy()) {
                    case "PUBLIC":
                        imgPrivacy.setImageResource(R.drawable.public_globe);
                        break;
                    case "FRIENDS":
                        imgPrivacy.setImageResource(R.drawable.friends);
                        break;
                    case "ONLY_ME":
                        imgPrivacy.setImageResource(R.drawable.ic_lock);
                        break;
                }
            }

            if (imgLike != null) {
                imgLike.setImageResource(post.isLiked() ? R.drawable.heart_red : R.drawable.heart);
                View.OnClickListener likeClickListener = v -> {
                    int currentLikes = post.getLikeCount();
                    if (post.isLiked()) {
                        post.setLiked(false);
                        post.setLikeCount(Math.max(0, currentLikes - 1));
                        imgLike.setImageResource(R.drawable.heart);
                    } else {
                        post.setLiked(true);
                        post.setLikeCount(currentLikes + 1);
                        imgLike.setImageResource(R.drawable.heart_red);
                    }
                    if (tvLikes != null) tvLikes.setText(String.valueOf(post.getLikeCount()));

                    int currentUserId = 1;
                    ApiService apiService = ApiClient.getAuthenticatedClient(context).create(ApiService.class);
                    apiService.toggleLike(post.getPostId(), currentUserId).enqueue(new Callback<Void>() {
                        @Override
                        public void onResponse(Call<Void> call, Response<Void> response) {}

                        @Override
                        public void onFailure(Call<Void> call, Throwable t) {
                            post.setLiked(!post.isLiked());
                            post.setLikeCount(currentLikes);
                            if (tvLikes != null) tvLikes.setText(String.valueOf(currentLikes));
                            imgLike.setImageResource(post.isLiked() ? R.drawable.heart_red : R.drawable.heart);
                        }
                    });
                };
                imgLike.setOnClickListener(likeClickListener);
                if (btnLike != null) btnLike.setOnClickListener(likeClickListener);
            }

            if (btnComment != null) {
                btnComment.setOnClickListener(v -> {
                    if (context instanceof androidx.fragment.app.FragmentActivity) {
                        CommentBottomSheetDialogFragment commentSheet = new CommentBottomSheetDialogFragment(post.getPostId());
                        commentSheet.show(((androidx.fragment.app.FragmentActivity) context).getSupportFragmentManager(), "CommentSheet");
                    }
                });
            }

            if (btnShare != null) {
                btnShare.setOnClickListener(v -> {
                    if (context instanceof androidx.fragment.app.FragmentActivity) {
                        ShareBottomSheetDialogFragment shareSheet = new ShareBottomSheetDialogFragment(post.getPostId());
                        shareSheet.show(((androidx.fragment.app.FragmentActivity) context).getSupportFragmentManager(), "ShareSheet");
                    }
                });
            }
        }
    }

    // ================= 2. ViewHolder Bài đăng Công thức (Recipe) =================
    static class RecipeViewHolder extends RecyclerView.ViewHolder {
        TextView tvAuthor, tvRecipeTitle, tvRecipeDescription, tvTimeAgo, tvShareCount, tvLikes, tvCommentCount, btnToggleCaption;
        TextView tvCookingTime, tvServings, tvDifficulty, tvIngredientsList, tvToggleRecipeText;
        ImageView imgAvatar, imgPrivacy, imgLike, imgSave, imgComment, imgToggleRecipeIcon;
        LinearLayout layoutRecipeDetails, layoutStepsContainer, btnToggleRecipe, btnLike, btnComment, btnShare, btnSave;
        ImageView imgRecipeCover;
        LinearLayout layoutIngredientMedia;
        public RecipeViewHolder(@NonNull View itemView) {
            super(itemView);
            imgAvatar = itemView.findViewById(R.id.imgAvatar);
            tvAuthor = itemView.findViewById(R.id.tvAuthorName);
            tvRecipeTitle = itemView.findViewById(R.id.tvRecipeTitle);
            tvRecipeDescription = itemView.findViewById(R.id.tvRecipeDescription);
            btnToggleCaption = itemView.findViewById(R.id.btnToggleCaption);

            btnToggleRecipe = itemView.findViewById(R.id.btnToggleRecipe);
            tvToggleRecipeText = itemView.findViewById(R.id.tvToggleRecipeText);
            imgToggleRecipeIcon = itemView.findViewById(R.id.imgToggleRecipeIcon);
            layoutRecipeDetails = itemView.findViewById(R.id.layoutRecipeDetails);

            tvTimeAgo = itemView.findViewById(R.id.tvTimeAgo);
            imgPrivacy = itemView.findViewById(R.id.imgPrivacy);

            tvCookingTime = itemView.findViewById(R.id.tvCookingTime);
            tvServings = itemView.findViewById(R.id.tvServings);
            tvDifficulty = itemView.findViewById(R.id.tvDifficulty);
            tvIngredientsList = itemView.findViewById(R.id.tvIngredientsList);
            layoutStepsContainer = itemView.findViewById(R.id.layoutStepsContainer);

            imgRecipeCover = itemView.findViewById(R.id.imgRecipeCover);

            layoutIngredientMedia = itemView.findViewById(
                    R.id.layoutIngredientMedia
            );

            btnLike = itemView.findViewById(R.id.btnLike);
            imgLike = itemView.findViewById(R.id.imgLike);
            tvLikes = itemView.findViewById(R.id.tvLikeCount);

            btnComment = itemView.findViewById(R.id.btnComment);
            imgComment = itemView.findViewById(R.id.imgComment);
            tvCommentCount = itemView.findViewById(R.id.tvCommentCount);

            btnShare = itemView.findViewById(R.id.btnShare);
            tvShareCount = itemView.findViewById(R.id.tvShareCount);

            btnSave = itemView.findViewById(R.id.btnSave);
            imgSave = itemView.findViewById(R.id.imgSave);
        }

        public void bind(Post post, Context context, ActivityResultLauncher<Intent> launcher) {
            if (post.getAuthor() != null) {
                if (tvAuthor != null) tvAuthor.setText(post.getAuthor().getFullName());
                if (imgAvatar != null && post.getAuthor().getAvatarUrl() != null) {
                    Glide.with(context)
                            .load(post.getAuthor().getAvatarUrl())
                            .placeholder(R.drawable.bxs_user)
                            .into(imgAvatar);
                }
            }
            bindAuthorClick(
                    context,
                    post.getAuthor(),
                    imgAvatar,
                    tvAuthor
            );
            if (tvRecipeDescription != null) tvRecipeDescription.setText(post.getCaption());
            if (tvLikes != null) tvLikes.setText(String.valueOf(post.getLikeCount()));
            if (tvShareCount != null) tvShareCount.setText(String.valueOf(post.getShareCount()));
            if (tvCommentCount != null) tvCommentCount.setText(String.valueOf(post.getCommentCount()));
            if (tvTimeAgo != null) tvTimeAgo.setText(getTimeAgo(post.getCreatedAt()));


            // ==========================================
            // RESET DỮ LIỆU RECIPE CŨ
            // ==========================================

            tvRecipeTitle.setText("");
            tvCookingTime.setText("");
            tvServings.setText("");
            tvDifficulty.setText("");
            tvIngredientsList.setText("");

// Xóa ảnh bìa cũ
            RecipeMediaRenderer.bindCover(
                    imgRecipeCover,
                    null
            );

// Xóa media nguyên liệu cũ
            RecipeMediaRenderer.clearContainer(
                    layoutIngredientMedia
            );

            layoutIngredientMedia.setVisibility(View.GONE);

// Xóa các bước thực hiện cũ
            RecipeMediaRenderer.clearContainer(
                    layoutStepsContainer
            );

// Đặt lại trạng thái thu gọn công thức
            layoutRecipeDetails.setVisibility(View.GONE);

            tvToggleRecipeText.setText(
                    R.string.ui_xem_chi_tiet_cong_thuc
            );

            imgToggleRecipeIcon.setImageResource(
                    R.drawable.ic_chevron_down
            );

// ==========================================
// LẤY DỮ LIỆU RECIPE
// ==========================================

            Post.RecipeDetails rec = post.getRecipeDetails();

            if (rec == null && post.getOriginalPost() != null) {
                rec = post.getOriginalPost().getRecipeDetails();
            }

            btnToggleRecipe.setVisibility(
                    rec != null ? View.VISIBLE : View.GONE
            );

            if (rec != null) {

                // ======================================
                // 1. TIÊU ĐỀ CÔNG THỨC
                // ======================================

                tvRecipeTitle.setText(rec.getTitle());

                // ======================================
                // 2. ẢNH BÌA CÔNG THỨC
                // ======================================

                RecipeMediaRenderer.bindCover(
                        imgRecipeCover,
                        rec.getCoverImageUrl()
                );

                // ======================================
                // 3. THỜI GIAN NẤU
                // ======================================

                String timeUnit = rec.getCookingTimeUnit() != null
                        ? rec.getCookingTimeUnit()
                        : "phút";

                UiText.set(
                        tvCookingTime,
                        R.string.ui_1_s_2_s_4,
                        rec.getCookingTime(),
                        timeUnit
                );

                // ======================================
                // 4. KHẨU PHẦN
                // ======================================

                String servStr = rec.getServingsTo() > 0
                        ? rec.getServings() + " - " + rec.getServingsTo()
                        : String.valueOf(rec.getServings());

                UiText.set(
                        tvServings,
                        R.string.ui_1_s_nguoi,
                        servStr
                );

                // ======================================
                // 5. ĐỘ KHÓ
                // ======================================

                String diff = rec.getDifficulty() != null
                        ? rec.getDifficulty()
                        : "Dễ";

                UiText.set(
                        tvDifficulty,
                        R.string.ui_1_s_3,
                        diff
                );

                // ======================================
                // 6. DANH SÁCH NGUYÊN LIỆU
                // ======================================

                if (rec.getIngredients() != null) {

                    StringBuilder sb = new StringBuilder();

                    for (Post.Ingredient ing : rec.getIngredients()) {

                        if (ing == null) {
                            continue;
                        }

                        sb.append("• ")
                                .append(ing.getName())
                                .append(": ")
                                .append(ing.getAmount())
                                .append(" ")
                                .append(ing.getUnit())
                                .append("\n");
                    }

                    tvIngredientsList.setText(
                            sb.toString().trim()
                    );
                }

                // ======================================
                // 7. MEDIA MINH HỌA NGUYÊN LIỆU
                // ======================================

                RecipeMediaRenderer.render(
                        layoutIngredientMedia,
                        rec.getIngredientMedia()
                );

                // ======================================
                // 8. CÁC BƯỚC THỰC HIỆN
                // ======================================

                if (rec.getSteps() != null) {

                    float density = context.getResources()
                            .getDisplayMetrics().density;

                    for (Post.Step step : rec.getSteps()) {

                        if (step == null) {
                            continue;
                        }

                        // Nội dung hướng dẫn của bước
                        TextView tvStep = new TextView(context);

                        UiText.set(
                                tvStep,
                                R.string.ui_buoc_1_s_2_s,
                                step.getStepNumber(),
                                step.getInstruction()
                        );

                        tvStep.setTextColor(
                                android.graphics.Color.parseColor("#2D3748")
                        );

                        tvStep.setTextSize(14);

                        tvStep.setTypeface(
                                null,
                                android.graphics.Typeface.BOLD
                        );

                        tvStep.setPadding(
                                0,
                                Math.round(10 * density),
                                0,
                                Math.round(4 * density)
                        );

                        layoutStepsContainer.addView(
                                tvStep,
                                new LinearLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.WRAP_CONTENT
                                )
                        );

                        // Tạo vùng media riêng cho từng bước
                        LinearLayout stepMediaContainer =
                                new LinearLayout(context);

                        stepMediaContainer.setOrientation(
                                LinearLayout.VERTICAL
                        );

                        LinearLayout.LayoutParams mediaParams =
                                new LinearLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.WRAP_CONTENT
                                );

                        mediaParams.setMargins(
                                0,
                                Math.round(4 * density),
                                0,
                                Math.round(12 * density)
                        );

                        layoutStepsContainer.addView(
                                stepMediaContainer,
                                mediaParams
                        );

                        // Hiển thị nhiều ảnh/video của bước
                        RecipeMediaRenderer.renderStep(
                                stepMediaContainer,
                                step
                        );
                    }
                }
            }


            if (imgPrivacy != null && post.getPrivacy() != null) {
                switch (post.getPrivacy()) {
                    case "PUBLIC":
                        imgPrivacy.setImageResource(R.drawable.public_globe);
                        break;
                    case "FRIENDS":
                        imgPrivacy.setImageResource(R.drawable.friends);
                        break;
                    case "ONLY_ME":
                        imgPrivacy.setImageResource(R.drawable.ic_lock);
                        break;
                }
            }

            if (btnToggleRecipe != null && layoutRecipeDetails != null) {
                btnToggleRecipe.setOnClickListener(v -> {
                    if (layoutRecipeDetails.getVisibility() == View.GONE) {
                        layoutRecipeDetails.setVisibility(View.VISIBLE);
                        if (tvToggleRecipeText != null) tvToggleRecipeText.setText(R.string.ui_thu_gon_cong_thuc);
                        if (imgToggleRecipeIcon != null) imgToggleRecipeIcon.setImageResource(R.drawable.ic_chevron_up);
                    } else {
                        layoutRecipeDetails.setVisibility(View.GONE);
                        if (tvToggleRecipeText != null) tvToggleRecipeText.setText(R.string.ui_xem_chi_tiet_cong_thuc);
                        if (imgToggleRecipeIcon != null) imgToggleRecipeIcon.setImageResource(R.drawable.ic_chevron_down);
                    }
                });
            }

            if (imgLike != null) {
                imgLike.setImageResource(post.isLiked() ? R.drawable.heart_red : R.drawable.heart);
                View.OnClickListener likeClickListener = v -> {
                    int currentLikes = post.getLikeCount();
                    if (post.isLiked()) {
                        post.setLiked(false);
                        post.setLikeCount(Math.max(0, currentLikes - 1));
                        imgLike.setImageResource(R.drawable.heart);
                    } else {
                        post.setLiked(true);
                        post.setLikeCount(currentLikes + 1);
                        imgLike.setImageResource(R.drawable.heart_red);
                    }
                    if (tvLikes != null) tvLikes.setText(String.valueOf(post.getLikeCount()));

                    int currentUserId = 1;
                    ApiService apiService = ApiClient.getAuthenticatedClient(context).create(ApiService.class);
                    apiService.toggleLike(post.getPostId(), currentUserId).enqueue(new Callback<Void>() {
                        @Override
                        public void onResponse(Call<Void> call, Response<Void> response) {}

                        @Override
                        public void onFailure(Call<Void> call, Throwable t) {
                            post.setLiked(!post.isLiked());
                            post.setLikeCount(currentLikes);
                            if (tvLikes != null) tvLikes.setText(String.valueOf(currentLikes));
                            imgLike.setImageResource(post.isLiked() ? R.drawable.heart_red : R.drawable.heart);
                        }
                    });
                };
                imgLike.setOnClickListener(likeClickListener);
                if (btnLike != null) btnLike.setOnClickListener(likeClickListener);
            }

            if (btnComment != null) {
                btnComment.setOnClickListener(v -> {
                    if (context instanceof androidx.fragment.app.FragmentActivity) {
                        CommentBottomSheetDialogFragment commentSheet = new CommentBottomSheetDialogFragment(post.getPostId());
                        commentSheet.show(((androidx.fragment.app.FragmentActivity) context).getSupportFragmentManager(), "CommentSheet");
                    }
                });
            }

            if (btnShare != null) {
                btnShare.setOnClickListener(v -> {
                    if (context instanceof androidx.fragment.app.FragmentActivity) {
                        ShareBottomSheetDialogFragment shareSheet = new ShareBottomSheetDialogFragment(post.getPostId());
                        shareSheet.show(((androidx.fragment.app.FragmentActivity) context).getSupportFragmentManager(), "ShareSheet");
                    }
                });
            }
        }
    }
}

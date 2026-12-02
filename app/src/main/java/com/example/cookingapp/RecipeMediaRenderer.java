
package com.example.cookingapp;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RecipeMediaRenderer {

    private RecipeMediaRenderer() {
    }

    // Chiều cao mặc định của vùng media
    private static final int GRID_HEIGHT_DP = 220;

    // Khoảng cách giữa các ô media
    private static final int GAP_DP = 2;

    // Số media tối đa hiển thị trực tiếp
    private static final int MAX_VISIBLE_MEDIA = 4;

    // Chuyển đổi dp sang pixel
    private static int dp(Context context, float value) {
        return Math.round(
                value * context.getResources()
                        .getDisplayMetrics().density
        );
    }

    // ==========================================
    // 1. MODEL MEDIA NỘI BỘ
    // ==========================================

    private static class MediaItem {

        final String url;
        final String type;

        MediaItem(String url, String type) {
            this.url = url;
            this.type = type;
        }

        boolean isVideo() {

            if (type != null &&
                    type.toUpperCase(Locale.ROOT)
                            .contains("VIDEO")) {
                return true;
            }

            String path = Uri.parse(url).getPath();

            if (path == null) {
                return false;
            }

            path = path.toLowerCase(Locale.ROOT);

            return path.endsWith(".mp4")
                    || path.endsWith(".webm")
                    || path.endsWith(".mov")
                    || path.endsWith(".m4v");
        }
    }

    // ==========================================
    // 2. HIỂN THỊ ẢNH BÌA
    // ==========================================

    public static void bindCover(
            ImageView imageView,
            String coverUrl
    ) {

        Context context = imageView.getContext();

        // Reset dữ liệu khi RecyclerView tái sử dụng View
        Glide.with(imageView).clear(imageView);

        imageView.setImageDrawable(null);
        imageView.setOnClickListener(null);
        imageView.setVisibility(View.GONE);

        String resolvedUrl = resolveUrl(coverUrl);

        if (resolvedUrl == null) {
            return;
        }

        imageView.setVisibility(View.VISIBLE);

        Glide.with(imageView)
                .load(resolvedUrl)
                .placeholder(R.drawable.bg_figma_card)
                .error(R.drawable.public_globe)
                .centerCrop()
                .into(imageView);

        imageView.setOnClickListener(v ->
                showImage(context, resolvedUrl)
        );
    }

    // ==========================================
    // 3. HIỂN THỊ MEDIA NGUYÊN LIỆU
    // ==========================================

    public static void render(
            LinearLayout container,
            List<Post.Media> mediaList
    ) {

        List<MediaItem> items = convertMedia(mediaList);

        renderItems(container, items);
    }

    // ==========================================
    // 4. HIỂN THỊ MEDIA TỪNG BƯỚC
    // ==========================================

    public static void renderStep(
            LinearLayout container,
            Post.Step step
    ) {

        if (step == null) {
            clearContainer(container);
            container.setVisibility(View.GONE);
            return;
        }

        List<MediaItem> items =
                convertMedia(step.getMediaList());

        // Tương thích với dữ liệu Recipe cũ
        if (items.isEmpty()) {

            String oldUrl =
                    resolveUrl(step.getMediaUrl());

            if (oldUrl != null) {
                items.add(new MediaItem(
                        oldUrl,
                        step.getMediaType()
                ));
            }
        }

        renderItems(container, items);
    }

    // ==========================================
    // 5. CHUYỂN ĐỔI MODEL MEDIA
    // ==========================================

    private static List<MediaItem> convertMedia(
            List<Post.Media> mediaList
    ) {

        List<MediaItem> result = new ArrayList<>();

        if (mediaList == null) {
            return result;
        }

        for (Post.Media media : mediaList) {

            if (media == null) {
                continue;
            }

            String url = resolveUrl(media.getUrl());

            if (url == null) {
                continue;
            }

            result.add(new MediaItem(
                    url,
                    media.getMediaType()
            ));
        }

        return result;
    }

    private static String resolveUrl(String url) {

        if (url == null || url.trim().isEmpty()) {
            return null;
        }

        try {
            String resolved = ApiClient.resolveUrl(url);

            if (resolved == null) {
                return null;
            }

            String scheme = Uri.parse(resolved).getScheme();

            if (!"http".equalsIgnoreCase(scheme)
                    && !"https".equalsIgnoreCase(scheme)) {
                return null;
            }

            return resolved;

        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ==========================================
    // 6. TẠO BỐ CỤC MEDIA
    // ==========================================

    private static void renderItems(
            LinearLayout container,
            List<MediaItem> items
    ) {

        clearContainer(container);

        if (items == null || items.isEmpty()) {
            container.setVisibility(View.GONE);
            return;
        }

        container.setVisibility(View.VISIBLE);

        Context context = container.getContext();

        int total = items.size();

        LinearLayout grid = new LinearLayout(context);

        grid.setOrientation(LinearLayout.VERTICAL);

        grid.setLayoutParams(
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(context, GRID_HEIGHT_DP)
                )
        );

        if (total == 1) {

            // Một media: chiếm toàn bộ vùng hiển thị
            FrameLayout cell = createCell(
                    context, items, 0, 0
            );

            grid.addView(cell,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    )
            );

        } else if (total == 2) {

            // Hai media: chia thành hai cột
            LinearLayout row = createRow(context);

            addHorizontalCell(
                    row,
                    createCell(context, items, 0, 0)
            );

            addHorizontalCell(
                    row,
                    createCell(context, items, 1, 0)
            );

            grid.addView(row,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    )
            );

        } else if (total == 3) {

            // Ba media:
            // Một media lớn bên trái
            // Hai media nhỏ bên phải

            LinearLayout row = createRow(context);

            addHorizontalCell(
                    row,
                    createCell(context, items, 0, 0)
            );

            LinearLayout rightColumn =
                    new LinearLayout(context);

            rightColumn.setOrientation(
                    LinearLayout.VERTICAL
            );

            addVerticalCell(
                    rightColumn,
                    createCell(context, items, 1, 0)
            );

            addVerticalCell(
                    rightColumn,
                    createCell(context, items, 2, 0)
            );

            row.addView(rightColumn,
                    new LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            1f
                    )
            );

            grid.addView(row,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    )
            );

        } else {

            // Từ 4 media trở lên: bố cục 2x2

            LinearLayout topRow = createRow(context);
            LinearLayout bottomRow = createRow(context);

            addHorizontalCell(
                    topRow,
                    createCell(context, items, 0, 0)
            );

            addHorizontalCell(
                    topRow,
                    createCell(context, items, 1, 0)
            );

            addHorizontalCell(
                    bottomRow,
                    createCell(context, items, 2, 0)
            );

            int remaining = Math.max(
                    0,
                    total - MAX_VISIBLE_MEDIA
            );

            addHorizontalCell(
                    bottomRow,
                    createCell(
                            context,
                            items,
                            3,
                            remaining
                    )
            );

            grid.addView(topRow,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            0,
                            1f
                    )
            );

            grid.addView(bottomRow,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            0,
                            1f
                    )
            );
        }

        container.addView(grid);
    }

    private static LinearLayout createRow(Context context) {

        LinearLayout row = new LinearLayout(context);

        row.setOrientation(LinearLayout.HORIZONTAL);

        return row;
    }

    private static void addHorizontalCell(
            LinearLayout parent,
            FrameLayout cell
    ) {

        parent.addView(cell,
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        1f
                )
        );
    }

    private static void addVerticalCell(
            LinearLayout parent,
            FrameLayout cell
    ) {

        parent.addView(cell,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                )
        );
    }

    // ==========================================
    // 7. TẠO TỪNG Ô MEDIA
    // ==========================================

    private static FrameLayout createCell(
            Context context,
            List<MediaItem> items,
            int index,
            int remaining
    ) {

        MediaItem item = items.get(index);

        FrameLayout cell = new FrameLayout(context);

        int gap = dp(context, GAP_DP);

        cell.setPadding(gap, gap, gap, gap);

        FrameLayout content = new FrameLayout(context);

        content.setBackgroundResource(
                R.drawable.bg_figma_card
        );

        content.setClipToOutline(true);

        cell.addView(content,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        ImageView imageView = new ImageView(context);

        imageView.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );

        content.addView(imageView,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        loadThumbnail(imageView, item);

        // Biểu tượng Play cho video
        if (item.isVideo() && remaining == 0) {
            addPlayIcon(content);
        }

        // Lớp phủ +N
        if (remaining > 0) {

            TextView overlay = new TextView(context);

            overlay.setText("+" + remaining);

            overlay.setTextColor(Color.WHITE);

            overlay.setTextSize(26);

            overlay.setTypeface(
                    Typeface.DEFAULT,
                    Typeface.BOLD
            );

            overlay.setGravity(Gravity.CENTER);

            overlay.setBackgroundColor(0x99000000);

            content.addView(overlay,
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    )
            );

            cell.setOnClickListener(v ->
                    showGallery(context, items)
            );

        } else {

            cell.setOnClickListener(v ->
                    openMedia(context, item)
            );
        }

        cell.setContentDescription(
                remaining > 0
                        ? "Xem thêm " + remaining + " media"
                        : item.isVideo() ? "Phát video" : "Xem ảnh"
        );

        return cell;
    }

    // ==========================================
    // 8. TẢI THUMBNAIL
    // ==========================================

    private static void loadThumbnail(
            ImageView imageView,
            MediaItem item
    ) {

        if (item.isVideo()) {

            Glide.with(imageView)
                    .asBitmap()
                    .load(item.url)
                    .frame(1000000L)
                    .placeholder(R.drawable.bg_figma_card)
                    .error(R.drawable.public_globe)
                    .centerCrop()
                    .into(imageView);

        } else {

            Glide.with(imageView)
                    .load(item.url)
                    .placeholder(R.drawable.bg_figma_card)
                    .error(R.drawable.public_globe)
                    .centerCrop()
                    .into(imageView);
        }
    }

    // ==========================================
    // 9. BIỂU TƯỢNG PLAY
    // ==========================================

    private static void addPlayIcon(
            FrameLayout parent
    ) {

        Context context = parent.getContext();

        ImageView playIcon = new ImageView(context);

        playIcon.setImageResource(
                android.R.drawable.ic_media_play
        );

        playIcon.setColorFilter(Color.WHITE);

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();

        bg.setShape(
                android.graphics.drawable.GradientDrawable.OVAL
        );

        bg.setColor(0x99000000);

        playIcon.setBackground(bg);

        int padding = dp(context, 8);

        playIcon.setPadding(
                padding, padding, padding, padding
        );

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(
                        dp(context, 44),
                        dp(context, 44),
                        Gravity.CENTER
                );

        parent.addView(playIcon, params);
    }

    // ==========================================
    // 10. MỞ ẢNH HOẶC VIDEO
    // ==========================================

    private static void openMedia(
            Context context,
            MediaItem item
    ) {

        if (item.isVideo()) {
            openVideo(context, item.url);
        } else {
            showImage(context, item.url);
        }
    }

    private static void openVideo(
            Context context,
            String url
    ) {

        try {

            Intent intent = new Intent(Intent.ACTION_VIEW);

            intent.setDataAndType(
                    Uri.parse(url),
                    "video/*"
            );

            if (!(context instanceof android.app.Activity)) {
                intent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK
                );
            }

            context.startActivity(intent);

        } catch (Exception e) {

            Toast.makeText(
                    context,
                    "Không tìm thấy ứng dụng phát video",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // ==========================================
    // 11. XEM ẢNH PHÓNG LỚN
    // ==========================================

    private static void showImage(
            Context context,
            String url
    ) {

        Dialog dialog = new Dialog(context);

        dialog.requestWindowFeature(
                Window.FEATURE_NO_TITLE
        );

        FrameLayout root = new FrameLayout(context);

        root.setBackgroundColor(Color.BLACK);

        ImageView imageView = new ImageView(context);

        imageView.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        root.addView(imageView,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        TextView close = createCloseButton(context);

        FrameLayout.LayoutParams closeParams =
                new FrameLayout.LayoutParams(
                        dp(context, 44),
                        dp(context, 44),
                        Gravity.TOP | Gravity.END
                );

        closeParams.setMargins(
                0, dp(context, 12),
                dp(context, 12), 0
        );

        root.addView(close, closeParams);

        close.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(root);

        dialog.setOnDismissListener(d ->
                Glide.with(imageView).clear(imageView)
        );

        dialog.show();

        if (dialog.getWindow() != null) {

            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            );
        }

        Glide.with(imageView)
                .load(url)
                .fitCenter()
                .error(R.drawable.public_globe)
                .into(imageView);
    }

    // ==========================================
    // 12. XEM TOÀN BỘ MEDIA KHI BẤM +N
    // ==========================================

    private static void showGallery(
            Context context,
            List<MediaItem> items
    ) {

        Dialog dialog = new Dialog(context);

        dialog.requestWindowFeature(
                Window.FEATURE_NO_TITLE
        );

        LinearLayout root = new LinearLayout(context);

        root.setOrientation(LinearLayout.VERTICAL);

        root.setBackgroundColor(Color.BLACK);

        LinearLayout header = new LinearLayout(context);

        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(context);

        title.setText("Ảnh và video (" + items.size() + ")");

        title.setTextColor(Color.WHITE);

        title.setTextSize(16);

        title.setPadding(dp(context, 16), 0, 0, 0);

        header.addView(title,
                new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        1f
                )
        );

        title.setGravity(Gravity.CENTER_VERTICAL);

        TextView close = createCloseButton(context);

        header.addView(close,
                new LinearLayout.LayoutParams(
                        dp(context, 48),
                        dp(context, 48)
                )
        );

        close.setOnClickListener(v -> dialog.dismiss());

        root.addView(header,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(context, 52)
                )
        );

        ScrollView scrollView = new ScrollView(context);

        LinearLayout mediaContainer =
                new LinearLayout(context);

        mediaContainer.setOrientation(
                LinearLayout.VERTICAL
        );

        scrollView.addView(mediaContainer);

        for (int i = 0; i < items.size(); i++) {

            FrameLayout cell = createCell(
                    context, items, i, 0
            );

            mediaContainer.addView(cell,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(context, 260)
                    )
            );
        }

        root.addView(scrollView,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0,
                        1f
                )
        );

        dialog.setContentView(root);

        dialog.setOnDismissListener(d ->
                clearContainer(mediaContainer)
        );

        dialog.show();

        if (dialog.getWindow() != null) {

            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            );
        }
    }

    private static TextView createCloseButton(
            Context context
    ) {

        TextView close = new TextView(context);

        close.setText("×");

        close.setTextSize(28);

        close.setTextColor(Color.WHITE);

        close.setGravity(Gravity.CENTER);

        close.setContentDescription("Đóng");

        return close;
    }

    // ==========================================
    // 13. DỌN VIEW VÀ GLIDE REQUEST CŨ
    // ==========================================

    public static void clearContainer(
            LinearLayout container
    ) {

        clearImageRequests(container);

        container.removeAllViews();
    }

    private static void clearImageRequests(View view) {

        if (view instanceof ImageView) {

            ImageView imageView = (ImageView) view;

            Glide.with(imageView).clear(imageView);

            imageView.setImageDrawable(null);

        } else if (view instanceof ViewGroup) {

            ViewGroup group = (ViewGroup) view;

            for (int i = 0; i < group.getChildCount(); i++) {

                clearImageRequests(group.getChildAt(i));
            }
        }
    }
}

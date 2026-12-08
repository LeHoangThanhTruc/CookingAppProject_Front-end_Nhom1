package com.example.cookingapp;

import android.app.Dialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import android.widget.ProgressBar;

import java.io.IOException;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okio.BufferedSink;
public class CreateRegularPostActivity
        extends AppCompatActivity
        implements CreatePostMediaAdapter.OnMediaActionListener {

    // =====================================================
    // 1. GIỚI HẠN DỮ LIỆU
    // =====================================================

    private static final int MAX_CAPTION_LENGTH = 2000;

    private static final int MAX_MEDIA_COUNT = 10;

    private static final long MAX_IMAGE_SIZE =
            8L * 1024 * 1024;

    private static final long MAX_VIDEO_SIZE =
            50L * 1024 * 1024;

    private static final String STATE_MEDIA_URIS =
            "STATE_MEDIA_URIS";

    private static final String STATE_CAPTION =
            "STATE_CAPTION";
    private static final String STATE_PRIVACY =
            "STATE_PRIVACY";
    // =====================================================
    // 2. KHAI BÁO VIEW
    // =====================================================

    private ImageView imgAvatar;
    private ImageView imgPrivacy;

    private TextView tvName;
    private TextView tvPrivacy;
    private TextView btnPublish;
    private TextView tvCaptionCount;
    private TextView tvMediaCount;
    private TextView btnSelectImages;
    private TextView btnSelectVideos;
    private TextView btnAddMoreMedia;

    private LinearLayout btnPrivacy;
    private LinearLayout layoutSelectedMedia;

    private EditText edtCaption;

    private RecyclerView rvSelectedMedia;
    private LinearLayout layoutUploadProgress;

    private TextView tvUploadStatus;

    private ProgressBar progressUpload;

    // =====================================================
    // 3. QUẢN LÝ DỮ LIỆU
    // =====================================================

    private final List<SelectedPostMedia> selectedMedia =
            new ArrayList<>();

    private CreatePostMediaAdapter mediaAdapter;

    private ActivityResultLauncher<String> mediaPicker;

    private ActivityResultLauncher<Intent> privacyLauncher;

    private String selectedPrivacy = "ONLY_ME";

    private Call<Profile> profileCall;

    private boolean isPublishing = false;
    private ApiService publishApiService;

    private Call<ApiService.RegularUploadResponse>
            currentUploadCall;

    private Call<ApiService.RegularPostCreateResponse>
            currentPublishCall;

    private final List<SelectedPostMedia> publishingMedia =
            new ArrayList<>();

    private final List<ApiService.RegularMediaRequest>
            uploadedMedia = new ArrayList<>();

    private String publishingCaption;

    private String publishingPrivacy;

    private String publishingToken;

    // =====================================================
    // 4. KHỞI TẠO ACTIVITY
    // =====================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        setContentView(
                R.layout.activity_create_regular_post
        );

        initViews();

        setupMediaPicker();

        setupPrivacyPicker();

        setupRecyclerView();

        setupEvents();

        restoreDraft(savedInstanceState);

        loadMyProfile();

        updatePrivacyUI();

        updateComposerUI();
    }

    // =====================================================
    // 5. ÁNH XẠ VIEW
    // =====================================================

    private void initViews() {

        imgAvatar = findViewById(
                R.id.imgCreatePostAvatar
        );

        tvName = findViewById(
                R.id.tvCreatePostName
        );

        btnPrivacy = findViewById(
                R.id.btnCreatePostPrivacy
        );

        imgPrivacy = findViewById(
                R.id.imgCreatePostPrivacy
        );

        tvPrivacy = findViewById(
                R.id.tvCreatePostPrivacy
        );

        edtCaption = findViewById(
                R.id.edtRegularPostCaption
        );

        btnPublish = findViewById(
                R.id.btnPublishRegularPost
        );

        tvCaptionCount = findViewById(
                R.id.tvPostCaptionCount
        );

        tvMediaCount = findViewById(
                R.id.tvSelectedMediaCount
        );

        layoutSelectedMedia = findViewById(
                R.id.layoutSelectedPostMedia
        );

        rvSelectedMedia = findViewById(
                R.id.rvSelectedPostMedia
        );

        btnSelectImages = findViewById(
                R.id.btnSelectPostImages
        );

        btnSelectVideos = findViewById(
                R.id.btnSelectPostVideos
        );

        btnAddMoreMedia = findViewById(
                R.id.btnAddMorePostMedia
        );
        layoutUploadProgress = findViewById(
                R.id.layoutPostUploadProgress
        );

        tvUploadStatus = findViewById(
                R.id.tvPostUploadStatus
        );

        progressUpload = findViewById(
                R.id.progressPostUpload
        );
    }

    // =====================================================
    // 6. KHỞI TẠO RECYCLERVIEW
    // =====================================================

    private void setupRecyclerView() {

        mediaAdapter = new CreatePostMediaAdapter(this);

        rvSelectedMedia.setLayoutManager(
                new GridLayoutManager(this, 2)
        );

        rvSelectedMedia.setNestedScrollingEnabled(false);

        rvSelectedMedia.setAdapter(mediaAdapter);
    }

    // =====================================================
    // 7. KHỞI TẠO MEDIA PICKER
    // =====================================================

    private void setupMediaPicker() {

        mediaPicker = registerForActivityResult(

                new ActivityResultContracts
                        .GetMultipleContents(),

                uris -> {

                    if (uris == null || uris.isEmpty()) {
                        return;
                    }

                    if (isPublishing) {
                        return;
                    }

                    addSelectedMedia(uris);
                }
        );
    }

    // =====================================================
    // QUẢN LÝ QUYỀN XEM BÀI VIẾT
    // =====================================================

    private void setupPrivacyPicker() {

        privacyLauncher = registerForActivityResult(

                new ActivityResultContracts
                        .StartActivityForResult(),

                result -> {

                    if (result.getResultCode() != RESULT_OK
                            || result.getData() == null
                            || isPublishing) {
                        return;
                    }

                    String privacy = result.getData()
                            .getStringExtra(
                                    Frame32PrivacyActivity.EXTRA_PRIVACY
                            );

                    if (!isValidPrivacy(privacy)) {
                        return;
                    }

                    selectedPrivacy = privacy;

                    updatePrivacyUI();
                }
        );
    }

    private boolean isValidPrivacy(String privacy) {

        return "PUBLIC".equals(privacy)
                || "FRIENDS".equals(privacy)
                || "ONLY_ME".equals(privacy);
    }

    private void openPrivacyPicker() {

        if (isPublishing) {
            return;
        }

        Intent intent = Frame32PrivacyActivity.createIntent(
                this,
                selectedPrivacy
        );

        privacyLauncher.launch(intent);
    }

    private void updatePrivacyUI() {

        if (!isValidPrivacy(selectedPrivacy)) {

            selectedPrivacy = "ONLY_ME";
        }

        imgPrivacy.setVisibility(View.VISIBLE);

        imgPrivacy.clearColorFilter();

        switch (selectedPrivacy) {

            case "PUBLIC":

                imgPrivacy.setImageResource(
                        R.drawable.public_globe
                );

                tvPrivacy.setText("Công khai");

                break;

            case "FRIENDS":

                imgPrivacy.setImageResource(
                        R.drawable.friends
                );

                tvPrivacy.setText("Bạn bè");

                break;

            case "ONLY_ME":
            default:

                imgPrivacy.setImageResource(
                        R.drawable.ic_lock
                );

                tvPrivacy.setText("Chỉ mình tôi");

                break;
        }
    }

    // =====================================================
    // 8. XỬ LÝ SỰ KIỆN
    // =====================================================

    private void setupEvents() {

        findViewById(R.id.btnBackCreatePost)
                .setOnClickListener(v -> handleBack());

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {
                        handleBack();
                    }
                }
        );

        btnSelectImages.setOnClickListener(v -> {

            openMediaPicker();
        });

        btnSelectVideos.setOnClickListener(v -> {

            openMediaPicker();
        });

        btnAddMoreMedia.setOnClickListener(v -> {

            openMediaPicker();
        });

        // Theo dõi nội dung caption
        edtCaption.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence s,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence s,
                            int start,
                            int before,
                            int count
                    ) {
                        updateComposerUI();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );

        // Mở màn hình chọn quyền xem
        btnPrivacy.setOnClickListener(v -> {

            openPrivacyPicker();
        });

        // Đăng bài viết REGULAR
        btnPublish.setOnClickListener(v -> {

            startPublishing();
        });
    }

    // =====================================================
    // 9. LẤY THÔNG TIN TÀI KHOẢN
    // =====================================================

    private void loadMyProfile() {

        ApiService apiService = ApiClient
                .getAuthenticatedClient(this)
                .create(ApiService.class);

        profileCall = apiService.getMyProfile();

        profileCall.enqueue(new Callback<Profile>() {

            @Override
            public void onResponse(
                    Call<Profile> call,
                    Response<Profile> response
            ) {

                if (isFinishing()
                        || isDestroyed()
                        || call.isCanceled()) {
                    return;
                }

                if (response.code() == 401) {

                    SessionManager.redirectToLogin(
                            CreateRegularPostActivity.this
                    );

                    return;
                }

                if (!response.isSuccessful()
                        || response.body() == null) {
                    return;
                }

                Profile profile = response.body();

                String fullName = profile.getUsername();

                if (fullName != null
                        && !fullName.trim().isEmpty()) {

                    tvName.setText(fullName);
                }

                String avatarUrl = profile.getAvatarUrl();

                if (avatarUrl != null
                        && !avatarUrl.isEmpty()) {

                    Glide.with(
                                    CreateRegularPostActivity.this
                            )
                            .load(
                                    ApiClient.resolveUrl(
                                            avatarUrl
                                    )
                            )
                            .placeholder(R.drawable.bxs_user)
                            .error(R.drawable.bxs_user)
                            .into(imgAvatar);
                }
            }

            @Override
            public void onFailure(
                    Call<Profile> call,
                    Throwable t
            ) {
                // Giữ nguyên avatar và tên mặc định
            }
        });
    }

    // =====================================================
    // 10. MỞ TRÌNH CHỌN MEDIA
    // =====================================================

    private void openMediaPicker() {

        if (isPublishing) {
            return;
        }

        if (selectedMedia.size() >= MAX_MEDIA_COUNT) {

            Toast.makeText(
                    this,
                    "Chỉ được chọn tối đa 10 ảnh/video",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        try {

            mediaPicker.launch("*/*");

        } catch (android.content.ActivityNotFoundException e) {

            Toast.makeText(
                    this,
                    "Không thể mở trình chọn ảnh/video",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // =====================================================
    // 11. THÊM MEDIA VÀO DANH SÁCH
    // =====================================================

    private void addSelectedMedia(List<Uri> uris) {

        int addedCount = 0;
        int rejectedCount = 0;

        for (Uri uri : uris) {

            if (uri == null || containsUri(uri)) {
                continue;
            }

            if (selectedMedia.size() >= MAX_MEDIA_COUNT) {

                rejectedCount++;

                continue;
            }

            SelectedPostMedia media = readMediaInfo(uri);

            if (media == null) {

                rejectedCount++;

                continue;
            }

            // Kiểm tra quyền đọc file đã chọn
            try (java.io.InputStream input =
                         getContentResolver().openInputStream(uri)) {

                if (input == null || input.read() == -1) {

                    rejectedCount++;

                    continue;
                }

            } catch (Exception e) {

                rejectedCount++;

                continue;
            }

            selectedMedia.add(media);

            addedCount++;
        }

        mediaAdapter.setItems(selectedMedia);

        updateComposerUI();

        if (rejectedCount > 0) {

            Toast.makeText(
                    this,
                    "Đã thêm " + addedCount
                            + " media. Bỏ qua "
                            + rejectedCount
                            + " file không hợp lệ hoặc vượt giới hạn.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    // =====================================================
    // 12. KIỂM TRA MEDIA TRÙNG LẶP
    // =====================================================

    private boolean containsUri(Uri uri) {

        for (SelectedPostMedia media : selectedMedia) {

            if (media.getUri().equals(uri)) {
                return true;
            }
        }

        return false;
    }

    // =====================================================
    // 13. ĐỌC VÀ KIỂM TRA THÔNG TIN FILE
    // =====================================================

    private SelectedPostMedia readMediaInfo(Uri uri) {

        try {

            String mimeType = getContentResolver()
                    .getType(uri);

            if (mimeType == null) {
                return null;
            }

            String mediaType;

            long maxSize;

            switch (mimeType) {

                case "image/jpeg":
                case "image/png":
                case "image/webp":

                    mediaType = "IMAGE";
                    maxSize = MAX_IMAGE_SIZE;

                    break;

                case "video/mp4":

                    mediaType = "VIDEO";
                    maxSize = MAX_VIDEO_SIZE;

                    break;

                default:

                    return null;
            }

            String fileName = "media";

            long fileSize = -1;

            try (Cursor cursor = getContentResolver()
                    .query(uri, null, null, null, null)) {

                if (cursor != null
                        && cursor.moveToFirst()) {

                    int nameIndex = cursor.getColumnIndex(
                            OpenableColumns.DISPLAY_NAME
                    );

                    int sizeIndex = cursor.getColumnIndex(
                            OpenableColumns.SIZE
                    );

                    if (nameIndex >= 0
                            && !cursor.isNull(nameIndex)) {

                        fileName = cursor.getString(nameIndex);
                    }

                    if (sizeIndex >= 0
                            && !cursor.isNull(sizeIndex)) {

                        fileSize = cursor.getLong(sizeIndex);
                    }
                }
            }

            // Nếu provider không trả về kích thước
            if (fileSize < 0) {

                try (android.content.res.AssetFileDescriptor afd =
                             getContentResolver()
                                     .openAssetFileDescriptor(
                                             uri,
                                             "r"
                                     )) {

                    if (afd != null) {
                        fileSize = afd.getLength();
                    }
                }
            }

            // Không chấp nhận file rỗng,
            // không rõ kích thước hoặc vượt giới hạn
            if (fileSize <= 0 || fileSize > maxSize) {
                return null;
            }

            return new SelectedPostMedia(
                    uri,
                    mediaType,
                    mimeType,
                    fileName,
                    fileSize
            );

        } catch (Exception e) {

            android.util.Log.e(
                    "CreateRegularPost",
                    "Không đọc được media",
                    e
            );

            return null;
        }
    }

    // =====================================================
    // 14. XÓA MEDIA
    // =====================================================

    @Override
    public void onRemoveMedia(SelectedPostMedia media) {

        if (isPublishing) {
            return;
        }

        selectedMedia.remove(media);

        mediaAdapter.setItems(selectedMedia);

        updateComposerUI();
    }

    // =====================================================
    // 15. XEM TRƯỚC MEDIA
    // =====================================================

    @Override
    public void onPreviewMedia(SelectedPostMedia media) {

        if (isPublishing) {
            return;
        }

        if (media.isVideo()) {

            previewVideo(media);

        } else {

            previewImage(media);
        }
    }

    private void previewImage(SelectedPostMedia media) {

        Dialog dialog = new Dialog(this);

        ImageView imageView = new ImageView(this);

        imageView.setLayoutParams(
                new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        imageView.setBackgroundColor(Color.BLACK);

        imageView.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        Glide.with(this)
                .load(media.getUri())
                .into(imageView);

        imageView.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(imageView);

        dialog.setOnDismissListener(d -> {

            if (!isDestroyed()) {
                Glide.with(this).clear(imageView);
            }
        });

        dialog.show();

        if (dialog.getWindow() != null) {

            dialog.getWindow().setBackgroundDrawable(
                    new ColorDrawable(Color.BLACK)
            );

            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            );
        }
    }

    private void previewVideo(SelectedPostMedia media) {

        Intent intent = new Intent(Intent.ACTION_VIEW);

        intent.setDataAndType(
                media.getUri(),
                media.getMimeType()
        );

        intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
        );

        try {

            startActivity(intent);

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Không tìm thấy ứng dụng phát video",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // =====================================================
    // 16. KIỂM TRA NỘI DUNG BÀI VIẾT
    // =====================================================

    private boolean hasValidContent() {

        String caption = edtCaption.getText()
                .toString()
                .trim();

        return caption.length() <= MAX_CAPTION_LENGTH
                && (!caption.isEmpty()
                || !selectedMedia.isEmpty());
    }

    // =====================================================
    // 17. CẬP NHẬT GIAO DIỆN
    // =====================================================

    private void updateComposerUI() {

        int captionLength = edtCaption.getText().length();

        int mediaCount = selectedMedia.size();

        tvCaptionCount.setText(
                captionLength + "/" + MAX_CAPTION_LENGTH
        );

        tvMediaCount.setText(
                "Ảnh/video đã chọn ("
                        + mediaCount
                        + "/"
                        + MAX_MEDIA_COUNT
                        + ")"
        );

        layoutSelectedMedia.setVisibility(
                mediaCount > 0 ? View.VISIBLE : View.GONE
        );

        boolean canPublish =
                hasValidContent() && !isPublishing;

        btnPublish.setEnabled(canPublish);

        btnPublish.setAlpha(
                canPublish ? 1f : 0.5f
        );
        // Không thay đổi Privacy khi đang đăng bài
        btnPrivacy.setEnabled(!isPublishing);

        btnPrivacy.setAlpha(
                isPublishing ? 0.5f : 1f
        );
        boolean canAddMedia =
                mediaCount < MAX_MEDIA_COUNT
                        && !isPublishing;

        btnSelectImages.setEnabled(canAddMedia);

        btnSelectVideos.setEnabled(canAddMedia);

        btnAddMoreMedia.setEnabled(canAddMedia);

        float alpha = canAddMedia ? 1f : 0.5f;

        btnSelectImages.setAlpha(alpha);

        btnSelectVideos.setAlpha(alpha);

        btnAddMoreMedia.setAlpha(alpha);
    }

// =====================================================
// XỬ LÝ ĐĂNG BÀI REGULAR
// =====================================================

    private void startPublishing() {

        if (isPublishing || !hasValidContent()) {
            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        if (!isValidPrivacy(selectedPrivacy)) {

            Toast.makeText(
                    this,
                    "Quyền xem không hợp lệ",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        // Lưu dữ liệu tại thời điểm nhấn Đăng
        publishingCaption = edtCaption.getText()
                .toString()
                .trim();

        publishingPrivacy = selectedPrivacy;

        publishingToken =
                SessionManager.getAccessToken(this);

        publishingMedia.clear();

        publishingMedia.addAll(selectedMedia);

        uploadedMedia.clear();

        publishApiService = ApiClient
                .getAuthenticatedClient(this)
                .create(ApiService.class);

        setPublishingState(true);

        progressUpload.setProgress(0);

        // Bài viết chỉ có caption
        if (publishingMedia.isEmpty()) {

            submitRegularPost();

            return;
        }

        // Upload lần lượt từng media
        uploadNextMedia(0);
    }


// =====================================================
// KIỂM TRA TRẠNG THÁI REQUEST
// =====================================================

    private boolean canContinuePublishing() {

        if (isFinishing()
                || isDestroyed()
                || !isPublishing) {
            return false;
        }

        if (!java.util.Objects.equals(
                publishingToken,
                SessionManager.getAccessToken(this)
        )) {

            handlePublishFailure(
                    "Phiên đăng nhập đã thay đổi"
            );

            return false;
        }

        return true;
    }


// =====================================================
// TẠO REQUEST BODY ĐỌC FILE THEO TỪNG KHỐI
// =====================================================

    private RequestBody createMediaRequestBody(
            SelectedPostMedia media
    ) {

        return new RequestBody() {

            @Override
            public MediaType contentType() {

                return MediaType.parse(
                        media.getMimeType()
                );
            }

            @Override
            public long contentLength() {

                return media.getFileSize();
            }

            @Override
            public void writeTo(BufferedSink sink)
                    throws IOException {

                try (InputStream input =
                             getContentResolver()
                                     .openInputStream(
                                             media.getUri()
                                     )) {

                    if (input == null) {

                        throw new IOException(
                                "Không đọc được media"
                        );
                    }

                    byte[] buffer = new byte[64 * 1024];

                    int bytesRead;

                    long total = 0;

                    while ((bytesRead =
                            input.read(buffer)) != -1) {

                        total += bytesRead;

                        if (total > media.getFileSize()) {

                            throw new IOException(
                                    "Dung lượng media đã thay đổi"
                            );
                        }

                        sink.write(
                                buffer,
                                0,
                                bytesRead
                        );
                    }

                    if (total != media.getFileSize()) {

                        throw new IOException(
                                "Dung lượng media không khớp"
                        );
                    }
                }
            }
        };
    }


// =====================================================
// UPLOAD LẦN LƯỢT TỪNG MEDIA
// =====================================================

    private void uploadNextMedia(int index) {

        if (!canContinuePublishing()) {
            return;
        }

        int totalMedia = publishingMedia.size();

        // Đã upload xong tất cả media
        if (index >= totalMedia) {

            submitRegularPost();

            return;
        }

        SelectedPostMedia media =
                publishingMedia.get(index);

        tvUploadStatus.setText(
                "Đang tải ảnh/video "
                        + (index + 1)
                        + "/"
                        + totalMedia
        );

        progressUpload.setIndeterminate(false);

        progressUpload.setProgress(
                index * 90 / totalMedia
        );

        RequestBody requestBody =
                createMediaRequestBody(media);

        MultipartBody.Part filePart =
                MultipartBody.Part.createFormData(
                        "file",
                        media.getFileName(),
                        requestBody
                );

        currentUploadCall =
                publishApiService.uploadRegularMedia(
                        filePart
                );

        currentUploadCall.enqueue(

                new Callback<ApiService.RegularUploadResponse>() {

                    @Override
                    public void onResponse(
                            Call<ApiService.RegularUploadResponse> call,
                            Response<ApiService.RegularUploadResponse> response
                    ) {

                        if (call != currentUploadCall
                                || call.isCanceled()
                                || !canContinuePublishing()) {
                            return;
                        }

                        currentUploadCall = null;

                        if (response.code() == 401) {

                            setPublishingState(false);

                            SessionManager.redirectToLogin(
                                    CreateRegularPostActivity.this
                            );

                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            handlePublishFailure(
                                    "Không thể upload media. HTTP "
                                            + response.code()
                            );

                            return;
                        }

                        ApiService.RegularUploadResponse result =
                                response.body();

                        if (result.media_url == null
                                || result.media_url.isEmpty()
                                || !media.getMediaType().equals(
                                result.media_type
                        )) {

                            handlePublishFailure(
                                    "Dữ liệu media trả về không hợp lệ"
                            );

                            return;
                        }

                        uploadedMedia.add(

                                new ApiService.RegularMediaRequest(
                                        result.media_url,
                                        result.media_type
                                )
                        );

                        // Upload file tiếp theo
                        uploadNextMedia(index + 1);
                    }

                    @Override
                    public void onFailure(
                            Call<ApiService.RegularUploadResponse> call,
                            Throwable t
                    ) {

                        if (call != currentUploadCall
                                || call.isCanceled()
                                || !canContinuePublishing()) {
                            return;
                        }

                        currentUploadCall = null;

                        handlePublishFailure(
                                "Upload thất bại. Vui lòng thử lại."
                        );
                    }
                }
        );
    }


// =====================================================
// GỬI REQUEST TẠO BÀI VIẾT
// =====================================================

    private void submitRegularPost() {

        if (!canContinuePublishing()) {
            return;
        }

        tvUploadStatus.setText(
                "Đang đăng bài viết..."
        );

        progressUpload.setProgress(90);

        progressUpload.setIndeterminate(true);

        ApiService.RegularPostCreateRequest request =
                new ApiService.RegularPostCreateRequest(

                        publishingCaption,

                        publishingPrivacy,

                        new ArrayList<>(uploadedMedia)
                );

        currentPublishCall =
                publishApiService.createRegularPost(
                        request
                );

        currentPublishCall.enqueue(

                new Callback<ApiService.RegularPostCreateResponse>() {

                    @Override
                    public void onResponse(
                            Call<ApiService.RegularPostCreateResponse> call,
                            Response<ApiService.RegularPostCreateResponse> response
                    ) {

                        if (call != currentPublishCall
                                || call.isCanceled()
                                || !canContinuePublishing()) {
                            return;
                        }

                        currentPublishCall = null;

                        if (response.code() == 401) {

                            setPublishingState(false);

                            SessionManager.redirectToLogin(
                                    CreateRegularPostActivity.this
                            );

                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            handlePublishFailure(
                                    "Đăng bài thất bại. HTTP "
                                            + response.code()
                            );

                            return;
                        }

                        ApiService.RegularPostCreateResponse result =
                                response.body();

                        if (result.post_id <= 0) {

                            handlePublishFailure(
                                    "Không nhận được ID bài viết"
                            );

                            return;
                        }

                        progressUpload.setIndeterminate(false);

                        progressUpload.setProgress(100);

                        Toast.makeText(
                                CreateRegularPostActivity.this,
                                "Đăng bài viết thành công",
                                Toast.LENGTH_SHORT
                        ).show();

                        Intent resultIntent = new Intent();

                        resultIntent.putExtra(
                                "POST_ID",
                                result.post_id
                        );

                        setResult(
                                RESULT_OK,
                                resultIntent
                        );

                        setPublishingState(false);

                        finish();
                    }

                    @Override
                    public void onFailure(
                            Call<ApiService.RegularPostCreateResponse> call,
                            Throwable t
                    ) {

                        if (call != currentPublishCall
                                || call.isCanceled()
                                || !canContinuePublishing()) {
                            return;
                        }

                        currentPublishCall = null;

                        handlePublishFailure(
                                "Chưa xác nhận được kết quả đăng bài. "
                                        + "Hãy kiểm tra trang cá nhân trước khi thử lại."
                        );
                    }
                }
        );
    }


// =====================================================
// CẬP NHẬT TRẠNG THÁI ĐĂNG BÀI
// =====================================================

    private void setPublishingState(boolean publishing) {

        isPublishing = publishing;

        layoutUploadProgress.setVisibility(
                publishing ? View.VISIBLE : View.GONE
        );

        edtCaption.setEnabled(!publishing);

        mediaAdapter.setActionsEnabled(!publishing);

        btnPublish.setText(
                publishing ? "Đang đăng..." : "Đăng"
        );

        if (!publishing) {

            progressUpload.setIndeterminate(false);

            progressUpload.setProgress(0);
        }

        updateComposerUI();
    }


    // =====================================================
    // XỬ LÝ ĐĂNG BÀI THẤT BẠI
    // =====================================================

    private void handlePublishFailure(String message) {

        setPublishingState(false);

        uploadedMedia.clear();

        publishingMedia.clear();

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();

        // Không xóa caption
        // Không xóa danh sách media người dùng chọn
        // Không thay đổi selectedPrivacy
    }

    // =====================================================
    // 18. XỬ LÝ QUAY LẠI
    // =====================================================

    private void handleBack() {

        if (isPublishing) {

            Toast.makeText(
                    this,
                    "Đang đăng bài, vui lòng chờ",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        boolean hasDraft =
                !edtCaption.getText()
                        .toString()
                        .trim()
                        .isEmpty()
                        || !selectedMedia.isEmpty();

        if (!hasDraft) {

            finish();

            return;
        }

        new AlertDialog.Builder(this)

                .setTitle("Hủy bài viết?")

                .setMessage(
                        "Nội dung và ảnh/video đã chọn "
                                + "sẽ không được lưu."
                )

                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )

                .setPositiveButton(
                        "Hủy bài viết",
                        (dialog, which) -> finish()
                )

                .show();
    }

    // =====================================================
    // 19. LƯU TRẠNG THÁI TẠM
    // =====================================================

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {

        ArrayList<String> mediaUris = new ArrayList<>();

        for (SelectedPostMedia media : selectedMedia) {

            mediaUris.add(
                    media.getUri().toString()
            );
        }

        outState.putStringArrayList(
                STATE_MEDIA_URIS,
                mediaUris
        );

        outState.putString(
                STATE_CAPTION,
                edtCaption == null
                        ? ""
                        : edtCaption.getText().toString()
        );
        outState.putString(
                STATE_PRIVACY,
                selectedPrivacy
        );
        super.onSaveInstanceState(outState);
    }

    private void restoreDraft(Bundle savedInstanceState) {

        if (savedInstanceState == null) {
            return;
        }

        // Khôi phục quyền xem đã chọn
        String savedPrivacy = savedInstanceState.getString(
                STATE_PRIVACY,
                "ONLY_ME"
        );

        selectedPrivacy = isValidPrivacy(savedPrivacy)
                ? savedPrivacy
                : "ONLY_ME";

        String caption = savedInstanceState.getString(
                STATE_CAPTION,
                ""
        );

        edtCaption.setText(caption);

        ArrayList<String> mediaUris =
                savedInstanceState.getStringArrayList(
                        STATE_MEDIA_URIS
                );

        if (mediaUris == null) {
            return;
        }

        for (String uriString : mediaUris) {

            if (selectedMedia.size() >= MAX_MEDIA_COUNT) {
                break;
            }

            Uri uri = Uri.parse(uriString);

            if (containsUri(uri)) {
                continue;
            }

            SelectedPostMedia media = readMediaInfo(uri);

            if (media != null) {
                selectedMedia.add(media);
            }
        }

        mediaAdapter.setItems(selectedMedia);
    }

    // =====================================================
    // 20. GIẢI PHÓNG TÀI NGUYÊN
    // =====================================================

    @Override
    protected void onDestroy() {

        if (profileCall != null) {

            profileCall.cancel();

            profileCall = null;
        }

        if (currentUploadCall != null) {

            currentUploadCall.cancel();

            currentUploadCall = null;
        }

        if (currentPublishCall != null) {

            currentPublishCall.cancel();

            currentPublishCall = null;
        }

        super.onDestroy();
    }
}


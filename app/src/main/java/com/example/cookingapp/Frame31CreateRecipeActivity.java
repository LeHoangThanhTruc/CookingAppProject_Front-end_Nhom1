
package com.example.cookingapp;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;

import java.util.Locale;
import android.view.LayoutInflater;

import java.util.ArrayList;
import java.util.List;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.UUID;

import android.widget.ProgressBar;
import android.content.pm.ActivityInfo;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.IdentityHashMap;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okio.BufferedSink;

import androidx.recyclerview.widget.GridLayoutManager;

public class Frame31CreateRecipeActivity extends AppCompatActivity {

    // ==================================================
    // 1. CÁC HẰNG SỐ
    // ==================================================

    private static final int MAX_RECIPE_NAME_LENGTH = 150;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;

    private static final long MAX_IMAGE_SIZE =
            8L * 1024 * 1024;

    private static final String STATE_COVER_URI =
            "recipe_cover_uri";

    private static final String STATE_DIFFICULTY =
            "recipe_difficulty";

    private static final String STATE_TIME_UNIT =
            "recipe_time_unit";
    private static final int MAX_INGREDIENTS = 50;
    private static final int MAX_INGREDIENT_MEDIA = 10;
    private static final int MAX_RECIPE_STEPS = 30;

    private static final int MAX_STEP_MEDIA = 10;

    private static final int MAX_STEP_INSTRUCTION_LENGTH = 2000;

    private static final String STATE_RECIPE_STEPS =
            "recipe_steps";

    private static final String STATE_PENDING_STEP_ID =
            "pending_step_id";

    private static final long MAX_VIDEO_SIZE =
            50L * 1024 * 1024;
    private static final long MAX_TOTAL_MEDIA_SIZE =
            200L * 1024 * 1024;

    private static final String STATE_RECIPE_PRIVACY =
            "recipe_privacy";

    private static final String STATE_INGREDIENT_MEDIA =
            "recipe_ingredient_media";



    private static final String STATE_INGREDIENT_NAMES =
            "recipe_ingredient_names";

    private static final String STATE_INGREDIENT_AMOUNTS =
            "recipe_ingredient_amounts";

    private static final String STATE_INGREDIENT_UNITS =
            "recipe_ingredient_units";
    // ==================================================
    // 2. KHAI BÁO VIEW
    // ==================================================

    private EditText inputRecipeName;
    private EditText inputRecipeDescription;
    private EditText inputRecipeServings;
    private EditText inputRecipeServingsTo;
    private EditText inputRecipeCookingTime;

    private Spinner spinnerRecipeTimeUnit;

    private TextView tvRecipeDescriptionCount;

    private View layoutRecipeCover;
    private ImageView imgRecipeCoverPreview;
    private LinearLayout layoutRecipeCoverPlaceholder;
    private TextView btnRemoveRecipeCover;

    private TextView btnRecipeDifficultyEasy;
    private TextView btnRecipeDifficultyMedium;
    private TextView btnRecipeDifficultyHard;

    private View btnBackRecipe;
    private TextView btnNextRecipe;
    // Danh sách nguyên liệu
    private LinearLayout containerRecipeIngredients;

    private TextView tvRecipeIngredientCount;

    private TextView btnAddRecipeIngredient;
    // Media minh họa nguyên liệu
    private TextView tvRecipeIngredientMediaCount;

    private RecyclerView rvRecipeIngredientMedia;

    private TextView btnAddIngredientImages;

    private TextView btnAddIngredientVideos;
    // Các bước thực hiện
    private LinearLayout containerRecipeSteps;

    private TextView tvRecipeStepCount;

    private TextView btnAddRecipeStep;
    private LinearLayout layoutRecipeUploadProgress;

    private TextView tvRecipeUploadStatus;

    private ProgressBar progressRecipeUpload;

    // ==================================================
    // 3. DỮ LIỆU CÔNG THỨC
    // ==================================================

    private Uri selectedCoverUri;

    private String selectedDifficulty = "Dễ";

    private final String[] cookingTimeUnits = {
            "phút",
            "giờ"
    };

    private ActivityResultLauncher<String> coverPicker;

    private final ArrayList<SelectedPostMedia>
            ingredientMediaList = new ArrayList<>();

    private CreatePostMediaAdapter ingredientMediaAdapter;

    private ActivityResultLauncher<String>
            ingredientImagePicker;

    private ActivityResultLauncher<String>
            ingredientVideoPicker;

    private final ArrayList<RecipeStepRow>
            recipeStepRows = new ArrayList<>();

    private ActivityResultLauncher<String>
            stepImagePicker;

    private ActivityResultLauncher<String>
            stepVideoPicker;

    private String pendingStepId;
    private String selectedPrivacy = "ONLY_ME";

    private ActivityResultLauncher<Intent> privacyLauncher;

    private boolean isSelectingPrivacy = false;
    // ==================================================
    // QUẢN LÝ QUÁ TRÌNH ĐĂNG CÔNG THỨC
    // ==================================================

    private boolean isPublishing = false;

    private String publishingToken;

    private ApiService publishApiService;

    private Call<RecipeUploadResponse> currentUploadCall;

    private Call<CreateRecipeResponse> currentPublishCall;

    private CreateRecipeRequest publishingRequest;

    private final List<RecipeUploadTask> publishingTasks =
            new ArrayList<>();

    private long totalPublishingBytes = 0;

    private long uploadedPublishingBytes = 0;

    private int previousRequestedOrientation;

    private final IdentityHashMap<View, Boolean>
            publishingViewStates = new IdentityHashMap<>();

    private static class RecipeUploadTask {

        final SelectedPostMedia media;

        final String label;

        final int stepIndex;

        final boolean isCover;

        RecipeUploadTask(
                SelectedPostMedia media,
                String label,
                int stepIndex,
                boolean isCover
        ) {

            this.media = media;

            this.label = label;

            this.stepIndex = stepIndex;

            this.isCover = isCover;
        }
    }
    private static class RecipeStepRow {

        String id;

        View rootView;

        TextView tvStepNumber;

        View btnRemoveStep;

        EditText inputInstruction;

        TextView tvInstructionCount;

        TextView tvMediaCount;

        RecyclerView rvMedia;

        TextView btnAddImages;

        TextView btnAddVideos;

        CreatePostMediaAdapter mediaAdapter;

        final ArrayList<SelectedPostMedia> mediaList =
                new ArrayList<>();
    }
    // ==================================================
    // 4. KHỞI TẠO ACTIVITY
    // ==================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        setContentView(
                R.layout.activity_frame_31_create_recipe
        );

        initViews();

        setupCoverPicker();

        // Khởi tạo media nguyên liệu
        setupIngredientMediaPickers();

        setupIngredientMediaRecyclerView();

        setupStepMediaPickers();

        setupPrivacyPicker();

        setupTimeUnitSpinner();

        setupDescriptionCounter();

        setupEvents();

        setupBackNavigation();

        // Khôi phục dữ liệu công thức
        restoreRecipeState(savedInstanceState);

        restoreIngredientState(savedInstanceState);

        restoreIngredientMediaState(savedInstanceState);

        restoreRecipeStepState(savedInstanceState);

        updateCoverUI();

        updateDifficultyUI();

        updateDescriptionCounter();
    }

    // ==================================================
    // 5. ÁNH XẠ VIEW
    // ==================================================

    private void initViews() {

        inputRecipeName =
                findViewById(R.id.input_recipe_name);

        inputRecipeDescription =
                findViewById(R.id.input_recipe_description);

        inputRecipeServings =
                findViewById(R.id.inputRecipeServings);

        inputRecipeServingsTo =
                findViewById(R.id.inputRecipeServingsTo);

        inputRecipeCookingTime =
                findViewById(R.id.inputRecipeCookingTime);

        spinnerRecipeTimeUnit =
                findViewById(R.id.spinnerRecipeTimeUnit);

        tvRecipeDescriptionCount =
                findViewById(R.id.tvRecipeDescriptionCount);

        layoutRecipeCover =
                findViewById(R.id.layoutRecipeCover);

        imgRecipeCoverPreview =
                findViewById(R.id.imgRecipeCoverPreview);

        layoutRecipeCoverPlaceholder =
                findViewById(R.id.layoutRecipeCoverPlaceholder);

        btnRemoveRecipeCover =
                findViewById(R.id.btnRemoveRecipeCover);

        btnRecipeDifficultyEasy =
                findViewById(R.id.btnRecipeDifficultyEasy);

        btnRecipeDifficultyMedium =
                findViewById(R.id.btnRecipeDifficultyMedium);

        btnRecipeDifficultyHard =
                findViewById(R.id.btnRecipeDifficultyHard);

        btnBackRecipe =
                findViewById(R.id.button_back_recipe);

        btnNextRecipe =
                findViewById(R.id.button_next_recipe);
        containerRecipeIngredients =
                findViewById(R.id.containerRecipeIngredients);

        tvRecipeIngredientCount =
                findViewById(R.id.tvRecipeIngredientCount);

        btnAddRecipeIngredient =
                findViewById(R.id.btnAddRecipeIngredient);
        tvRecipeIngredientMediaCount =
                findViewById(R.id.tvRecipeIngredientMediaCount);

        rvRecipeIngredientMedia =
                findViewById(R.id.rvRecipeIngredientMedia);

        btnAddIngredientImages =
                findViewById(R.id.btnAddIngredientImages);

        btnAddIngredientVideos =
                findViewById(R.id.btnAddIngredientVideos);
        containerRecipeSteps =
                findViewById(R.id.containerRecipeSteps);

        tvRecipeStepCount =
                findViewById(R.id.tvRecipeStepCount);

        btnAddRecipeStep =
                findViewById(R.id.btnAddRecipeStep);
        layoutRecipeUploadProgress =
                findViewById(R.id.layoutRecipeUploadProgress);

        tvRecipeUploadStatus =
                findViewById(R.id.tvRecipeUploadStatus);

        progressRecipeUpload =
                findViewById(R.id.progressRecipeUpload);
    }

    // ==================================================
    // 6. CHỌN ẢNH BÌA
    // ==================================================

    private void setupCoverPicker() {

        coverPicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {

                    if (uri == null || isPublishing) {
                        return;
                    }

                    if (!validateCoverImage(uri)) {
                        return;
                    }

                    if (!canReadRecipeMedia(uri)) {

                        showToast("Không thể đọc ảnh bìa");

                        return;
                    }

                    selectedCoverUri = uri;

                    updateCoverUI();
                }
        );
    }

    private void openCoverPicker() {

        if (isPublishing) {
            return;
        }

        try {

            coverPicker.launch("*/*");

        } catch (ActivityNotFoundException e) {

            showToast("Không thể mở trình chọn ảnh");
        }
    }

    // ==================================================
    // 7. KIỂM TRA ẢNH BÌA
    // ==================================================

    private boolean validateCoverImage(Uri uri) {

        String mimeType;

        try {
            mimeType = getContentResolver().getType(uri);
        } catch (Exception e) {
            showToast("Không thể đọc thông tin ảnh");
            return false;
        }

        if (mimeType == null) {
            showToast("Không xác định được định dạng ảnh");
            return false;
        }

        mimeType = mimeType.toLowerCase(Locale.ROOT);

        boolean supportedType =
                mimeType.equals("image/jpeg")
                        || mimeType.equals("image/png")
                        || mimeType.equals("image/webp");

        if (!supportedType) {
            showToast("Chỉ hỗ trợ ảnh JPEG, PNG và WebP");
            return false;
        }

        long fileSize = getFileSize(uri);

        if (fileSize <= 0) {
            showToast("Không xác định được dung lượng ảnh");
            return false;
        }

        if (fileSize > MAX_IMAGE_SIZE) {
            showToast("Ảnh bìa không được vượt quá 8 MB");
            return false;
        }

        return true;
    }

    private long getFileSize(Uri uri) {

        try (Cursor cursor = getContentResolver().query(
                uri,
                new String[]{OpenableColumns.SIZE},
                null,
                null,
                null
        )) {

            if (cursor != null && cursor.moveToFirst()) {

                int sizeIndex = cursor.getColumnIndex(
                        OpenableColumns.SIZE
                );

                if (sizeIndex >= 0
                        && !cursor.isNull(sizeIndex)) {

                    return cursor.getLong(sizeIndex);
                }
            }

        } catch (Exception ignored) {
        }

        return -1;
    }

    // ==================================================
    // 8. HIỂN THỊ VÀ XÓA ẢNH BÌA
    // ==================================================

    private void updateCoverUI() {

        if (selectedCoverUri == null) {

            Glide.with(this)
                    .clear(imgRecipeCoverPreview);

            imgRecipeCoverPreview.setImageDrawable(null);

            imgRecipeCoverPreview.setVisibility(View.GONE);

            layoutRecipeCoverPlaceholder.setVisibility(
                    View.VISIBLE
            );

            btnRemoveRecipeCover.setVisibility(View.GONE);

            return;
        }

        imgRecipeCoverPreview.setVisibility(View.VISIBLE);

        layoutRecipeCoverPlaceholder.setVisibility(View.GONE);

        btnRemoveRecipeCover.setVisibility(View.VISIBLE);

        Glide.with(this)
                .load(selectedCoverUri)
                .centerCrop()
                .placeholder(R.drawable.bg_figma_card)
                .into(imgRecipeCoverPreview);
    }

    private void removeCoverImage() {

        selectedCoverUri = null;

        updateCoverUI();
    }

    // ==================================================
    // 9. SPINNER ĐƠN VỊ THỜI GIAN
    // ==================================================

    private void setupTimeUnitSpinner() {

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        cookingTimeUnits
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerRecipeTimeUnit.setAdapter(adapter);

        // Mặc định là phút
        spinnerRecipeTimeUnit.setSelection(0);
    }

    private String getSelectedCookingTimeUnit() {

        Object selectedItem =
                spinnerRecipeTimeUnit.getSelectedItem();

        if (selectedItem == null) {
            return "phút";
        }

        return selectedItem.toString();
    }

    // ==================================================
    // 10. ĐẾM KÝ TỰ MÔ TẢ
    // ==================================================

    private void setupDescriptionCounter() {

        inputRecipeDescription.addTextChangedListener(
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
                        updateDescriptionCounter();
                    }

                    @Override
                    public void afterTextChanged(Editable s) {
                    }
                }
        );
    }

    private void updateDescriptionCounter() {

        int length =
                inputRecipeDescription.getText().length();

        tvRecipeDescriptionCount.setText(
                length + "/" + MAX_DESCRIPTION_LENGTH
        );
    }

    // ==================================================
    // 11. CHỌN ĐỘ KHÓ
    // ==================================================

    private void selectDifficulty(String difficulty) {

        selectedDifficulty = difficulty;

        updateDifficultyUI();
    }

    private void updateDifficultyUI() {

        updateDifficultyButton(
                btnRecipeDifficultyEasy,
                "Dễ".equals(selectedDifficulty)
        );

        updateDifficultyButton(
                btnRecipeDifficultyMedium,
                "Trung bình".equals(selectedDifficulty)
        );

        updateDifficultyButton(
                btnRecipeDifficultyHard,
                "Khó".equals(selectedDifficulty)
        );
    }

    private void updateDifficultyButton(
            TextView button,
            boolean selected
    ) {

        button.setSelected(selected);

        if (selected) {

            button.setBackgroundResource(
                    R.drawable.bg_recipe_chip_selected
            );

            button.setTextColor(
                    ContextCompat.getColor(
                            this,
                            android.R.color.white
                    )
            );

        } else {

            button.setBackgroundResource(
                    R.drawable.bg_recipe_chip_outline
            );

            button.setTextColor(
                    ContextCompat.getColor(
                            this,
                            R.color.panda_green_dark
                    )
            );
        }
    }

    // ==================================================
    // 12. XỬ LÝ SỰ KIỆN
    // ==================================================

    private void setupEvents() {

        layoutRecipeCover.setOnClickListener(
                v -> openCoverPicker()
        );

        btnRemoveRecipeCover.setOnClickListener(
                v -> removeCoverImage()
        );

        btnRecipeDifficultyEasy.setOnClickListener(
                v -> selectDifficulty("Dễ")
        );

        btnRecipeDifficultyMedium.setOnClickListener(
                v -> selectDifficulty("Trung bình")
        );

        btnRecipeDifficultyHard.setOnClickListener(
                v -> selectDifficulty("Khó")
        );

        btnBackRecipe.setOnClickListener(
                v -> handleBack()
        );

        btnNextRecipe.setOnClickListener(
                v -> handleNext()
        );
        btnAddRecipeIngredient.setOnClickListener(
                v -> addIngredientRow("", "", "")
        );
        btnAddIngredientImages.setOnClickListener(
                v -> openIngredientMediaPicker(false)
        );

        btnAddIngredientVideos.setOnClickListener(
                v -> openIngredientMediaPicker(true)
        );
        btnAddRecipeStep.setOnClickListener(
                v -> addRecipeStep(
                        null,
                        "",
                        null
                )
        );
    }

    // ==================================================
    // 13. ĐỌC DỮ LIỆU
    // ==================================================

    private String getRecipeName() {

        return inputRecipeName.getText()
                .toString().trim();
    }

    private String getRecipeDescription() {

        return inputRecipeDescription.getText()
                .toString().trim();
    }

    private int getRecipeServings() {

        return parseInteger(inputRecipeServings);
    }

    private int getRecipeServingsTo() {

        String value = inputRecipeServingsTo
                .getText().toString().trim();

        if (value.isEmpty()) {
            return 0;
        }

        return parseInteger(inputRecipeServingsTo);
    }

    private int getRecipeCookingTime() {

        return parseInteger(inputRecipeCookingTime);
    }

    private int parseInteger(EditText editText) {

        try {

            return Integer.parseInt(
                    editText.getText().toString().trim()
            );

        } catch (NumberFormatException e) {

            return -1;
        }
    }

    // ==================================================
    // 14. KIỂM TRA THÔNG TIN CÔNG THỨC
    // ==================================================

    private boolean validateRecipeInformation() {

        String name = getRecipeName();

        String description = getRecipeDescription();

        int servings = getRecipeServings();

        int servingsTo = getRecipeServingsTo();

        int cookingTime = getRecipeCookingTime();

        // Kiểm tra ảnh bìa
        if (selectedCoverUri == null) {

            showToast("Vui lòng chọn ảnh bìa món ăn");

            return false;
        }

        if (!validateCoverImage(selectedCoverUri)) {
            return false;
        }

        // Kiểm tra tên món ăn
        if (name.isEmpty()) {

            inputRecipeName.setError(
                    "Vui lòng nhập tên món ăn"
            );

            inputRecipeName.requestFocus();

            return false;
        }

        if (name.length() > MAX_RECIPE_NAME_LENGTH) {

            inputRecipeName.setError(
                    "Tên món ăn tối đa 150 ký tự"
            );

            inputRecipeName.requestFocus();

            return false;
        }

        // Kiểm tra mô tả
        if (description.isEmpty()) {

            inputRecipeDescription.setError(
                    "Vui lòng nhập mô tả món ăn"
            );

            inputRecipeDescription.requestFocus();

            return false;
        }

        if (description.length() > MAX_DESCRIPTION_LENGTH) {

            inputRecipeDescription.setError(
                    "Mô tả tối đa 2000 ký tự"
            );

            inputRecipeDescription.requestFocus();

            return false;
        }

        // Kiểm tra khẩu phần tối thiểu
        if (servings <= 0 || servings > 999) {

            inputRecipeServings.setError(
                    "Khẩu phần phải từ 1 đến 999 người"
            );

            inputRecipeServings.requestFocus();

            return false;
        }

        // Kiểm tra khẩu phần tối đa
        String servingsToText =
                inputRecipeServingsTo.getText()
                        .toString().trim();

        if (!servingsToText.isEmpty()
                && (servingsTo < servings
                || servingsTo > 999)) {

            inputRecipeServingsTo.setError(
                    "Khẩu phần tối đa không hợp lệ"
            );

            inputRecipeServingsTo.requestFocus();

            return false;
        }

        // Kiểm tra thời gian nấu
        if (cookingTime <= 0 || cookingTime > 9999) {

            inputRecipeCookingTime.setError(
                    "Vui lòng nhập thời gian nấu hợp lệ"
            );

            inputRecipeCookingTime.requestFocus();

            return false;
        }

        return true;
    }

    // ==================================================
    // 15. XỬ LÝ NÚT TIẾP THEO
    // ==================================================

    private void handleNext() {

        if (isSelectingPrivacy || isPublishing) {

            return;
        }

        if (!validateCompleteRecipe()) {

            return;
        }

        Intent intent = Frame32PrivacyActivity.createIntent(
                this,
                selectedPrivacy
        );

        isSelectingPrivacy = true;

        try {

            privacyLauncher.launch(intent);

        } catch (ActivityNotFoundException e) {

            isSelectingPrivacy = false;

            showToast("Không thể mở màn hình quyền riêng tư");
        }
    }

    // ==================================================
    // 16. XỬ LÝ QUAY LẠI
    // ==================================================

    private void setupBackNavigation() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        handleBack();
                    }
                }
        );
    }
    private boolean hasIngredientDraft() {

        if (containerRecipeIngredients.getChildCount() > 1) {
            return true;
        }

        for (int i = 0;
             i < containerRecipeIngredients.getChildCount();
             i++) {

            View row =
                    containerRecipeIngredients.getChildAt(i);

            EditText inputName =
                    row.findViewById(R.id.inputIngredientName);

            EditText inputAmount =
                    row.findViewById(R.id.inputIngredientAmount);

            EditText inputUnit =
                    row.findViewById(R.id.inputIngredientUnit);

            if (!inputName.getText().toString().trim().isEmpty()
                    || !inputAmount.getText().toString().trim().isEmpty()
                    || !inputUnit.getText().toString().trim().isEmpty()) {

                return true;
            }
        }

        return false;
    }
    private boolean hasRecipeStepDraft() {

        if (recipeStepRows.size() > 1) {

            return true;
        }

        for (RecipeStepRow row : recipeStepRows) {

            boolean hasInstruction =
                    !row.inputInstruction.getText()
                            .toString().trim().isEmpty();

            boolean hasMedia =
                    !row.mediaList.isEmpty();

            if (hasInstruction || hasMedia) {

                return true;
            }
        }

        return false;
    }
    private boolean hasRecipeDraft() {

        return hasRecipeStepDraft()

                || hasIngredientDraft()

                || !ingredientMediaList.isEmpty()

                || selectedCoverUri != null

                || !getRecipeName().isEmpty()

                || !getRecipeDescription().isEmpty()

                || !inputRecipeServings.getText()
                .toString().trim().isEmpty()

                || !inputRecipeServingsTo.getText()
                .toString().trim().isEmpty()

                || !inputRecipeCookingTime.getText()
                .toString().trim().isEmpty()

                || !"Dễ".equals(selectedDifficulty)

                || !"phút".equals(
                getSelectedCookingTimeUnit()
        );
    }

    private void handleBack() {

        if (isPublishing) {

            showToast("Đang đăng công thức, vui lòng chờ");

            return;
        }

        if (!hasRecipeDraft()) {

            finish();

            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Hủy tạo công thức?")
                .setMessage(
                        "Nội dung công thức chưa được đăng. "
                                + "Bạn có muốn hủy không?"
                )
                .setNegativeButton(
                        "Tiếp tục chỉnh sửa",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Hủy công thức",
                        (dialog, which) -> finish()
                )
                .show();
    }

    // ==================================================
    // 17. LƯU VÀ KHÔI PHỤC TRẠNG THÁI
    // ==================================================

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        super.onSaveInstanceState(outState);

        if (selectedCoverUri != null) {

            outState.putString(
                    STATE_COVER_URI,
                    selectedCoverUri.toString()
            );
        }

        outState.putString(
                STATE_DIFFICULTY,
                selectedDifficulty
        );

        outState.putString(
                STATE_RECIPE_PRIVACY,
                selectedPrivacy
        );

        if (spinnerRecipeTimeUnit != null) {

            outState.putInt(
                    STATE_TIME_UNIT,
                    spinnerRecipeTimeUnit.getSelectedItemPosition()
            );
        }

        if (containerRecipeIngredients != null) {

            saveIngredientState(outState);
        }

        saveIngredientMediaState(outState);

        if (containerRecipeSteps != null) {

            saveRecipeStepState(outState);
        }
    }

    private void restoreRecipeState(Bundle savedInstanceState) {

        if (savedInstanceState == null) {
            return;
        }

        String coverUri = savedInstanceState.getString(
                STATE_COVER_URI
        );

        if (coverUri != null && !coverUri.isEmpty()) {

            selectedCoverUri = Uri.parse(coverUri);
        }

        selectedDifficulty =
                savedInstanceState.getString(
                        STATE_DIFFICULTY,
                        "Dễ"
                );
        selectedPrivacy = normalizeRecipePrivacy(
                savedInstanceState.getString(
                        STATE_RECIPE_PRIVACY,
                        "ONLY_ME"
                )
        );

        int timeUnitPosition =
                savedInstanceState.getInt(
                        STATE_TIME_UNIT,
                        0
                );

        if (timeUnitPosition >= 0
                && timeUnitPosition < cookingTimeUnits.length) {

            spinnerRecipeTimeUnit.setSelection(
                    timeUnitPosition
            );
        }
    }
    private void addIngredientRow(
            String name,
            String amount,
            String unit
    ) {

        if (containerRecipeIngredients.getChildCount()
                >= MAX_INGREDIENTS) {

            showToast("Chỉ được thêm tối đa "
                    + MAX_INGREDIENTS + " nguyên liệu");

            return;
        }

        View ingredientView = LayoutInflater.from(this)
                .inflate(
                        R.layout.item_create_recipe_ingredient,
                        containerRecipeIngredients,
                        false
                );

        EditText inputName =
                ingredientView.findViewById(
                        R.id.inputIngredientName
                );

        EditText inputAmount =
                ingredientView.findViewById(
                        R.id.inputIngredientAmount
                );

        EditText inputUnit =
                ingredientView.findViewById(
                        R.id.inputIngredientUnit
                );

        View btnRemove =
                ingredientView.findViewById(
                        R.id.btnRemoveIngredient
                );

        // Tránh Android tự khôi phục sai dữ liệu
        // do các dòng nguyên liệu sử dụng chung ID.
        inputName.setSaveEnabled(false);
        inputAmount.setSaveEnabled(false);
        inputUnit.setSaveEnabled(false);

        inputName.setText(name);
        inputAmount.setText(amount);
        inputUnit.setText(unit);

        btnRemove.setOnClickListener(v ->
                removeIngredientRow(ingredientView)
        );

        containerRecipeIngredients.addView(ingredientView);

        updateIngredientNumbers();
    }
    private void removeIngredientRow(View ingredientView) {

        if (containerRecipeIngredients.getChildCount() <= 1) {

            showToast("Công thức cần ít nhất một nguyên liệu");

            return;
        }

        containerRecipeIngredients.removeView(ingredientView);

        updateIngredientNumbers();
    }
    private void updateIngredientNumbers() {

        int total =
                containerRecipeIngredients.getChildCount();

        for (int i = 0; i < total; i++) {

            View ingredientView =
                    containerRecipeIngredients.getChildAt(i);

            TextView tvNumber =
                    ingredientView.findViewById(
                            R.id.tvIngredientNumber
                    );

            tvNumber.setText("Nguyên liệu " + (i + 1));

            View btnRemove =
                    ingredientView.findViewById(
                            R.id.btnRemoveIngredient
                    );

            btnRemove.setEnabled(total > 1);

            btnRemove.setAlpha(
                    total > 1 ? 1.0f : 0.35f
            );
        }

        tvRecipeIngredientCount.setText(
                total + "/" + MAX_INGREDIENTS
        );

        boolean canAdd = total < MAX_INGREDIENTS;

        btnAddRecipeIngredient.setEnabled(canAdd);

        btnAddRecipeIngredient.setAlpha(
                canAdd ? 1.0f : 0.5f
        );
    }
    private boolean validateIngredients() {

        int total =
                containerRecipeIngredients.getChildCount();

        if (total < 1 || total > MAX_INGREDIENTS) {

            showToast("Cần từ 1 đến "
                    + MAX_INGREDIENTS + " nguyên liệu");

            return false;
        }

        for (int i = 0; i < total; i++) {

            View ingredientView =
                    containerRecipeIngredients.getChildAt(i);

            EditText inputName =
                    ingredientView.findViewById(
                            R.id.inputIngredientName
                    );

            EditText inputAmount =
                    ingredientView.findViewById(
                            R.id.inputIngredientAmount
                    );

            EditText inputUnit =
                    ingredientView.findViewById(
                            R.id.inputIngredientUnit
                    );

            String name =
                    inputName.getText().toString().trim();

            String amountText =
                    inputAmount.getText().toString().trim();

            String unit =
                    inputUnit.getText().toString().trim();

            // Kiểm tra tên nguyên liệu
            if (name.isEmpty() || name.length() > 150) {

                inputName.setError(
                        "Vui lòng nhập tên nguyên liệu hợp lệ"
                );

                inputName.requestFocus();

                return false;
            }

            // Kiểm tra số lượng
            double amount;

            try {

                amount = Double.parseDouble(
                        amountText.replace(',', '.')
                );

            } catch (NumberFormatException e) {

                inputAmount.setError(
                        "Vui lòng nhập số lượng hợp lệ"
                );

                inputAmount.requestFocus();

                return false;
            }

            if (Double.isNaN(amount)
                    || Double.isInfinite(amount)
                    || amount <= 0) {

                inputAmount.setError(
                        "Số lượng phải lớn hơn 0"
                );

                inputAmount.requestFocus();

                return false;
            }

            // Kiểm tra đơn vị
            if (unit.isEmpty() || unit.length() > 30) {

                inputUnit.setError(
                        "Vui lòng nhập đơn vị hợp lệ"
                );

                inputUnit.requestFocus();

                return false;
            }
        }

        return true;
    }
    private List<RecipeIngredientDraft> collectIngredients() {

        List<RecipeIngredientDraft> ingredients =
                new ArrayList<>();

        int total =
                containerRecipeIngredients.getChildCount();

        for (int i = 0; i < total; i++) {

            View ingredientView =
                    containerRecipeIngredients.getChildAt(i);

            EditText inputName =
                    ingredientView.findViewById(
                            R.id.inputIngredientName
                    );

            EditText inputAmount =
                    ingredientView.findViewById(
                            R.id.inputIngredientAmount
                    );

            EditText inputUnit =
                    ingredientView.findViewById(
                            R.id.inputIngredientUnit
                    );

            String name =
                    inputName.getText().toString().trim();

            double amount = Double.parseDouble(
                    inputAmount.getText()
                            .toString()
                            .trim()
                            .replace(',', '.')
            );

            String unit =
                    inputUnit.getText().toString().trim();

            ingredients.add(
                    new RecipeIngredientDraft(
                            name,
                            amount,
                            unit
                    )
            );
        }

        return ingredients;
    }
    private void saveIngredientState(Bundle outState) {

        ArrayList<String> names = new ArrayList<>();
        ArrayList<String> amounts = new ArrayList<>();
        ArrayList<String> units = new ArrayList<>();

        for (int i = 0;
             i < containerRecipeIngredients.getChildCount();
             i++) {

            View row =
                    containerRecipeIngredients.getChildAt(i);

            EditText inputName =
                    row.findViewById(R.id.inputIngredientName);

            EditText inputAmount =
                    row.findViewById(R.id.inputIngredientAmount);

            EditText inputUnit =
                    row.findViewById(R.id.inputIngredientUnit);

            names.add(inputName.getText().toString());

            amounts.add(inputAmount.getText().toString());

            units.add(inputUnit.getText().toString());
        }

        outState.putStringArrayList(
                STATE_INGREDIENT_NAMES,
                names
        );

        outState.putStringArrayList(
                STATE_INGREDIENT_AMOUNTS,
                amounts
        );

        outState.putStringArrayList(
                STATE_INGREDIENT_UNITS,
                units
        );
    }
    private void restoreIngredientState(
            Bundle savedInstanceState
    ) {

        containerRecipeIngredients.removeAllViews();

        if (savedInstanceState != null) {

            ArrayList<String> names =
                    savedInstanceState.getStringArrayList(
                            STATE_INGREDIENT_NAMES
                    );

            ArrayList<String> amounts =
                    savedInstanceState.getStringArrayList(
                            STATE_INGREDIENT_AMOUNTS
                    );

            ArrayList<String> units =
                    savedInstanceState.getStringArrayList(
                            STATE_INGREDIENT_UNITS
                    );

            if (names != null
                    && amounts != null
                    && units != null) {

                int total = Math.min(
                        names.size(),
                        Math.min(
                                amounts.size(),
                                units.size()
                        )
                );

                total = Math.min(total, MAX_INGREDIENTS);

                for (int i = 0; i < total; i++) {

                    addIngredientRow(
                            names.get(i),
                            amounts.get(i),
                            units.get(i)
                    );
                }
            }
        }

        // Mặc định hiển thị một nguyên liệu trống
        if (containerRecipeIngredients.getChildCount() == 0) {

            addIngredientRow("", "", "");
        }

        updateIngredientNumbers();
    }
    private void setupRecipeMediaGrid(
            RecyclerView recyclerView,
            CreatePostMediaAdapter adapter
    ) {

        GridLayoutManager layoutManager =
                new GridLayoutManager(this, 2);

        layoutManager.setSpanSizeLookup(
                new GridLayoutManager.SpanSizeLookup() {

                    @Override
                    public int getSpanSize(int position) {

                        // Một media chiếm toàn bộ chiều rộng
                        if (adapter.getItemCount() == 1) {
                            return 2;
                        }

                        // Nhiều media chia thành hai cột
                        return 1;
                    }
                }
        );

        recyclerView.setLayoutManager(layoutManager);

        recyclerView.setHasFixedSize(false);

        recyclerView.setNestedScrollingEnabled(false);

        recyclerView.setItemAnimator(null);

        ViewGroup.LayoutParams params =
                recyclerView.getLayoutParams();

        params.height =
                ViewGroup.LayoutParams.WRAP_CONTENT;

        recyclerView.setLayoutParams(params);
    }
    private void setupIngredientMediaRecyclerView() {

        ingredientMediaAdapter =
                new CreatePostMediaAdapter(
                        new CreatePostMediaAdapter
                                .OnMediaActionListener() {

                            @Override
                            public void onRemoveMedia(
                                    SelectedPostMedia media
                            ) {

                                ingredientMediaList.remove(media);

                                updateIngredientMediaUI();
                            }

                            @Override
                            public void onPreviewMedia(
                                    SelectedPostMedia media
                            ) {

                                previewRecipeMedia(media);
                            }
                        }
                );

        setupRecipeMediaGrid(
                rvRecipeIngredientMedia,
                ingredientMediaAdapter
        );

        rvRecipeIngredientMedia.setNestedScrollingEnabled(false);

        rvRecipeIngredientMedia.setAdapter(
                ingredientMediaAdapter
        );
    }
    private void setupIngredientMediaPickers() {

        ingredientImagePicker = registerForActivityResult(
                new ActivityResultContracts.GetMultipleContents(),
                uris -> addIngredientMedia(uris, "IMAGE")
        );

        ingredientVideoPicker = registerForActivityResult(
                new ActivityResultContracts.GetMultipleContents(),
                uris -> addIngredientMedia(uris, "VIDEO")
        );
    }

    private void openIngredientMediaPicker(boolean isVideo) {

        if (isPublishing) {
            return;
        }

        if (ingredientMediaList.size()
                >= MAX_INGREDIENT_MEDIA) {

            showToast("Chỉ được thêm tối đa "
                    + MAX_INGREDIENT_MEDIA
                    + " ảnh/video nguyên liệu");

            return;
        }

        try {

            if (isVideo) {

                ingredientVideoPicker.launch("*/*");

            } else {

                ingredientImagePicker.launch("*/*");
            }

        } catch (ActivityNotFoundException e) {

            showToast("Không thể mở trình chọn ảnh/video");
        }
    }

    private String getRecipeMediaFileName(Uri uri) {

        try (Cursor cursor = getContentResolver().query(
                uri,
                new String[]{OpenableColumns.DISPLAY_NAME},
                null,
                null,
                null
        )) {

            if (cursor != null && cursor.moveToFirst()) {

                int nameIndex = cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME
                );

                if (nameIndex >= 0
                        && !cursor.isNull(nameIndex)) {

                    return cursor.getString(nameIndex);
                }
            }

        } catch (Exception ignored) {
        }

        return "recipe_media";
    }
    private SelectedPostMedia buildRecipeMedia(
            Uri uri,
            String expectedType
    ) {

        if (uri == null) {
            return null;
        }

        String mimeType;

        try {

            mimeType = getContentResolver().getType(uri);

        } catch (Exception e) {

            showToast("Không thể đọc thông tin file");

            return null;
        }

        if (mimeType == null) {

            showToast("Không xác định được định dạng file");

            return null;
        }

        mimeType = mimeType.toLowerCase(Locale.ROOT);

        boolean isImage =
                "image/jpeg".equals(mimeType)
                        || "image/png".equals(mimeType)
                        || "image/webp".equals(mimeType);

        boolean isVideo =
                "video/mp4".equals(mimeType);

        if (!isImage && !isVideo) {

            showToast("Định dạng file không được hỗ trợ");

            return null;
        }

        String mediaType = isVideo ? "VIDEO" : "IMAGE";

        if (expectedType != null
                && !expectedType.equals(mediaType)) {

            showToast("Loại media không phù hợp");

            return null;
        }

        long fileSize = getFileSize(uri);

        if (fileSize <= 0) {

            showToast("Không xác định được dung lượng file");

            return null;
        }

        if (isImage && fileSize > MAX_IMAGE_SIZE) {

            showToast("Ảnh không được vượt quá 8 MB");

            return null;
        }

        if (isVideo && fileSize > MAX_VIDEO_SIZE) {

            showToast("Video không được vượt quá 50 MB");

            return null;
        }

        String fileName = getRecipeMediaFileName(uri);

        return new SelectedPostMedia(
                uri,
                mediaType,
                mimeType,
                fileName,
                fileSize
        );
    }
    private boolean containsRecipeMedia(
            List<SelectedPostMedia> mediaList,
            Uri uri
    ) {

        for (SelectedPostMedia media : mediaList) {

            if (media.getUri().equals(uri)) {
                return true;
            }
        }

        return false;
    }

    private void addIngredientMedia(
            List<Uri> uris,
            String expectedType
    ) {

        if (uris == null || uris.isEmpty()) {
            return;
        }

        int addedCount = 0;

        for (Uri uri : uris) {

            if (ingredientMediaList.size()
                    >= MAX_INGREDIENT_MEDIA) {

                showToast("Đã đạt giới hạn "
                        + MAX_INGREDIENT_MEDIA
                        + " ảnh/video nguyên liệu");

                break;
            }

            // Không thêm trùng media trong cùng danh sách
            if (containsRecipeMedia(
                    ingredientMediaList,
                    uri
            )) {
                continue;
            }

            SelectedPostMedia media =
                    buildRecipeMedia(uri, expectedType);

            if (media == null) {
                continue;
            }

            if (!canReadRecipeMedia(uri)) {

                showToast("Không thể đọc file đã chọn");

                continue;
            }

            ingredientMediaList.add(media);

            addedCount++;
        }

        updateIngredientMediaUI();

        if (addedCount > 0) {

            showToast("Đã thêm "
                    + addedCount
                    + " ảnh/video");
        }
    }
    private void updateIngredientMediaUI() {

        int total = ingredientMediaList.size();

        ingredientMediaAdapter.setItems(
                ingredientMediaList
        );

        tvRecipeIngredientMediaCount.setText(
                "Đã chọn "
                        + total
                        + "/"
                        + MAX_INGREDIENT_MEDIA
                        + " ảnh/video"
        );

        rvRecipeIngredientMedia.setVisibility(
                total > 0 ? View.VISIBLE : View.GONE
        );

        boolean canAdd = total < MAX_INGREDIENT_MEDIA;

        btnAddIngredientImages.setEnabled(canAdd);

        btnAddIngredientVideos.setEnabled(canAdd);

        btnAddIngredientImages.setAlpha(
                canAdd ? 1f : 0.5f
        );

        btnAddIngredientVideos.setAlpha(
                canAdd ? 1f : 0.5f
        );
    }
    private void previewRecipeMedia(
            SelectedPostMedia media
    ) {

        if (media == null || media.getUri() == null) {
            return;
        }

        if (media.isVideo()) {

            previewRecipeVideo(media);

        } else {

            previewRecipeImage(media);
        }
    }

    private void previewRecipeImage(
            SelectedPostMedia media
    ) {

        Dialog dialog = new Dialog(this);

        dialog.requestWindowFeature(
                Window.FEATURE_NO_TITLE
        );

        ImageView imageView = new ImageView(this);

        imageView.setLayoutParams(
                new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        imageView.setBackgroundColor(
                android.graphics.Color.BLACK
        );

        imageView.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        Glide.with(this)
                .load(media.getUri())
                .fitCenter()
                .into(imageView);

        imageView.setOnClickListener(
                v -> dialog.dismiss()
        );

        dialog.setContentView(imageView);

        dialog.show();

        Window window = dialog.getWindow();

        if (window != null) {

            window.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
            );
        }
    }

    private void previewRecipeVideo(
            SelectedPostMedia media
    ) {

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

        } catch (ActivityNotFoundException
                 | SecurityException e) {

            showToast("Không thể mở video trên thiết bị");
        }
    }
    private void saveIngredientMediaState(Bundle outState) {

        ArrayList<String> mediaUris = new ArrayList<>();

        for (SelectedPostMedia media : ingredientMediaList) {

            mediaUris.add(
                    media.getUri().toString()
            );
        }

        outState.putStringArrayList(
                STATE_INGREDIENT_MEDIA,
                mediaUris
        );
    }

    private void restoreIngredientMediaState(
            Bundle savedInstanceState
    ) {

        ingredientMediaList.clear();

        if (savedInstanceState != null) {

            ArrayList<String> mediaUris =
                    savedInstanceState.getStringArrayList(
                            STATE_INGREDIENT_MEDIA
                    );

            if (mediaUris != null) {

                for (String uriString : mediaUris) {

                    if (ingredientMediaList.size()
                            >= MAX_INGREDIENT_MEDIA) {
                        break;
                    }

                    if (uriString == null
                            || uriString.isEmpty()) {
                        continue;
                    }

                    Uri uri = Uri.parse(uriString);

                    if (containsRecipeMedia(
                            ingredientMediaList,
                            uri
                    )) {
                        continue;
                    }

                    SelectedPostMedia media =
                            buildRecipeMedia(uri, null);

                    if (media != null) {

                        ingredientMediaList.add(media);
                    }
                }
            }
        }

        updateIngredientMediaUI();
    }
    private void addRecipeStep(
            String stepId,
            String instruction,
            List<SelectedPostMedia> initialMedia
    ) {

        if (recipeStepRows.size() >= MAX_RECIPE_STEPS) {

            showToast("Chỉ được thêm tối đa "
                    + MAX_RECIPE_STEPS + " bước");

            return;
        }

        RecipeStepRow row = new RecipeStepRow();

        row.id = stepId == null
                ? UUID.randomUUID().toString()
                : stepId;

        row.rootView = LayoutInflater.from(this)
                .inflate(
                        R.layout.item_create_recipe_step,
                        containerRecipeSteps,
                        false
                );

        // Ánh xạ View của bước thực hiện
        row.tvStepNumber = row.rootView.findViewById(
                R.id.tvRecipeStepNumber
        );

        row.btnRemoveStep = row.rootView.findViewById(
                R.id.btnRemoveRecipeStep
        );

        row.inputInstruction = row.rootView.findViewById(
                R.id.inputRecipeStepInstruction
        );

        row.tvInstructionCount = row.rootView.findViewById(
                R.id.tvRecipeStepInstructionCount
        );

        row.tvMediaCount = row.rootView.findViewById(
                R.id.tvRecipeStepMediaCount
        );

        row.rvMedia = row.rootView.findViewById(
                R.id.rvRecipeStepMedia
        );

        row.btnAddImages = row.rootView.findViewById(
                R.id.btnAddStepImages
        );

        row.btnAddVideos = row.rootView.findViewById(
                R.id.btnAddStepVideos
        );

        // Tránh Android khôi phục nhầm các View trùng ID
        row.rootView.setSaveFromParentEnabled(false);

        row.inputInstruction.setText(instruction);

        if (initialMedia != null) {

            row.mediaList.addAll(initialMedia);
        }

        // Khởi tạo Adapter riêng cho bước này
        row.mediaAdapter = new CreatePostMediaAdapter(
                new CreatePostMediaAdapter
                        .OnMediaActionListener() {

                    @Override
                    public void onRemoveMedia(
                            SelectedPostMedia media
                    ) {

                        row.mediaList.remove(media);

                        updateStepMediaUI(row);
                    }

                    @Override
                    public void onPreviewMedia(
                            SelectedPostMedia media
                    ) {

                        previewRecipeMedia(media);
                    }
                }
        );

        setupRecipeMediaGrid(
                row.rvMedia,
                row.mediaAdapter
        );

        row.rvMedia.setNestedScrollingEnabled(false);

        row.rvMedia.setAdapter(row.mediaAdapter);

        // Đếm ký tự nội dung hướng dẫn
        row.inputInstruction.addTextChangedListener(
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

                        updateStepInstructionCount(row);
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );

        // Sự kiện xóa bước
        row.btnRemoveStep.setOnClickListener(
                v -> removeRecipeStep(row)
        );

        // Sự kiện chọn ảnh
        row.btnAddImages.setOnClickListener(
                v -> openStepMediaPicker(row, false)
        );

        // Sự kiện chọn video
        row.btnAddVideos.setOnClickListener(
                v -> openStepMediaPicker(row, true)
        );

        recipeStepRows.add(row);

        containerRecipeSteps.addView(row.rootView);

        updateStepInstructionCount(row);

        updateStepMediaUI(row);

        updateRecipeStepNumbers();
    }
    private void removeRecipeStep(RecipeStepRow row) {

        if (recipeStepRows.size() <= 1) {

            showToast("Công thức cần ít nhất một bước");

            return;
        }

        boolean hasContent =
                !row.inputInstruction.getText()
                        .toString().trim().isEmpty()

                        || !row.mediaList.isEmpty();

        if (!hasContent) {

            deleteRecipeStepRow(row);

            return;
        }

        new AlertDialog.Builder(this)

                .setTitle("Xóa bước thực hiện?")

                .setMessage(
                        "Nội dung hướng dẫn và ảnh/video "
                                + "của bước này sẽ bị xóa."
                )

                .setNegativeButton("Hủy", null)

                .setPositiveButton(
                        "Xóa",
                        (dialog, which) ->
                                deleteRecipeStepRow(row)
                )

                .show();
    }

    private void deleteRecipeStepRow(RecipeStepRow row) {

        if (recipeStepRows.size() <= 1
                || !recipeStepRows.contains(row)) {

            return;
        }

        if (row.id.equals(pendingStepId)) {

            pendingStepId = null;
        }

        row.rvMedia.setAdapter(null);

        row.mediaList.clear();

        recipeStepRows.remove(row);

        containerRecipeSteps.removeView(row.rootView);

        updateRecipeStepNumbers();
    }
    private void updateRecipeStepNumbers() {

        int total = recipeStepRows.size();

        for (int i = 0; i < total; i++) {

            RecipeStepRow row = recipeStepRows.get(i);

            row.tvStepNumber.setText(
                    "Bước " + (i + 1)
            );

            row.btnRemoveStep.setEnabled(total > 1);

            row.btnRemoveStep.setAlpha(
                    total > 1 ? 1f : 0.35f
            );
        }

        tvRecipeStepCount.setText(
                total + "/" + MAX_RECIPE_STEPS + " bước"
        );

        boolean canAdd = total < MAX_RECIPE_STEPS;

        btnAddRecipeStep.setEnabled(canAdd);

        btnAddRecipeStep.setAlpha(
                canAdd ? 1f : 0.5f
        );
    }
    private void updateStepInstructionCount(
            RecipeStepRow row
    ) {

        int length =
                row.inputInstruction.getText().length();

        row.tvInstructionCount.setText(
                length + "/" + MAX_STEP_INSTRUCTION_LENGTH
        );
    }
    private void setupStepMediaPickers() {

        stepImagePicker = registerForActivityResult(
                new ActivityResultContracts.GetMultipleContents(),
                uris -> handleStepMediaResult(
                        uris,
                        "IMAGE"
                )
        );

        stepVideoPicker = registerForActivityResult(
                new ActivityResultContracts.GetMultipleContents(),
                uris -> handleStepMediaResult(
                        uris,
                        "VIDEO"
                )
        );
    }
    private RecipeStepRow findRecipeStepById(
            String stepId
    ) {

        if (stepId == null) {

            return null;
        }

        for (RecipeStepRow row : recipeStepRows) {

            if (stepId.equals(row.id)) {

                return row;
            }
        }

        return null;
    }


    private void openStepMediaPicker(
            RecipeStepRow row,
            boolean isVideo
    ) {

        if (isPublishing
                || pendingStepId != null
                || !recipeStepRows.contains(row)) {

            return;
        }

        if (row.mediaList.size() >= MAX_STEP_MEDIA) {

            showToast("Mỗi bước chỉ được thêm tối đa "
                    + MAX_STEP_MEDIA
                    + " ảnh/video");

            return;
        }

        // Ghi nhận bước đang được chọn media
        pendingStepId = row.id;

        try {

            if (isVideo) {

                stepVideoPicker.launch("*/*");

            } else {

                stepImagePicker.launch("*/*");
            }

        } catch (ActivityNotFoundException e) {

            pendingStepId = null;

            showToast("Không thể mở trình chọn ảnh/video");
        }
    }
    private void handleStepMediaResult(
            List<Uri> uris,
            String expectedType
    ) {

        String targetStepId = pendingStepId;

        pendingStepId = null;

        RecipeStepRow row =
                findRecipeStepById(targetStepId);

        if (row == null
                || uris == null
                || uris.isEmpty()) {

            return;
        }

        int addedCount = 0;

        for (Uri uri : uris) {

            if (row.mediaList.size() >= MAX_STEP_MEDIA) {

                showToast("Đã đạt giới hạn "
                        + MAX_STEP_MEDIA
                        + " ảnh/video cho bước này");

                break;
            }

            if (containsRecipeMedia(row.mediaList, uri)) {

                continue;
            }

            SelectedPostMedia media =
                    buildRecipeMedia(uri, expectedType);

            if (media == null) {

                continue;
            }

            if (!canReadRecipeMedia(uri)) {

                showToast("Không thể đọc file đã chọn");

                continue;
            }

            row.mediaList.add(media);

            addedCount++;
        }

        updateStepMediaUI(row);

        if (addedCount > 0) {

            showToast("Đã thêm "
                    + addedCount
                    + " ảnh/video");
        }
    }
    private void updateStepMediaUI(RecipeStepRow row) {

        int total = row.mediaList.size();

        row.mediaAdapter.setItems(row.mediaList);

        row.tvMediaCount.setText(
                "Đã chọn "
                        + total
                        + "/"
                        + MAX_STEP_MEDIA
                        + " ảnh/video"
        );

        row.rvMedia.setVisibility(
                total > 0 ? View.VISIBLE : View.GONE
        );

        boolean canAdd = total < MAX_STEP_MEDIA;

        row.btnAddImages.setEnabled(canAdd);

        row.btnAddVideos.setEnabled(canAdd);

        row.btnAddImages.setAlpha(
                canAdd ? 1f : 0.5f
        );

        row.btnAddVideos.setAlpha(
                canAdd ? 1f : 0.5f
        );
    }
    private boolean validateRecipeSteps() {

        int total = recipeStepRows.size();

        if (total < 1 || total > MAX_RECIPE_STEPS) {

            showToast("Cần từ 1 đến "
                    + MAX_RECIPE_STEPS
                    + " bước thực hiện");

            return false;
        }

        for (int i = 0; i < total; i++) {

            RecipeStepRow row = recipeStepRows.get(i);

            String instruction =
                    row.inputInstruction.getText()
                            .toString().trim();

            if (instruction.isEmpty()) {

                row.inputInstruction.setError(
                        "Vui lòng nhập nội dung bước "
                                + (i + 1)
                );

                row.inputInstruction.requestFocus();

                return false;
            }

            if (instruction.length()
                    > MAX_STEP_INSTRUCTION_LENGTH) {

                row.inputInstruction.setError(
                        "Nội dung tối đa 2000 ký tự"
                );

                row.inputInstruction.requestFocus();

                return false;
            }

            if (row.mediaList.size() > MAX_STEP_MEDIA) {

                showToast("Bước "
                        + (i + 1)
                        + " vượt quá giới hạn media");

                return false;
            }
        }

        return true;
    }
    private List<RecipeStepDraft> collectRecipeSteps() {

        List<RecipeStepDraft> steps = new ArrayList<>();

        for (int i = 0; i < recipeStepRows.size(); i++) {

            RecipeStepRow row = recipeStepRows.get(i);

            String instruction =
                    row.inputInstruction.getText()
                            .toString().trim();

            steps.add(
                    new RecipeStepDraft(
                            i + 1,
                            instruction,
                            row.mediaList
                    )
            );
        }

        return steps;
    }
    private void saveRecipeStepState(Bundle outState) {

        ArrayList<Bundle> savedSteps = new ArrayList<>();

        for (RecipeStepRow row : recipeStepRows) {

            Bundle stepBundle = new Bundle();

            stepBundle.putString(
                    "id",
                    row.id
            );

            stepBundle.putString(
                    "instruction",
                    row.inputInstruction.getText().toString()
            );

            ArrayList<String> mediaUris = new ArrayList<>();

            for (SelectedPostMedia media : row.mediaList) {

                mediaUris.add(
                        media.getUri().toString()
                );
            }

            stepBundle.putStringArrayList(
                    "media_uris",
                    mediaUris
            );

            savedSteps.add(stepBundle);
        }

        outState.putParcelableArrayList(
                STATE_RECIPE_STEPS,
                savedSteps
        );

        outState.putString(
                STATE_PENDING_STEP_ID,
                pendingStepId
        );
    }
    @SuppressWarnings("deprecation")
    private void restoreRecipeStepState(
            Bundle savedInstanceState
    ) {

        recipeStepRows.clear();

        containerRecipeSteps.removeAllViews();

        if (savedInstanceState != null) {

            ArrayList<Bundle> savedSteps =
                    savedInstanceState.getParcelableArrayList(
                            STATE_RECIPE_STEPS
                    );

            if (savedSteps != null) {

                for (Bundle stepBundle : savedSteps) {

                    if (recipeStepRows.size()
                            >= MAX_RECIPE_STEPS) {

                        break;
                    }

                    if (stepBundle == null) {

                        continue;
                    }

                    String stepId =
                            stepBundle.getString("id");

                    String instruction =
                            stepBundle.getString(
                                    "instruction",
                                    ""
                            );

                    ArrayList<SelectedPostMedia> mediaList =
                            new ArrayList<>();

                    ArrayList<String> mediaUris =
                            stepBundle.getStringArrayList(
                                    "media_uris"
                            );

                    if (mediaUris != null) {

                        for (String uriString : mediaUris) {

                            if (mediaList.size()
                                    >= MAX_STEP_MEDIA) {

                                break;
                            }

                            if (uriString == null
                                    || uriString.isEmpty()) {

                                continue;
                            }

                            Uri uri = Uri.parse(uriString);

                            if (containsRecipeMedia(
                                    mediaList,
                                    uri
                            )) {

                                continue;
                            }

                            SelectedPostMedia media =
                                    buildRecipeMedia(
                                            uri,
                                            null
                                    );

                            if (media != null) {

                                mediaList.add(media);
                            }
                        }
                    }

                    addRecipeStep(
                            stepId,
                            instruction,
                            mediaList
                    );
                }
            }

            pendingStepId =
                    savedInstanceState.getString(
                            STATE_PENDING_STEP_ID
                    );

            if (findRecipeStepById(pendingStepId) == null) {

                pendingStepId = null;
            }
        }

        // Mặc định luôn có một bước trống
        if (recipeStepRows.isEmpty()) {

            addRecipeStep(
                    null,
                    "",
                    null
            );
        }

        updateRecipeStepNumbers();
    }
    private boolean canReadRecipeMedia(Uri uri) {

        if (uri == null) {
            return false;
        }

        try (java.io.InputStream inputStream =
                     getContentResolver().openInputStream(uri)) {

            return inputStream != null
                    && inputStream.read() != -1;

        } catch (Exception e) {

            return false;
        }
    }
    private long validateSelectedRecipeMedia(
            SelectedPostMedia media
    ) {

        if (media == null || media.getUri() == null) {

            showToast("Media không hợp lệ");

            return -1;
        }

        if (!canReadRecipeMedia(media.getUri())) {

            showToast("Không thể đọc file: "
                    + media.getFileName());

            return -1;
        }

        SelectedPostMedia checkedMedia =
                buildRecipeMedia(
                        media.getUri(),
                        media.getMediaType()
                );

        if (checkedMedia == null) {

            return -1;
        }

        return checkedMedia.getFileSize();
    }
    private boolean validateTotalRecipeMedia() {

        // Kiểm tra ảnh bìa
        if (!canReadRecipeMedia(selectedCoverUri)) {

            showToast("Không thể đọc ảnh bìa món ăn");

            return false;
        }

        long totalSize = getFileSize(selectedCoverUri);

        if (totalSize <= 0 || totalSize > MAX_IMAGE_SIZE) {

            showToast("Dung lượng ảnh bìa không hợp lệ");

            return false;
        }

        // Kiểm tra số lượng media nguyên liệu
        if (ingredientMediaList.size()
                > MAX_INGREDIENT_MEDIA) {

            showToast("Vượt quá giới hạn media nguyên liệu");

            return false;
        }

        // Kiểm tra media nguyên liệu
        for (SelectedPostMedia media : ingredientMediaList) {

            long fileSize =
                    validateSelectedRecipeMedia(media);

            if (fileSize <= 0) {

                return false;
            }

            totalSize += fileSize;

            if (totalSize > MAX_TOTAL_MEDIA_SIZE) {

                showToast("Tổng dung lượng media vượt quá 200 MB");

                return false;
            }
        }

        // Kiểm tra media của từng bước thực hiện
        for (RecipeStepRow row : recipeStepRows) {

            for (SelectedPostMedia media : row.mediaList) {

                long fileSize =
                        validateSelectedRecipeMedia(media);

                if (fileSize <= 0) {

                    return false;
                }

                totalSize += fileSize;

                if (totalSize > MAX_TOTAL_MEDIA_SIZE) {

                    showToast("Tổng dung lượng media vượt quá 200 MB");

                    return false;
                }
            }
        }

        return true;
    }
    private boolean validateCompleteRecipe() {

        if (!validateRecipeInformation()) {

            return false;
        }

        if (!validateIngredients()) {

            return false;
        }

        if (!validateRecipeSteps()) {

            return false;
        }

        if (!validateTotalRecipeMedia()) {

            return false;
        }

        return true;
    }
    private String normalizeRecipePrivacy(String privacy) {

        if ("PUBLIC".equals(privacy)) {

            return "PUBLIC";
        }

        if ("FRIENDS".equals(privacy)) {

            return "FRIENDS";
        }

        return "ONLY_ME";
    }
    private void setupPrivacyPicker() {

        privacyLauncher = registerForActivityResult(

                new ActivityResultContracts
                        .StartActivityForResult(),

                result -> {

                    isSelectingPrivacy = false;

                    if (result.getResultCode() != RESULT_OK
                            || result.getData() == null) {

                        return;
                    }

                    String privacy = result.getData()
                            .getStringExtra(
                                    Frame32PrivacyActivity.EXTRA_PRIVACY
                            );

                    selectedPrivacy =
                            normalizeRecipePrivacy(privacy);

                    handleRecipePrivacyConfirmed();
                }
        );
    }
    private RecipeDraft collectRecipeDraft() {

        return new RecipeDraft(

                getRecipeName(),

                getRecipeDescription(),

                selectedCoverUri,

                getRecipeServings(),

                getRecipeServingsTo(),

                getRecipeCookingTime(),

                getSelectedCookingTimeUnit(),

                selectedDifficulty,

                selectedPrivacy,

                collectIngredients(),

                ingredientMediaList,

                collectRecipeSteps()
        );
    }
    private void handleRecipePrivacyConfirmed() {

        if (isPublishing) {

            return;
        }

        if (!validateCompleteRecipe()) {

            return;
        }

        startPublishingRecipe();
    }
    // ==================================================
    // KHỞI TẠO QUÁ TRÌNH ĐĂNG CÔNG THỨC
    // ==================================================

    private void startPublishingRecipe() {

        if (isPublishing) {

            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {

            return;
        }

        publishingTasks.clear();

        totalPublishingBytes = 0;

        uploadedPublishingBytes = 0;

        // Tạo Request chứa thông tin công thức
        publishingRequest = new CreateRecipeRequest();

        publishingRequest.title = getRecipeName();

        publishingRequest.description =
                getRecipeDescription();

        publishingRequest.servings =
                getRecipeServings();

        publishingRequest.servings_to =
                getRecipeServingsTo();

        publishingRequest.cooking_time =
                getRecipeCookingTime();

        publishingRequest.cooking_time_unit =
                getSelectedCookingTimeUnit();

        publishingRequest.difficulty =
                selectedDifficulty;

        publishingRequest.privacy =
                selectedPrivacy;

        // ==========================================
        // 1. CHUẨN BỊ ẢNH BÌA
        // ==========================================

        SelectedPostMedia coverMedia =
                buildRecipeMedia(
                        selectedCoverUri,
                        "IMAGE"
                );

        if (coverMedia == null) {

            showToast("Không thể đọc ảnh bìa");

            return;
        }

        publishingTasks.add(
                new RecipeUploadTask(
                        coverMedia,
                        "Ảnh bìa",
                        -1,
                        true
                )
        );

        // ==========================================
        // 2. CHUẨN BỊ DANH SÁCH NGUYÊN LIỆU
        // ==========================================

        List<RecipeIngredientDraft> ingredients =
                collectIngredients();

        for (RecipeIngredientDraft ingredient : ingredients) {

            publishingRequest.ingredients.add(

                    new CreateRecipeRequest.IngredientInput(
                            ingredient.getName(),
                            ingredient.getAmount(),
                            ingredient.getUnit()
                    )
            );
        }

        // ==========================================
        // 3. CHUẨN BỊ MEDIA NGUYÊN LIỆU
        // ==========================================

        for (SelectedPostMedia media : ingredientMediaList) {

            publishingTasks.add(

                    new RecipeUploadTask(
                            media,
                            "Ảnh/video nguyên liệu",
                            -1,
                            false
                    )
            );
        }

        // ==========================================
        // 4. CHUẨN BỊ CÁC BƯỚC THỰC HIỆN
        // ==========================================

        List<RecipeStepDraft> steps =
                collectRecipeSteps();

        for (int i = 0; i < steps.size(); i++) {

            RecipeStepDraft step = steps.get(i);

            CreateRecipeRequest.StepInput stepInput =
                    new CreateRecipeRequest.StepInput(
                            step.getStepNumber(),
                            step.getInstruction()
                    );

            publishingRequest.steps.add(stepInput);

            for (SelectedPostMedia media : step.getMediaList()) {

                publishingTasks.add(

                        new RecipeUploadTask(
                                media,
                                "Ảnh/video bước "
                                        + step.getStepNumber(),
                                i,
                                false
                        )
                );
            }
        }

        // ==========================================
        // 5. TÍNH TỔNG DUNG LƯỢNG UPLOAD
        // ==========================================

        for (RecipeUploadTask task : publishingTasks) {

            long fileSize = task.media.getFileSize();

            if (fileSize <= 0
                    || fileSize >
                    MAX_TOTAL_MEDIA_SIZE - totalPublishingBytes) {

                showToast(
                        "Dung lượng media không hợp lệ "
                                + "hoặc vượt quá 200 MiB"
                );

                publishingTasks.clear();

                publishingRequest = null;

                return;
            }

            totalPublishingBytes += fileSize;
        }

        // ==========================================
        // 6. KHỞI TẠO API
        // ==========================================

        publishingToken =
                SessionManager.getAccessToken(this);

        publishApiService = ApiClient
                .getAuthenticatedClient(this)
                .create(ApiService.class);

        setRecipePublishingState(true);

        progressRecipeUpload.setProgress(0);

        // Bắt đầu upload từ ảnh bìa
        uploadNextRecipeMedia(0);
    }
    // ==================================================
    // KIỂM TRA TRẠNG THÁI REQUEST
    // ==================================================

    private boolean canContinueRecipePublishing() {

        if (isFinishing()
                || isDestroyed()
                || !isPublishing) {

            return false;
        }

        if (!Objects.equals(
                publishingToken,
                SessionManager.getAccessToken(this)
        )) {

            handleRecipePublishFailure(
                    "Phiên đăng nhập đã thay đổi"
            );

            return false;
        }

        return true;
    }
    // ==================================================
    // ĐỌC FILE MEDIA THEO TỪNG KHỐI
    // ==================================================

    private RequestBody createRecipeMediaRequestBody(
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
    // ==================================================
    // UPLOAD LẦN LƯỢT MEDIA CÔNG THỨC
    // ==================================================

    private void uploadNextRecipeMedia(int index) {

        if (!canContinueRecipePublishing()) {

            return;
        }

        int totalMedia = publishingTasks.size();

        // Đã upload toàn bộ media
        if (index >= totalMedia) {

            submitRecipe();

            return;
        }

        RecipeUploadTask task =
                publishingTasks.get(index);

        SelectedPostMedia media = task.media;

        tvRecipeUploadStatus.setText(
                "Đang tải " + task.label
                        + " (" + (index + 1)
                        + "/" + totalMedia + ")"
        );

        progressRecipeUpload.setIndeterminate(false);

        progressRecipeUpload.setProgress(

                (int) (
                        uploadedPublishingBytes * 90
                                / totalPublishingBytes
                )
        );

        RequestBody requestBody =
                createRecipeMediaRequestBody(media);

        MultipartBody.Part filePart =
                MultipartBody.Part.createFormData(
                        "file",
                        media.getFileName(),
                        requestBody
                );

        currentUploadCall =
                publishApiService.uploadRecipeMedia(
                        filePart
                );

        currentUploadCall.enqueue(

                new Callback<RecipeUploadResponse>() {

                    @Override
                    public void onResponse(
                            Call<RecipeUploadResponse> call,
                            Response<RecipeUploadResponse> response
                    ) {

                        if (call != currentUploadCall
                                || call.isCanceled()
                                || !canContinueRecipePublishing()) {

                            return;
                        }

                        currentUploadCall = null;

                        if (response.code() == 401) {

                            handleRecipePublishFailure(
                                    "Phiên đăng nhập đã hết hạn"
                            );

                            SessionManager.redirectToLogin(
                                    Frame31CreateRecipeActivity.this
                            );

                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            handleRecipePublishFailure(
                                    "Không thể tải "
                                            + task.label
                                            + ". HTTP "
                                            + response.code()
                            );

                            return;
                        }

                        RecipeUploadResponse result =
                                response.body();

                        if (result.getMediaUrl() == null
                                || result.getMediaUrl().trim().isEmpty()
                                || !media.getMediaType().equals(
                                result.getMediaType()
                        )) {

                            handleRecipePublishFailure(
                                    "Dữ liệu media trả về không hợp lệ"
                            );

                            return;
                        }

                        // Gắn URL vào đúng vị trí trong Request
                        attachUploadedRecipeMedia(
                                task,
                                result
                        );

                        uploadedPublishingBytes +=
                                media.getFileSize();

                        progressRecipeUpload.setProgress(

                                (int) (
                                        uploadedPublishingBytes * 90
                                                / totalPublishingBytes
                                )
                        );

                        // Upload file tiếp theo
                        uploadNextRecipeMedia(index + 1);
                    }

                    @Override
                    public void onFailure(
                            Call<RecipeUploadResponse> call,
                            Throwable t
                    ) {

                        if (call != currentUploadCall
                                || call.isCanceled()
                                || !canContinueRecipePublishing()) {

                            return;
                        }

                        currentUploadCall = null;

                        android.util.Log.e(
                                "CreateRecipe",
                                "Upload media thất bại",
                                t
                        );

                        handleRecipePublishFailure(
                                "Không thể tải "
                                        + task.label
                                        + ". Vui lòng thử lại."
                        );
                    }
                }
        );
    }
    // ==================================================
    // GẮN MEDIA ĐÃ UPLOAD VÀO REQUEST
    // ==================================================

    private void attachUploadedRecipeMedia(
            RecipeUploadTask task,
            RecipeUploadResponse response
    ) {

        // Ảnh bìa
        if (task.isCover) {

            publishingRequest.cover_image_url =
                    response.getMediaUrl();

            return;
        }

        CreateRecipeRequest.MediaInput mediaInput =
                new CreateRecipeRequest.MediaInput(
                        response.getMediaUrl(),
                        response.getMediaType()
                );

        // Media nguyên liệu
        if (task.stepIndex == -1) {

            publishingRequest.ingredient_media.add(
                    mediaInput
            );

            return;
        }

        // Media của bước thực hiện
        publishingRequest.steps
                .get(task.stepIndex)
                .media_list
                .add(mediaInput);
    }
    // ==================================================
    // GỬI REQUEST TẠO BÀI VIẾT RECIPE
    // ==================================================

    private void submitRecipe() {

        if (!canContinueRecipePublishing()) {

            return;
        }

        tvRecipeUploadStatus.setText(
                "Đang lưu công thức..."
        );

        progressRecipeUpload.setProgress(90);

        progressRecipeUpload.setIndeterminate(true);

        currentPublishCall =
                publishApiService.createPersonalRecipe(
                        publishingRequest
                );

        currentPublishCall.enqueue(

                new Callback<CreateRecipeResponse>() {

                    @Override
                    public void onResponse(
                            Call<CreateRecipeResponse> call,
                            Response<CreateRecipeResponse> response
                    ) {

                        if (call != currentPublishCall
                                || call.isCanceled()
                                || !canContinueRecipePublishing()) {

                            return;
                        }

                        currentPublishCall = null;

                        if (response.code() == 401) {

                            handleRecipePublishFailure(
                                    "Phiên đăng nhập đã hết hạn"
                            );

                            SessionManager.redirectToLogin(
                                    Frame31CreateRecipeActivity.this
                            );

                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            handleRecipePublishFailure(
                                    "Chưa xác nhận được kết quả đăng công thức. HTTP "
                                            + response.code()
                                            + ". Hãy kiểm tra trang cá nhân."
                            );

                            return;
                        }

                        CreateRecipeResponse result =
                                response.body();

                        if (result.getPostId() <= 0) {

                            handleRecipePublishFailure(
                                    "Không nhận được ID bài viết. "
                                            + "Hãy kiểm tra trang cá nhân."
                            );

                            return;
                        }

                        progressRecipeUpload.setIndeterminate(false);

                        progressRecipeUpload.setProgress(100);

                        showToast(
                                "Đăng công thức thành công"
                        );

                        Intent resultIntent = new Intent();

                        resultIntent.putExtra(
                                "POST_ID",
                                result.getPostId()
                        );

                        setResult(
                                RESULT_OK,
                                resultIntent
                        );

                        publishingTasks.clear();

                        publishingRequest = null;

                        isPublishing = false;

                        finish();
                    }

                    @Override
                    public void onFailure(
                            Call<CreateRecipeResponse> call,
                            Throwable t
                    ) {

                        if (call != currentPublishCall
                                || call.isCanceled()
                                || !canContinueRecipePublishing()) {

                            return;
                        }

                        currentPublishCall = null;

                        android.util.Log.e(
                                "CreateRecipe",
                                "Tạo công thức thất bại",
                                t
                        );

                        handleRecipePublishFailure(
                                "Chưa xác nhận được kết quả đăng công thức. "
                                        + "Hãy kiểm tra trang cá nhân "
                                        + "trước khi thử lại."
                        );
                    }
                }
        );
    }
    // ==================================================
    // KHÓA CÁC VIEW TRONG QUÁ TRÌNH ĐĂNG BÀI
    // ==================================================

    private void lockRecipeViewTree(View view) {

        if (view == null) {

            return;
        }

        publishingViewStates.put(
                view,
                view.isEnabled()
        );

        view.setEnabled(false);

        if (view instanceof ViewGroup) {

            ViewGroup group = (ViewGroup) view;

            for (int i = 0; i < group.getChildCount(); i++) {

                lockRecipeViewTree(
                        group.getChildAt(i)
                );
            }
        }
    }

    private void restoreRecipeViewStates() {

        for (View view : publishingViewStates.keySet()) {

            Boolean enabled =
                    publishingViewStates.get(view);

            if (enabled != null) {

                view.setEnabled(enabled);
            }
        }

        publishingViewStates.clear();
    }
    // ==================================================
    // CẬP NHẬT TRẠNG THÁI ĐĂNG CÔNG THỨC
    // ==================================================

    private void setRecipePublishingState(
            boolean publishing
    ) {

        if (isPublishing == publishing) {

            return;
        }

        isPublishing = publishing;

        if (publishing) {

            // Hạn chế Activity bị tái tạo do xoay màn hình
            previousRequestedOrientation =
                    getRequestedOrientation();

            setRequestedOrientation(
                    ActivityInfo.SCREEN_ORIENTATION_LOCKED
            );

            publishingViewStates.clear();

            lockRecipeViewTree(inputRecipeName);

            lockRecipeViewTree(inputRecipeDescription);

            lockRecipeViewTree(inputRecipeServings);

            lockRecipeViewTree(inputRecipeServingsTo);

            lockRecipeViewTree(inputRecipeCookingTime);

            lockRecipeViewTree(spinnerRecipeTimeUnit);

            lockRecipeViewTree(layoutRecipeCover);

            lockRecipeViewTree(btnRemoveRecipeCover);

            lockRecipeViewTree(btnRecipeDifficultyEasy);

            lockRecipeViewTree(btnRecipeDifficultyMedium);

            lockRecipeViewTree(btnRecipeDifficultyHard);

            lockRecipeViewTree(containerRecipeIngredients);

            lockRecipeViewTree(btnAddRecipeIngredient);

            lockRecipeViewTree(btnAddIngredientImages);

            lockRecipeViewTree(btnAddIngredientVideos);

            lockRecipeViewTree(containerRecipeSteps);

            lockRecipeViewTree(btnAddRecipeStep);

            lockRecipeViewTree(btnNextRecipe);

            ingredientMediaAdapter.setActionsEnabled(false);

            for (RecipeStepRow row : recipeStepRows) {

                row.mediaAdapter.setActionsEnabled(false);
            }

            // Ẩn bàn phím
            View focusedView = getCurrentFocus();

            if (focusedView != null) {

                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager)
                                getSystemService(INPUT_METHOD_SERVICE);

                if (imm != null) {

                    imm.hideSoftInputFromWindow(
                            focusedView.getWindowToken(),
                            0
                    );
                }

                focusedView.clearFocus();
            }

        } else {

            restoreRecipeViewStates();

            ingredientMediaAdapter.setActionsEnabled(true);

            for (RecipeStepRow row : recipeStepRows) {

                row.mediaAdapter.setActionsEnabled(true);
            }

            updateCoverUI();

            updateIngredientNumbers();

            updateIngredientMediaUI();

            updateRecipeStepNumbers();

            for (RecipeStepRow row : recipeStepRows) {

                updateStepMediaUI(row);
            }
        }

        layoutRecipeUploadProgress.setVisibility(
                publishing ? View.VISIBLE : View.GONE
        );

        btnNextRecipe.setText(
                publishing ? "Đang đăng..." : "Tiếp theo"
        );

        btnNextRecipe.setAlpha(
                publishing ? 0.5f : 1f
        );

        if (!publishing) {

            progressRecipeUpload.setIndeterminate(false);

            progressRecipeUpload.setProgress(0);

            setRequestedOrientation(
                    previousRequestedOrientation
            );
        }
    }
    // ==================================================
    // XỬ LÝ ĐĂNG CÔNG THỨC THẤT BẠI
    // ==================================================

    private void handleRecipePublishFailure(
            String message
    ) {

        if (currentUploadCall != null) {

            currentUploadCall.cancel();

            currentUploadCall = null;
        }

        if (currentPublishCall != null) {

            currentPublishCall.cancel();

            currentPublishCall = null;
        }

        publishingTasks.clear();

        publishingRequest = null;

        publishingToken = null;

        publishApiService = null;

        totalPublishingBytes = 0;

        uploadedPublishingBytes = 0;

        setRecipePublishingState(false);

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }
    // ==================================================
    // GIẢI PHÓNG TÀI NGUYÊN
    // ==================================================

    @Override
    protected void onDestroy() {

        isPublishing = false;

        if (currentUploadCall != null) {

            currentUploadCall.cancel();

            currentUploadCall = null;
        }

        if (currentPublishCall != null) {

            currentPublishCall.cancel();

            currentPublishCall = null;
        }

        publishingTasks.clear();

        publishingViewStates.clear();

        publishingRequest = null;

        publishApiService = null;

        publishingToken = null;

        super.onDestroy();
    }

    // ==================================================
    // 18. HIỂN THỊ THÔNG BÁO
    // ==================================================

    private void showToast(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}

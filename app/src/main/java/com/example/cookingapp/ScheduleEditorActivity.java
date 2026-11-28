package com.example.cookingapp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Calendar;
import java.util.List;
import java.util.Objects;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ScheduleEditorActivity extends AppCompatActivity {
    public static final String SCHEDULE_ID = "SCHEDULE_ID", DATE = "SCHEDULE_DATE", MEAL = "SCHEDULE_MEAL";
    private int scheduleId, recipeId, start = -1, end = -1;
    private String recipeTitle, date, endDate, token;
    private boolean busy, loaded, picking, uncertain;
    private Spinner meal;
    private EditText note;
    private ApiService api;
    private Call<?> reading;
    private final ActivityResultLauncher<Intent> picker = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        picking = false;
        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
            recipeId = result.getData().getIntExtra(RecipeDetailActivity.RECIPE_ID, -1);
            recipeTitle = result.getData().getStringExtra("RECIPE_TITLE");
            render();
        } else if (recipeId <= 0) finish();
    });
    public static Intent create(Context context, String date, String meal, int recipe, String title) {
        return new Intent(context, ScheduleEditorActivity.class).putExtra(DATE, date).putExtra(MEAL, meal)
                .putExtra(RecipeDetailActivity.RECIPE_ID, recipe).putExtra("RECIPE_TITLE", title);
    }
    public static Intent edit(Context context, int id) { return new Intent(context, ScheduleEditorActivity.class).putExtra(SCHEDULE_ID, id); }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_schedule_editor);
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { handleBack(); }
        });
        if (!SessionManager.requireAuthenticated(this)) return;
        token = SessionManager.getAccessToken(this);
        api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        meal = findViewById(R.id.scheduleEditorMeal);
        note = findViewById(R.id.scheduleEditorNote);
        ArrayAdapter<String> meals = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new String[]{"Chọn bữa ăn", "Sáng", "Trưa", "Tối"});
        meals.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); meal.setAdapter(meals);
        scheduleId = getIntent().getIntExtra(SCHEDULE_ID, 0);
        date = getIntent().getStringExtra(DATE);
        if (date == null) date = ScheduleDates.day(ScheduleDates.now());
        endDate = date;
        recipeId = getIntent().getIntExtra(RecipeDetailActivity.RECIPE_ID, -1);
        recipeTitle = getIntent().getStringExtra("RECIPE_TITLE");
        String selectedMeal = getIntent().getStringExtra(MEAL);
        for (int i = 0; i < 3; i++) if (ScheduleDates.MEALS[i].equals(selectedMeal)) meal.setSelection(i + 1);
        if (state != null) {
            recipeId = state.getInt("recipe"); recipeTitle = state.getString("recipe_title"); date = state.getString("date");
            endDate = state.getString("end_date", date); start = state.getInt("start", -1); end = state.getInt("end", -1);
            meal.setSelection(state.getInt("meal")); note.setText(state.getString("note"));
            loaded = state.getBoolean("loaded"); picking = state.getBoolean("picking"); uncertain = state.getBoolean("uncertain");
        }
        findViewById(R.id.btnBack).setOnClickListener(v -> handleBack());
        findViewById(R.id.scheduleEditorChoose).setOnClickListener(v -> pick());
        findViewById(R.id.scheduleEditorDate).setOnClickListener(v -> chooseDate());
        findViewById(R.id.scheduleEditorStart).setOnClickListener(v -> chooseTime(true));
        findViewById(R.id.scheduleEditorEnd).setOnClickListener(v -> chooseTime(false));
        findViewById(R.id.scheduleEditorSave).setOnClickListener(v -> { if (uncertain) reconcile(); else submit(false); });
        findViewById(R.id.scheduleEditorRetry).setOnClickListener(v -> { if (uncertain) reconcile(); else loadExisting(); });
        if (scheduleId > 0 && !loaded) loadExisting();
        else { loaded = true; render(); if (recipeId <= 0 && !picking) pick(); }
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("recipe", recipeId); state.putString("recipe_title", recipeTitle); state.putString("date", date); state.putString("end_date", endDate);
        state.putInt("start", start); state.putInt("end", end); state.putInt("meal", meal == null ? 0 : meal.getSelectedItemPosition());
        state.putString("note", note == null ? "" : note.getText().toString()); state.putBoolean("loaded", loaded); state.putBoolean("picking", picking);
        state.putBoolean("uncertain", uncertain || busy && loaded && scheduleId == 0);
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() { if (reading != null) reading.cancel(); super.onDestroy(); }
    private void handleBack() {
        if (busy) Toast.makeText(this, "Đang xử lý yêu cầu, vui lòng chờ", Toast.LENGTH_SHORT).show();
        else finish();
    }
    private boolean current() { return !isFinishing() && !isDestroyed() && Objects.equals(token, SessionManager.getAccessToken(this)); }
    private void message(String text, boolean retry) {
        ((TextView)findViewById(R.id.scheduleEditorStatus)).setText(text);
        findViewById(R.id.scheduleEditorRetry).setVisibility(retry ? View.VISIBLE : View.GONE);
    }
    private void render() {
        ((TextView)findViewById(R.id.scheduleEditorTitle)).setText(scheduleId > 0 ? "Sửa lịch nấu ăn" : "Lên lịch nấu ăn");
        ((TextView)findViewById(R.id.scheduleEditorRecipe)).setText(recipeTitle == null ? "Chưa chọn món" : recipeTitle);
        ((TextView)findViewById(R.id.scheduleEditorDate)).setText(ScheduleDates.dateLabel(date));
        ((TextView)findViewById(R.id.scheduleEditorStart)).setText(start < 0 ? "Chọn giờ bắt đầu" : ScheduleDates.time(start));
        UiText.set(((TextView)findViewById(R.id.scheduleEditorEnd)), R.string.ui_1_s_2_s, end < 0 ? "Chọn giờ kết thúc" : (date.equals(endDate) ? "" : ScheduleDates.dateLabel(endDate) + " "), ScheduleDates.time(end));
        for (int id : new int[]{R.id.scheduleEditorChoose,R.id.scheduleEditorDate,R.id.scheduleEditorMeal,R.id.scheduleEditorStart,R.id.scheduleEditorEnd,R.id.scheduleEditorNote})
            findViewById(id).setEnabled(loaded && !busy && !uncertain);
        findViewById(R.id.scheduleEditorSave).setEnabled(loaded && !busy);
        ((TextView)findViewById(R.id.scheduleEditorSave)).setText(uncertain ? "Kiểm tra kết quả" : busy ? "Đang xử lý..." : "Lưu lịch");
    }
    private void pick() { if (busy) return; picking = true; picker.launch(new Intent(this, Frame14SavedList.class).putExtra("PICK_RECIPE", true)); }
    private void chooseDate() {
        Calendar day = ScheduleDates.day(date);
        new DatePickerDialog(this, (v, year, month, dayOfMonth) -> {
            long span = (ScheduleDates.day(endDate).getTimeInMillis() - ScheduleDates.day(date).getTimeInMillis()) / 86400000L;
            Calendar changed = ScheduleDates.now(); changed.set(year, month, dayOfMonth);
            date = ScheduleDates.day(changed); endDate = ScheduleDates.day(ScheduleDates.add(ScheduleDates.day(date), (int)span)); render();
        }, day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH)).show();
    }
    private void chooseTime(boolean first) {
        int value = first ? start : end;
        if (value < 0) value = first ? 7 * 60 : 8 * 60;
        new TimePickerDialog(this, (v, hour, minute) -> { if (first) start = hour * 60 + minute; else end = hour * 60 + minute; render(); }, value / 60, value % 60, true).show();
    }
    private void loadExisting() {
        busy = true; render(); message("Đang tải lịch...", false);
        Call<ApiService.ScheduleItem> call = api.getSchedule(scheduleId); reading = call;
        call.enqueue(new Callback<ApiService.ScheduleItem>() {
            @Override public void onResponse(Call<ApiService.ScheduleItem> ignored, Response<ApiService.ScheduleItem> response) {
                if (!current()) return;
                busy = false;
                if (response.isSuccessful() && response.body() != null) {
                    ApiService.ScheduleItem item = response.body();
                    recipeId = item.recipe_id; recipeTitle = item.title;
                    Calendar begins = ScheduleDates.parse(item.scheduled_for); date = ScheduleDates.day(begins); start = ScheduleDates.minutes(begins);
                    Calendar ends = ScheduleDates.parse(item.ends_at); endDate = ends == null ? date : ScheduleDates.day(ends); end = ends == null ? -1 : ScheduleDates.minutes(ends);
                    for (int i = 0; i < 3; i++) if (ScheduleDates.MEALS[i].equals(item.meal)) meal.setSelection(i + 1);
                    note.setText(item.note); loaded = true;
                    message(item.needs_time_update ? "Bổ sung bữa ăn và giờ kết thúc cho lịch cũ" : item.available ? "" : "Công thức không còn khả dụng. Vui lòng chọn món khác.", false);
                } else message(ApiErrorUtils.message(response, "Không tải được lịch"), true);
                render();
            }
            @Override public void onFailure(Call<ApiService.ScheduleItem> ignored, Throwable error) { if (current() && !call.isCanceled()) { busy = false; render(); message("Không thể kết nối máy chủ", true); } }
        });
    }
    private ApiService.ScheduleRequest request() {
        if (recipeId <= 0 || meal.getSelectedItemPosition() == 0 || start < 0 || end < 0) { message("Vui lòng chọn món, bữa ăn và đủ hai mốc giờ", false); return null; }
        String begins = ScheduleDates.stamp(date, start), ends = ScheduleDates.stamp(endDate, end);
        if (ScheduleDates.parse(ends).getTimeInMillis() <= ScheduleDates.parse(begins).getTimeInMillis()) { message("Giờ kết thúc phải sau giờ bắt đầu", false); return null; }
        if (!uncertain && ScheduleDates.parse(begins).getTimeInMillis() <= System.currentTimeMillis()) { message("Không thể lên lịch vào thời điểm đã qua", false); return null; }
        return new ApiService.ScheduleRequest(recipeId, begins, ends, ScheduleDates.MEALS[meal.getSelectedItemPosition()-1], note.getText().toString().trim());
    }
    private void submit(boolean allowOverlap) {
        if (busy || !loaded) return;
        ApiService.ScheduleRequest data = request(); if (data == null) return;
        data.allow_overlap = allowOverlap; busy = true; render(); message("Đang lưu lịch...", false);
        Call<ApiService.ScheduleItem> call = scheduleId > 0 ? api.updateSchedule(scheduleId, data) : api.createSchedule(data);
        call.enqueue(new Callback<ApiService.ScheduleItem>() {
            @Override public void onResponse(Call<ApiService.ScheduleItem> ignored, Response<ApiService.ScheduleItem> response) {
                if (!current()) return;
                busy = false;
                if (response.isSuccessful() && response.body() != null) { done(response.body()); return; }
                render();
                String error = ApiErrorUtils.message(response, "Không thể lưu lịch");
                message(error, false);
                if (response.code() == 409) new AlertDialog.Builder(ScheduleEditorActivity.this).setTitle("Trùng giờ nấu ăn").setMessage(error)
                        .setNegativeButton("Quay lại", null).setPositiveButton("Vẫn lưu", (d,w) -> submit(true)).show();
            }
            @Override public void onFailure(Call<ApiService.ScheduleItem> ignored, Throwable error) {
                if (!current()) return;
                busy = false;
                if (scheduleId == 0) { uncertain = true; reconcile(); }
                else { render(); message("Chưa xác nhận được kết quả. Vui lòng thử lưu lại.", false); }
            }
        });
    }
    private void reconcile() {
        if (busy) return;
        ApiService.ScheduleRequest data = request(); if (data == null) return;
        busy = true; render(); message("Đang kiểm tra kết quả lưu...", false);
        Call<List<ApiService.ScheduleItem>> call = api.getSchedules(date, date); reading = call;
        call.enqueue(new Callback<List<ApiService.ScheduleItem>>() {
            @Override public void onResponse(Call<List<ApiService.ScheduleItem>> ignored, Response<List<ApiService.ScheduleItem>> response) {
                if (!current()) return;
                busy = false;
                if (response.isSuccessful() && response.body() != null) {
                    for (ApiService.ScheduleItem item : response.body()) if (item.recipe_id == data.recipe_id && data.meal.equals(item.meal)
                            && item.ends_at != null && ScheduleDates.parse(item.scheduled_for).getTimeInMillis() == ScheduleDates.parse(data.scheduled_for).getTimeInMillis()
                            && ScheduleDates.parse(item.ends_at).getTimeInMillis() == ScheduleDates.parse(data.ends_at).getTimeInMillis()
                            && Objects.equals(item.note == null ? "" : item.note, data.note)) { done(item); return; }
                    uncertain = false; message("Chưa tìm thấy lịch vừa gửi. Có thể thử lưu lại.", false);
                } else message("Chưa kiểm tra được kết quả lưu. Vui lòng thử lại.", true);
                render();
            }
            @Override public void onFailure(Call<List<ApiService.ScheduleItem>> ignored, Throwable error) { if (current() && !call.isCanceled()) { busy = false; render(); message("Chưa kiểm tra được kết quả lưu. Vui lòng thử lại.", true); } }
        });
    }
    private void done(ApiService.ScheduleItem item) {
        uncertain = false;
        setResult(RESULT_OK, new Intent().putExtra(DATE, ScheduleDates.day(ScheduleDates.parse(item.scheduled_for))).putExtra(SCHEDULE_ID, item.id));
        Toast.makeText(this, "Đã lưu lịch nấu ăn", Toast.LENGTH_SHORT).show(); finish();
    }
}

package com.example.cookingapp;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class Frame13CookingSchedule extends AppCompatActivity {
    private String week, selectedDay, expandedDay, token;
    private int generation;
    private ApiService api;
    private LinearLayout days;
    private final List<ApiService.ScheduleItem> schedules = new ArrayList<>();
    private final Set<Integer> deleting = new HashSet<>();
    private Call<List<ApiService.ScheduleItem>> loading;
    private final ActivityResultLauncher<Intent> editor = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
            selectedDay = result.getData().getStringExtra(ScheduleEditorActivity.DATE);
            week = ScheduleDates.day(ScheduleDates.week(selectedDay)); expandedDay = selectedDay; load();
        }
    });
    public static Intent createIntent(Context context, String date) { return new Intent(context, Frame13CookingSchedule.class).putExtra(ScheduleEditorActivity.DATE, date); }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_cooking_schedule);
        if (!SessionManager.requireAuthenticated(this)) return;
        token = SessionManager.getAccessToken(this);
        api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        days = findViewById(R.id.scheduleDays);
        selectedDay = getIntent().getStringExtra(ScheduleEditorActivity.DATE);
        if (selectedDay == null) selectedDay = ScheduleDates.day(ScheduleDates.now());
        week = ScheduleDates.day(ScheduleDates.week(selectedDay)); expandedDay = selectedDay;
        if (state != null) { week = state.getString("schedule_week", week); selectedDay = state.getString("schedule_day", selectedDay); expandedDay = state.getString("expanded_day"); }
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAvatarHeader).setOnClickListener(v -> startActivity(Frame25MyProfileActivity.createIntent(this)));
        findViewById(R.id.chipLastWeek).setOnClickListener(v -> changeWeek(-7));
        findViewById(R.id.chipNextWeek).setOnClickListener(v -> changeWeek(7));
        findViewById(R.id.chipThisWeek).setOnClickListener(v -> {
            selectedDay = ScheduleDates.day(ScheduleDates.now()); expandedDay = selectedDay;
            week = ScheduleDates.day(ScheduleDates.week(selectedDay)); load();
        });
        findViewById(R.id.scheduleRetry).setOnClickListener(v -> load());
    }
    @Override protected void onResume() {
        super.onResume();
        if (api == null || !SessionManager.requireAuthenticated(this)) return;
        String latest = SessionManager.getAccessToken(this);
        if (!Objects.equals(token, latest)) { token = latest; schedules.clear(); deleting.clear(); selectedDay = ScheduleDates.day(ScheduleDates.now()); expandedDay = selectedDay; week = ScheduleDates.day(ScheduleDates.week(selectedDay)); }
        ProfileImageLoader.load(findViewById(R.id.btnAvatarHeader), null);
        load();
        String requestedToken = token;
        ProfileRepository.getInstance(this).getProfile(new ProfileRepository.ApiCallback<Profile>() {
            @Override public void onSuccess(Profile profile) { if (alive(requestedToken)) ProfileImageLoader.load(findViewById(R.id.btnAvatarHeader), profile.getAvatarUrl()); }
            @Override public void onError(ProfileRepository.ApiError error) { if (alive(requestedToken)) ProfileActivitySupport.handleError(Frame13CookingSchedule.this, error); }
        });
    }
    @Override protected void onSaveInstanceState(Bundle state) { state.putString("schedule_week", week); state.putString("schedule_day", selectedDay); state.putString("expanded_day", expandedDay); super.onSaveInstanceState(state); }
    @Override protected void onDestroy() { generation++; if (loading != null) loading.cancel(); super.onDestroy(); }
    private boolean alive(String requestedToken) { return !isFinishing() && !isDestroyed() && Objects.equals(requestedToken, SessionManager.getAccessToken(this)); }
    private void changeWeek(int delta) { week = ScheduleDates.day(ScheduleDates.add(ScheduleDates.day(week), delta)); selectedDay = week; expandedDay = week; load(); }
    private void status(String text, boolean retry) { ((TextView)findViewById(R.id.scheduleStatus)).setText(text); findViewById(R.id.scheduleRetry).setVisibility(retry ? View.VISIBLE : View.GONE); }
    private void load() {
        if (loading != null) loading.cancel();
        int request = ++generation; String requestedToken = token;
        schedules.clear(); render(); status("Đang tải lịch...", false);
        String end = ScheduleDates.day(ScheduleDates.add(ScheduleDates.day(week), 6));
        loading = api.getSchedules(week, end);
        loading.enqueue(new Callback<List<ApiService.ScheduleItem>>() {
            @Override public void onResponse(Call<List<ApiService.ScheduleItem>> call, Response<List<ApiService.ScheduleItem>> response) {
                if (!alive(requestedToken) || request != generation) return;
                if (!response.isSuccessful() || response.body() == null) { status(ApiErrorUtils.message(response, "Không tải được lịch"), true); return; }
                schedules.addAll(response.body()); render();
                status(schedules.isEmpty() ? "Chưa có lịch trong tuần đang xem. Chọn ngày và bữa để thêm món." : "", false);
            }
            @Override public void onFailure(Call<List<ApiService.ScheduleItem>> call, Throwable error) { if (alive(requestedToken) && request == generation && !call.isCanceled()) status("Không thể kết nối máy chủ. Vui lòng thử lại.", true); }
        });
    }
    private void render() {
        if (days == null) return;
        days.removeAllViews();
        Calendar monday = ScheduleDates.day(week);
        UiText.set(((TextView)findViewById(R.id.scheduleWeekRange)), R.string.ui_1_s_2_s_2, ScheduleDates.dateLabel(week), ScheduleDates.dateLabel(ScheduleDates.day(ScheduleDates.add(monday, 6))));
        String thisWeek = ScheduleDates.day(ScheduleDates.week(ScheduleDates.day(ScheduleDates.now())));
        int selectedChip = week.equals(thisWeek) ? R.id.chipThisWeek : week.compareTo(thisWeek) < 0 ? R.id.chipLastWeek : R.id.chipNextWeek;
        for (int id : new int[]{R.id.chipLastWeek,R.id.chipThisWeek,R.id.chipNextWeek}) {
            TextView chip = findViewById(id); chip.setSelected(id == selectedChip);
            chip.setBackgroundResource(id == selectedChip ? R.drawable.bg_chip_selected : R.drawable.bg_chip_normal);
            chip.setTextColor(getColor(id == selectedChip ? android.R.color.white : R.color.panda_green_dark));
        }
        LinearLayout strip = findViewById(R.id.scheduleDateStrip);
        for (int i = 0; i < 7; i++) {
            String date = ScheduleDates.day(ScheduleDates.add(monday, i));
            TextView shortcut = (TextView)strip.getChildAt(i);
            shortcut.setText(ScheduleDates.shortDate(ScheduleDates.day(date)));
            shortcut.setContentDescription("Xem lịch ngày " + ScheduleDates.dateLabel(date));
            shortcut.setBackgroundResource(date.equals(selectedDay) ? R.drawable.bg_chip_selected : R.drawable.bg_chip_normal);
            shortcut.setTextColor(getColor(date.equals(selectedDay) ? android.R.color.white : R.color.panda_green_dark));
            shortcut.setOnClickListener(v -> { selectedDay = date; expandedDay = date; render(); });
            View day = getLayoutInflater().inflate(R.layout.item_schedule_day, days, false);
            day.setTag(date);
            UiText.set(((TextView)day.findViewById(R.id.scheduleDayName)), R.string.ui_1_s_2_s, i == 6 ? "Chủ nhật" : "Thứ ", (i + 2));
            ((TextView)day.findViewById(R.id.scheduleDayDate)).setText(ScheduleDates.dateLabel(date));
            boolean expanded = date.equals(expandedDay);
            ((ImageView)day.findViewById(R.id.scheduleDayToggle)).setImageResource(expanded ? R.drawable.ic_chevron_up : R.drawable.ic_chevron_down);
            day.findViewById(R.id.scheduleDayHeader).setOnClickListener(v -> { selectedDay = date; expandedDay = date.equals(expandedDay) ? null : date; render(); });
            LinearLayout content = day.findViewById(R.id.scheduleDayContent);
            content.setVisibility(expanded ? View.VISIBLE : View.GONE);
            for (int mealIndex = 0; mealIndex < 3; mealIndex++) {
                String meal = ScheduleDates.MEALS[mealIndex];
                View slot = getLayoutInflater().inflate(R.layout.item_schedule_meal, content, false); slot.setTag(meal);
                ((TextView)slot.findViewById(R.id.scheduleMealTitle)).setText(ScheduleDates.MEAL_NAMES[mealIndex]);
                LinearLayout list = slot.findViewById(R.id.scheduleMealItems);
                for (ApiService.ScheduleItem item : schedules) if (date.equals(ScheduleDates.day(ScheduleDates.parse(item.scheduled_for))) && meal.equals(item.meal)) addItem(list, item);
                UiText.set(((TextView)slot.findViewById(R.id.scheduleMealCount)), R.string.ui_1_s_mon, list.getChildCount() == 0 ? "Chưa lên lịch" : list.getChildCount());
                slot.findViewById(R.id.scheduleMealChoose).setOnClickListener(v -> editor.launch(ScheduleEditorActivity.create(this, date, meal, -1, null)));
                content.addView(slot);
            }
            LinearLayout legacy = new LinearLayout(this); legacy.setOrientation(LinearLayout.VERTICAL);
            for (ApiService.ScheduleItem item : schedules) if (date.equals(ScheduleDates.day(ScheduleDates.parse(item.scheduled_for))) && item.meal == null) addItem(legacy, item);
            if (legacy.getChildCount() > 0) { TextView label = new TextView(this); label.setText(R.string.ui_lich_can_bo_sung_bua_an_va_gio_ket_thuc); content.addView(label); content.addView(legacy); }
            days.addView(day);
        }
    }
    private void addItem(LinearLayout list, ApiService.ScheduleItem item) {
        View row = getLayoutInflater().inflate(R.layout.item_cooking_schedule, list, false); row.setTag(item.id);
        ((TextView)row.findViewById(R.id.scheduleItemTitle)).setText(item.title);
        String end = item.ends_at == null ? "Chưa có giờ kết thúc" : (ScheduleDates.day(ScheduleDates.parse(item.scheduled_for)).equals(ScheduleDates.day(ScheduleDates.parse(item.ends_at))) ? "" : ScheduleDates.dateLabel(ScheduleDates.day(ScheduleDates.parse(item.ends_at))) + " ") + ScheduleDates.time(item.ends_at);
        UiText.set(((TextView)row.findViewById(R.id.scheduleItemTime)), R.string.ui_1_s_2_s_3_s, ScheduleDates.time(item.scheduled_for), end, (item.note == null || item.note.isEmpty() ? "" : " • " + item.note));
        Glide.with(this).load(item.available ? ApiClient.resolveUrl(item.cover_image_url) : null).placeholder(R.drawable.ic_calendar).error(R.drawable.ic_calendar).centerCrop().into((ImageView)row.findViewById(R.id.scheduleItemImage));
        row.findViewById(R.id.scheduleItemEdit).setEnabled(!deleting.contains(item.id));
        row.findViewById(R.id.scheduleItemDelete).setEnabled(!deleting.contains(item.id));
        row.findViewById(R.id.scheduleItemEdit).setOnClickListener(v -> editor.launch(ScheduleEditorActivity.edit(this, item.id)));
        row.findViewById(R.id.scheduleItemDelete).setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Xóa lịch nấu ăn?")
                .setMessage(item.title).setNegativeButton("Hủy", null).setPositiveButton("Xóa", (d,w) -> delete(item)).show());
        row.setOnClickListener(item.available ? v -> startActivity(CatalogRecipeDetailActivity.createIntent(this, item.recipe_id)) : null); row.setClickable(item.available);
        list.addView(row);
    }
    private void delete(ApiService.ScheduleItem item) {
        if (!deleting.add(item.id)) return;
        render(); String requestedToken = token;
        api.deleteSchedule(item.id).enqueue(new Callback<Void>() {
            @Override public void onResponse(Call<Void> call, Response<Void> response) {
                deleting.remove(item.id); if (!alive(requestedToken)) return;
                if (response.isSuccessful()) Toast.makeText(Frame13CookingSchedule.this, "Đã xóa lịch", Toast.LENGTH_SHORT).show();
                else if (response.code() != 404) Toast.makeText(Frame13CookingSchedule.this, ApiErrorUtils.message(response, "Không thể xóa lịch"), Toast.LENGTH_LONG).show();
                load();
            }
            @Override public void onFailure(Call<Void> call, Throwable error) { deleting.remove(item.id); if (alive(requestedToken)) { Toast.makeText(Frame13CookingSchedule.this, "Chưa xác nhận được kết quả. Đang tải lại lịch.", Toast.LENGTH_LONG).show(); load(); } }
        });
    }
}

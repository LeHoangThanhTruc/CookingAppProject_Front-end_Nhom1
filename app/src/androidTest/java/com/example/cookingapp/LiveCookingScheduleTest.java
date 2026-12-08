package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.DatePicker;
import android.widget.TimePicker;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.UiController;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import java.util.Calendar;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.hamcrest.Matcher;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LiveCookingScheduleTest extends LiveBackendTestSupport {
    private String token, date;
    private int first, second;
    @Before public void owner() throws Exception {
        registerFixture(); token = login(email, FIXTURE_PASSWORD).json.getString("access_token");
        SessionManager.saveAccessToken(context, token);
        date = ScheduleDates.day(ScheduleDates.add(ScheduleDates.now(), 2));
        first = seed("Món lịch thứ nhất"); second = seed("Món lịch thứ hai");
    }
    private Result auth(String path, String method, JSONObject body) throws Exception { return request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), path, method, body, token); }
    private int seed(String title) throws Exception {
        JSONObject body = json("title", title, "cover_image_url", "/uploads/fixture.png")
                .put("ingredients", new JSONArray().put(new JSONObject().put("name", "Rice").put("amount", 1).put("unit", "cup")))
                .put("steps", new JSONArray().put(new JSONObject().put("step_number", 1).put("instruction", "Cook")));
        Result result = auth("/api/recipes", "POST", body); assertEquals(201, result.status);
        int id = result.json.getInt("id"); assertEquals(200, auth("/api/recipes/"+id+"/save", "POST", new JSONObject()).status); return id;
    }
    private JSONArray schedules() throws Exception { return auth("/api/schedules", "GET", null).array; }
    private View tagged(View root, Object tag) {
        if (tag.equals(root.getTag())) return root;
        if (root instanceof ViewGroup) for (int i=0;i<((ViewGroup)root).getChildCount();i++) {
            View result=tagged(((ViewGroup)root).getChildAt(i),tag);if(result!=null)return result;
        }
        return null;
    }
    private void waitFor(java.util.function.BooleanSupplier condition) throws Exception {
        AtomicBoolean found=new AtomicBoolean();long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
        while(System.nanoTime()<end){main(()->found.set(condition.getAsBoolean()));if(found.get())return;Thread.sleep(50);} fail("Expected calendar state did not appear");
    }
    private void calendarReady(Frame13CookingSchedule calendar) throws Exception { waitFor(()->!((TextView)calendar.findViewById(R.id.scheduleStatus)).getText().toString().startsWith("Đang tải")); }
    private void selectRecipe(int id) throws Exception {
        Frame14SavedList picker=screen(Frame14SavedList.class);
        waitFor(()->tagged(picker.findViewById(R.id.recipeList),id)!=null);
        main(()->tagged(picker.findViewById(R.id.recipeList),id).performClick());
    }
    private void time(ScheduleEditorActivity activity, int field, int hour, int minute) {
        main(()->activity.findViewById(field).performClick());
        Espresso.onView(isAssignableFrom(TimePicker.class)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(new ViewAction(){
            public Matcher<View> getConstraints(){return isAssignableFrom(TimePicker.class);}
            public String getDescription(){return "choose actual Android time";}
            public void perform(UiController c,View v){((TimePicker)v).setHour(hour);((TimePicker)v).setMinute(minute);c.loopMainThreadUntilIdle();}
        });
        dialog(true);
    }
    private void date(ScheduleEditorActivity activity) {
        Calendar selected=ScheduleDates.day(date);
        main(()->activity.findViewById(R.id.scheduleEditorDate).performClick());
        Espresso.onView(isAssignableFrom(DatePicker.class)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(new ViewAction(){
            public Matcher<View> getConstraints(){return isAssignableFrom(DatePicker.class);}
            public String getDescription(){return "choose actual Android date";}
            public void perform(UiController c,View v){((DatePicker)v).updateDate(selected.get(Calendar.YEAR),selected.get(Calendar.MONTH),selected.get(Calendar.DAY_OF_MONTH));c.loopMainThreadUntilIdle();}
        });
        dialog(true);
    }
    private void dialog(boolean positive) {
        Espresso.onView(withId(positive?android.R.id.button1:android.R.id.button2)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .perform(androidx.test.espresso.action.ViewActions.click());
    }
    private View item(Frame13CookingSchedule calendar,int id){return tagged(calendar.findViewById(R.id.scheduleDays),id);}
    @Test public void calendarChoosesSavedRecipeCreatesEditsAndConfirmsDelete() throws Exception {
        try(ActivityScenario<Frame13CookingSchedule> scenario=ActivityScenario.launch(Frame13CookingSchedule.createIntent(context,date))){
            Frame13CookingSchedule initialCalendar=screen(Frame13CookingSchedule.class);calendarReady(initialCalendar);
            main(()->{
                View day=tagged(initialCalendar.findViewById(R.id.scheduleDays),date);
                View meal=tagged(day,"LUNCH");assertNotNull(meal);meal.findViewById(R.id.scheduleMealChoose).performClick();
            });
            selectRecipe(first);
            ScheduleEditorActivity editor=screen(ScheduleEditorActivity.class);ready(editor,R.id.scheduleEditorSave);
            time(editor,R.id.scheduleEditorStart,12,0);time(editor,R.id.scheduleEditorEnd,13,0);
            main(()->{input(editor,R.id.scheduleEditorNote,"Lịch từ giao diện");editor.findViewById(R.id.scheduleEditorSave).performClick();});
            Frame13CookingSchedule calendar=screen(Frame13CookingSchedule.class);calendarReady(calendar);
            JSONArray result=schedules();assertEquals(1,result.length());int id=result.getJSONObject(0).getInt("id");
            Frame13CookingSchedule current=calendar;waitFor(()->item(current,id)!=null);
            main(()->{
                assertTrue(((TextView)item(current,id).findViewById(R.id.scheduleItemTime)).getText().toString().contains("12:00–13:00"));
                item(current,id).findViewById(R.id.scheduleItemEdit).performClick();
            });
            ScheduleEditorActivity edit=screen(ScheduleEditorActivity.class);ready(edit,R.id.scheduleEditorSave);
            time(edit,R.id.scheduleEditorStart,14,0);time(edit,R.id.scheduleEditorEnd,15,0);
            main(()->{((Spinner)edit.findViewById(R.id.scheduleEditorMeal)).setSelection(3);edit.findViewById(R.id.scheduleEditorChoose).performClick();});
            selectRecipe(second);screen(ScheduleEditorActivity.class);
            main(()->edit.findViewById(R.id.scheduleEditorSave).performClick());
            Frame13CookingSchedule updated=screen(Frame13CookingSchedule.class);calendarReady(updated);waitFor(()->item(updated,id)!=null);
            JSONObject changed=schedules().getJSONObject(0);assertEquals(second,changed.getInt("recipe_id"));assertEquals("DINNER",changed.getString("meal"));
            main(()->item(updated,id).findViewById(R.id.scheduleItemDelete).performClick());dialog(false);assertEquals(1,schedules().length());
            main(()->item(updated,id).findViewById(R.id.scheduleItemDelete).performClick());dialog(true);
            waitFor(()->item(updated,id)==null);calendarReady(updated);assertEquals(0,schedules().length());
        }
    }
    @Test public void savedListCanCancelThenCreateAndBackReturnsToSavedList() throws Exception {
        try(ActivityScenario<Frame14SavedList> scenario=ActivityScenario.launch(Frame14SavedList.class)){
            Frame14SavedList list=screen(Frame14SavedList.class);waitFor(()->tagged(list.findViewById(R.id.recipeList),first)!=null);
            main(()->{list.findViewById(R.id.btnScheduleCooking).performClick();tagged(list.findViewById(R.id.recipeList),first).performClick();});
            ScheduleEditorActivity cancelled=screen(ScheduleEditorActivity.class);main(()->cancelled.findViewById(R.id.btnBack).performClick());
            assertSame(list,screen(Frame14SavedList.class));assertEquals(0,schedules().length());
            waitFor(()->tagged(list.findViewById(R.id.recipeList),first)!=null);
            main(()->{list.findViewById(R.id.btnScheduleCooking).performClick();tagged(list.findViewById(R.id.recipeList),first).performClick();});
            ScheduleEditorActivity editor=screen(ScheduleEditorActivity.class);date(editor);
            main(()->((Spinner)editor.findViewById(R.id.scheduleEditorMeal)).setSelection(1));
            time(editor,R.id.scheduleEditorStart,7,0);time(editor,R.id.scheduleEditorEnd,8,0);
            main(()->editor.findViewById(R.id.scheduleEditorSave).performClick());
            Frame13CookingSchedule calendar=screen(Frame13CookingSchedule.class);calendarReady(calendar);assertEquals(1,schedules().length());
            main(()->calendar.findViewById(R.id.btnBack).performClick());assertSame(list,screen(Frame14SavedList.class));
        }
    }
    @Test public void draftSurvivesRecreationAndOverlapRequiresExplicitConfirmation() throws Exception {
        JSONObject existing=new JSONObject().put("recipe_id",first).put("scheduled_for",ScheduleDates.stamp(date,7*60))
                .put("ends_at",ScheduleDates.stamp(date,8*60)).put("meal","BREAKFAST");
        assertEquals(201,auth("/api/schedules","POST",existing).status);
        try(ActivityScenario<ScheduleEditorActivity> scenario=ActivityScenario.launch(ScheduleEditorActivity.create(context,date,"BREAKFAST",second,"Món lịch thứ hai"))){
            ScheduleEditorActivity editor=screen(ScheduleEditorActivity.class);
            time(editor,R.id.scheduleEditorStart,7,30);time(editor,R.id.scheduleEditorEnd,6,0);
            main(()->editor.findViewById(R.id.scheduleEditorSave).performClick());assertEquals(1,schedules().length());
            time(editor,R.id.scheduleEditorEnd,8,30);main(()->input(editor,R.id.scheduleEditorNote,"Draft ghi chú"));
            ScheduleEditorActivity restored=rotateLandscape(ScheduleEditorActivity.class);
            main(()->{
                assertEquals("07:30",((TextView)restored.findViewById(R.id.scheduleEditorStart)).getText().toString());
                assertEquals("08:30",((TextView)restored.findViewById(R.id.scheduleEditorEnd)).getText().toString());
                assertEquals("Draft ghi chú",((TextView)restored.findViewById(R.id.scheduleEditorNote)).getText().toString());
                restored.findViewById(R.id.scheduleEditorSave).performClick();
            });
            ready(restored,R.id.scheduleEditorSave);
            Espresso.onView(withText("Trùng giờ nấu ăn")).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
            dialog(false);assertEquals(1,schedules().length());
            main(()->restored.findViewById(R.id.scheduleEditorSave).performClick());
            ready(restored,R.id.scheduleEditorSave);
            Espresso.onView(withText("Trùng giờ nấu ăn")).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
            dialog(true);
            long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
            while(schedules().length()!=2&&System.nanoTime()<end)Thread.sleep(50);
            assertEquals(2,schedules().length());
        }
    }
    @Test public void weekNavigationCancellationAndRecreationKeepCalendarState() throws Exception {
        String today=ScheduleDates.day(ScheduleDates.now());
        try(ActivityScenario<Frame13CookingSchedule> scenario=ActivityScenario.launch(Frame13CookingSchedule.createIntent(context,today))){
            Frame13CookingSchedule calendar=screen(Frame13CookingSchedule.class);calendarReady(calendar);
            String original=ScheduleDates.dateLabel(ScheduleDates.day(ScheduleDates.week(today)))+" – "+ScheduleDates.dateLabel(ScheduleDates.day(ScheduleDates.add(ScheduleDates.week(today),6)));
            main(()->calendar.findViewById(R.id.chipNextWeek).performClick());calendarReady(calendar);
            main(()->assertFalse(original.contentEquals(((TextView)calendar.findViewById(R.id.scheduleWeekRange)).getText())));
            main(()->calendar.findViewById(R.id.chipLastWeek).performClick());calendarReady(calendar);
            main(()->assertEquals(original,((TextView)calendar.findViewById(R.id.scheduleWeekRange)).getText().toString()));
            main(()->calendar.findViewById(R.id.chipThisWeek).performClick());calendarReady(calendar);
            main(()->tagged(tagged(calendar.findViewById(R.id.scheduleDays),today),"BREAKFAST").findViewById(R.id.scheduleMealChoose).performClick());
            Frame14SavedList picker=screen(Frame14SavedList.class);
            Espresso.pressBack();assertSame(calendar,screen(Frame13CookingSchedule.class));assertEquals(0,schedules().length());
            main(()->calendar.findViewById(R.id.chipNextWeek).performClick());calendarReady(calendar);
            String nextWeek=ScheduleDates.dateLabel(ScheduleDates.day(ScheduleDates.add(ScheduleDates.week(today),7)))+" – "+ScheduleDates.dateLabel(ScheduleDates.day(ScheduleDates.add(ScheduleDates.week(today),13)));
            Frame13CookingSchedule restored=rotateLandscape(Frame13CookingSchedule.class);calendarReady(restored);
            main(()->assertEquals(nextWeek,((TextView)restored.findViewById(R.id.scheduleWeekRange)).getText().toString()));
        }
    }
    @Test public void lostCreateResponseIsReconciledWithoutDuplicateSchedule() throws Exception {
        assertEquals(200,control("/delay-next-schedule-response",new JSONObject()).status);
        try(ActivityScenario<ScheduleEditorActivity> scenario=ActivityScenario.launch(ScheduleEditorActivity.create(context,date,"DINNER",first,"Món lịch thứ nhất"))){
            ScheduleEditorActivity editor=screen(ScheduleEditorActivity.class);
            time(editor,R.id.scheduleEditorStart,18,0);time(editor,R.id.scheduleEditorEnd,19,0);
            main(()->editor.findViewById(R.id.scheduleEditorSave).performClick());
            waitFor(()->editor.isFinishing());
            assertEquals(1,schedules().length());
        }
    }
}

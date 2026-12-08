package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.espresso.Espresso;
import java.net.URLEncoder;
import java.util.Calendar;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LiveSettingsDashboardTest extends LiveBackendTestSupport {
    private String token;
    @Before public void owner() throws Exception {
        registerFixture();token=login(email,FIXTURE_PASSWORD).json.getString("access_token");SessionManager.saveAccessToken(context,token);
    }
    private void text(Activity a,int id,String expected) throws Exception {
        AtomicBoolean done=new AtomicBoolean();long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
        while(System.nanoTime()<end){main(()->done.set(expected.contentEquals(((TextView)a.findViewById(id)).getText())));if(done.get())return;Thread.sleep(50);}fail("Dashboard did not refresh");
    }
    private View tagged(View root,int id){if(Integer.valueOf(id).equals(root.getTag()))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View found=tagged(((ViewGroup)root).getChildAt(i),id);if(found!=null)return found;}return null;}
    private void remove(Activity list,int recipe) throws Exception {
        AtomicBoolean done=new AtomicBoolean();long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
        while(System.nanoTime()<end){main(()->{View row=tagged(list.findViewById(R.id.recipeList),recipe);if(row!=null){row.findViewById(R.id.listRecipeRemove).performClick();done.set(true);}});if(done.get())break;Thread.sleep(50);}
        assertTrue(done.get());
        end=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
        while(System.nanoTime()<end){main(()->done.set(tagged(list.findViewById(R.id.recipeList),recipe)==null&&!((TextView)list.findViewById(R.id.recipeListStatus)).getText().toString().startsWith("Đang tải")));if(done.get())return;Thread.sleep(50);}fail("Removal did not finish");
    }
    @Test public void dashboardCountsNameNavigationAndLogoutRefreshFromRealBackend() throws Exception {
        ApiService api=ApiClient.getAuthenticatedClient(context).create(ApiService.class);
        JSONObject body=json("title","Dashboard Meal","cover_image_url","/uploads/fixture.png")
                .put("ingredients",new JSONArray().put(new JSONObject().put("name","Rice").put("amount",1).put("unit","cup")))
                .put("steps",new JSONArray().put(new JSONObject().put("step_number",1).put("instruction","Cook")));
        Result created=request(BuildConfig.API_BASE_URL.replaceAll("/$",""),"/api/recipes","POST",body,token);
        int recipe=created.json.getInt("id");assertTrue(api.toggleSaved(recipe).execute().isSuccessful());assertTrue(api.toggleFavorite(recipe).execute().isSuccessful());
        Calendar start=ScheduleDates.now();start.add(Calendar.HOUR_OF_DAY,2);Calendar end=(Calendar)start.clone();end.add(Calendar.HOUR_OF_DAY,1);
        String date=ScheduleDates.day(start);
        ApiService.ScheduleRequest schedule=new ApiService.ScheduleRequest(recipe,ScheduleDates.stamp(date,ScheduleDates.minutes(start)),ScheduleDates.stamp(ScheduleDates.day(end),ScheduleDates.minutes(end)),"DINNER",null);
        assertEquals(201,api.createSchedule(schedule).execute().code());
        int weekly=ScheduleDates.day(ScheduleDates.week(date)).equals(ScheduleDates.day(ScheduleDates.week(ScheduleDates.day(ScheduleDates.now()))))?1:0;
        try(ActivityScenario<Frame7SettingActivity> scenario=ActivityScenario.launch(Frame7SettingActivity.class)){
            Frame7SettingActivity settings=screen(Frame7SettingActivity.class);
            text(settings,R.id.tvSubtitle,"Quản lý tài khoản của Live Test User");main(()->settings.findViewById(R.id.btnActivity).performClick());
            Frame10Myactivity dashboard=screen(Frame10Myactivity.class);
            text(dashboard,R.id.tvUserName,"Live Test User");text(dashboard,R.id.tvSavedSubtitle,"1 công thức đã lưu");text(dashboard,R.id.tvFavoriteSubtitle,"1 công thức yêu thích");text(dashboard,R.id.tvCalendarSubtitle,weekly+" lịch nấu trong tuần này");
            main(()->dashboard.findViewById(R.id.btnSavedRecipes).performClick());Frame14SavedList saved=screen(Frame14SavedList.class);remove(saved,recipe);main(()->saved.findViewById(R.id.btnBack).performClick());
            assertSame(dashboard,screen(Frame10Myactivity.class));text(dashboard,R.id.tvSavedSubtitle,"0 công thức đã lưu");
            main(()->dashboard.findViewById(R.id.btnFavoriteRecipes).performClick());Frame12FavoritesList favorite=screen(Frame12FavoritesList.class);remove(favorite,recipe);main(()->favorite.findViewById(R.id.btnBack).performClick());
            text(screen(Frame10Myactivity.class),R.id.tvFavoriteSubtitle,"0 công thức yêu thích");
            main(()->dashboard.findViewById(R.id.btnEditHeader).performClick());Frame15ProfileDetails initialDetails=screen(Frame15ProfileDetails.class);text(initialDetails,R.id.etUsername,"Live Test User");
            main(()->initialDetails.findViewById(R.id.ivEditUsername).performClick());Frame16ChangeAccountName edit=screen(Frame16ChangeAccountName.class);ready(edit,R.id.btnSaveName);
            main(()->{input(edit,R.id.etNewAccountName,"Dashboard Updated Name");edit.findViewById(R.id.btnSaveName).performClick();});
            Frame15ProfileDetails current=screen(Frame15ProfileDetails.class);text(current,R.id.etUsername,"Dashboard Updated Name");main(()->current.findViewById(R.id.btnBack).performClick());
            text(screen(Frame10Myactivity.class),R.id.tvUserName,"Dashboard Updated Name");main(()->dashboard.findViewById(R.id.btnBack).performClick());
            text(screen(Frame7SettingActivity.class),R.id.tvSubtitle,"Quản lý tài khoản của Dashboard Updated Name");
            main(()->settings.findViewById(R.id.btnLogOut).performClick());dialog(false);assertTrue(SessionManager.hasAccessToken(context));
            main(()->settings.findViewById(R.id.btnLogOut).performClick());dialog(true);screen(LoginActivity.class);assertFalse(SessionManager.hasAccessToken(context));
            Espresso.pressBackUnconditionally();
        }
    }
    @Test public void calendarDeleteAndBothBackButtonsRefreshExistingDashboard() throws Exception {
        JSONObject recipeBody=json("title","Sync Calendar Meal","cover_image_url","/uploads/fixture.png")
                .put("ingredients",new JSONArray().put(new JSONObject().put("name","Rice").put("amount",1).put("unit","cup")))
                .put("steps",new JSONArray().put(new JSONObject().put("step_number",1).put("instruction","Cook")));
        String base=BuildConfig.API_BASE_URL.replaceAll("/$","");
        Result recipe=request(base,"/api/recipes","POST",recipeBody,token);assertEquals(201,recipe.status);
        Calendar start=ScheduleDates.now();start.add(Calendar.MINUTE,10);
        Calendar finish=(Calendar)start.clone();finish.add(Calendar.MINUTE,10);
        String day=ScheduleDates.day(start);
        JSONObject payload=json("scheduled_for",ScheduleDates.stamp(day,ScheduleDates.minutes(start)),
                "ends_at",ScheduleDates.stamp(ScheduleDates.day(finish),ScheduleDates.minutes(finish)),"meal","DINNER").put("recipe_id",recipe.json.getInt("id"));
        Result created=request(base,"/api/schedules","POST",payload,token);assertEquals(201,created.status);
        int scheduleId=created.json.getInt("id");
        boolean currentWeek=ScheduleDates.day(ScheduleDates.week(day)).equals(ScheduleDates.day(ScheduleDates.week(ScheduleDates.day(ScheduleDates.now()))));
        try(ActivityScenario<Frame7SettingActivity> scenario=ActivityScenario.launch(Frame7SettingActivity.class)){
            Frame7SettingActivity settings=screen(Frame7SettingActivity.class);
            main(()->settings.findViewById(R.id.btnActivity).performClick());
            Frame10Myactivity dashboard=screen(Frame10Myactivity.class);
            text(dashboard,R.id.tvCalendarSubtitle,(currentWeek?1:0)+" lịch nấu trong tuần này");
            main(()->dashboard.startActivity(Frame13CookingSchedule.createIntent(context,day)));
            Frame13CookingSchedule calendar=screen(Frame13CookingSchedule.class);
            AtomicBoolean loaded=new AtomicBoolean();long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
            while(System.nanoTime()<until){main(()->loaded.set(tagged(calendar.findViewById(R.id.scheduleDays),scheduleId)!=null));if(loaded.get())break;Thread.sleep(50);}
            assertTrue("Created schedule missing",loaded.get());
            main(()->tagged(calendar.findViewById(R.id.scheduleDays),scheduleId).findViewById(R.id.scheduleItemDelete).performClick());
            dialog(false);assertEquals(1,request(base,"/api/schedules","GET",null,token).array.length());
            main(()->tagged(calendar.findViewById(R.id.scheduleDays),scheduleId).findViewById(R.id.scheduleItemDelete).performClick());dialog(true);
            until=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
            while(System.nanoTime()<until){if(request(base,"/api/schedules","GET",null,token).array.length()==0)break;Thread.sleep(50);}
            assertEquals(0,request(base,"/api/schedules","GET",null,token).array.length());
            Espresso.pressBack();assertSame(dashboard,screen(Frame10Myactivity.class));
            text(dashboard,R.id.tvCalendarSubtitle,"0 lịch nấu trong tuần này");
            main(()->dashboard.findViewById(R.id.btnEditHeader).performClick());
            Frame15ProfileDetails details=screen(Frame15ProfileDetails.class);text(details,R.id.etUsername,"Live Test User");
            main(()->details.findViewById(R.id.ivEditUsername).performClick());
            Frame16ChangeAccountName editor=screen(Frame16ChangeAccountName.class);ready(editor,R.id.btnSaveName);
            main(()->input(editor,R.id.etNewAccountName,"Draft cancelled by Back"));
            Espresso.pressBack();assertSame(details,screen(Frame15ProfileDetails.class));text(details,R.id.etUsername,"Live Test User");
            main(()->details.findViewById(R.id.btnBack).performClick());assertSame(dashboard,screen(Frame10Myactivity.class));
            main(()->dashboard.findViewById(R.id.btnBack).performClick());assertSame(settings,screen(Frame7SettingActivity.class));
        }
        try(ActivityScenario<Frame10Myactivity> reopened=ActivityScenario.launch(Frame10Myactivity.class)){
            text(screen(Frame10Myactivity.class),R.id.tvCalendarSubtitle,"0 lịch nấu trong tuần này");
        }
    }
    private void dialog(boolean ok){Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(ok?android.R.id.button1:android.R.id.button2)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(androidx.test.espresso.action.ViewActions.click());}
    @Test public void expiredSessionCannotStayOnSettingsOrActivityDashboard() throws Exception {
        String expired=control("/expired-access?email="+URLEncoder.encode(email,"UTF-8"),null).json.getString("access_token");
        SessionManager.saveAccessToken(context,expired);
        try(ActivityScenario<Frame7SettingActivity> ignored=ActivityScenario.launch(Frame7SettingActivity.class)){screen(LoginActivity.class);assertFalse(SessionManager.hasAccessToken(context));}
        SessionManager.saveAccessToken(context,expired);
        try(ActivityScenario<Frame10Myactivity> ignored=ActivityScenario.launch(Frame10Myactivity.class)){screen(LoginActivity.class);assertFalse(SessionManager.hasAccessToken(context));}
    }
}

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

/** Real API/SQLite, with network faults confined to the loopback test harness. */
@RunWith(AndroidJUnit4.class)
public class LiveSessionSyncTest extends LiveBackendTestSupport {
    private String a, b, otherEmail, base, day;
    private int recipe, scheduleId;
    @Before public void accounts() throws Exception {
        registerFixture();
        a=login(email,FIXTURE_PASSWORD).json.getString("access_token");
        otherEmail="second-"+email;
        assertEquals(201,api("/api/auth/register",json("username",username+"b","email",otherEmail,"full_name","Second Account","password",FIXTURE_PASSWORD)).status);
        b=login(otherEmail,FIXTURE_PASSWORD).json.getString("access_token");
        base=BuildConfig.API_BASE_URL.replaceAll("/$","");
        SessionManager.saveAccessToken(context,a);
    }
    private Result auth(String path,String method,JSONObject body,String token) throws Exception {return request(base,path,method,body,token);}
    private JSONObject recipeBody(String privacy) throws Exception {
        return json("title","Account A Private Meal","privacy",privacy,"cover_image_url","/uploads/fixture.png")
            .put("ingredients",new JSONArray().put(new JSONObject().put("name","Rice").put("amount",1).put("unit","cup")))
            .put("steps",new JSONArray().put(new JSONObject().put("step_number",1).put("instruction","Cook")));
    }
    private void seed(String reader) throws Exception {
        Result result=auth("/api/recipes","POST",recipeBody("PUBLIC"),a);assertEquals(201,result.status);recipe=result.json.getInt("id");
        for(String action:new String[]{"save","favorite"})assertEquals(200,auth("/api/recipes/"+recipe+"/"+action,"POST",new JSONObject(),reader).status);
        Calendar start=ScheduleDates.now();start.add(Calendar.MINUTE,15);Calendar finish=(Calendar)start.clone();finish.add(Calendar.MINUTE,15);day=ScheduleDates.day(start);
        JSONObject body=json("scheduled_for",ScheduleDates.stamp(day,ScheduleDates.minutes(start)),"ends_at",ScheduleDates.stamp(ScheduleDates.day(finish),ScheduleDates.minutes(finish)),"meal","DINNER").put("recipe_id",recipe);
        Result scheduled=auth("/api/schedules","POST",body,reader);assertEquals(201,scheduled.status);scheduleId=scheduled.json.getInt("id");
    }
    private void waitFor(java.util.function.BooleanSupplier condition) throws Exception {
        AtomicBoolean ok=new AtomicBoolean();long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(14);
        while(System.nanoTime()<until){main(()->ok.set(condition.getAsBoolean()));if(ok.get())return;Thread.sleep(50);}fail("Expected UI state did not arrive");
    }
    private String value(Activity activity,int id){return ((TextView)activity.findViewById(id)).getText().toString();}
    private void text(Activity activity,int id,String expected) throws Exception {waitFor(()->expected.equals(value(activity,id)));}
    private View tagged(View root,int tag){if(Integer.valueOf(tag).equals(root.getTag()))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View result=tagged(((ViewGroup)root).getChildAt(i),tag);if(result!=null)return result;}return null;}
    private void fault(String id,String path,String method,int delay,int status) throws Exception {
        JSONObject body=json("id",id,"path",path,"method",method).put("delay",delay);if(status>0)body.put("status",status);
        assertEquals(200,control("/fault-next",body).status);
    }
    private void fired(String id) throws Exception {
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(System.nanoTime()<until){JSONArray entries=control("/fault-state",null).json.getJSONArray("fired");for(int i=0;i<entries.length();i++)if(id.equals(entries.getString(i)))return;Thread.sleep(50);}fail("Fault did not intercept a real request");
    }
    @Test public void switchingAccountClearsOldProfileEvenWhenNewReadFails() throws Exception {
        try(ActivityScenario<Frame15ProfileDetails> scenario=ActivityScenario.launch(Frame15ProfileDetails.class)){
            text(screen(Frame15ProfileDetails.class),R.id.etGmail,email);
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED);
            fault(username,"/api/profile/me","GET",0,503);
            SessionManager.saveAccessToken(context,b);
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
            fired(username);
            Frame15ProfileDetails details=screen(Frame15ProfileDetails.class);
            text(details,R.id.etGmail,"");text(details,R.id.etPhone,"");text(details,R.id.etUsername,"");
            scenario.recreate();text(screen(Frame15ProfileDetails.class),R.id.etGmail,otherEmail);
        }
    }
    @Test public void lateProfileAndLateUnauthorizedCannotOverwriteNewSession() throws Exception {
        fault(username,"/api/profile/me","GET",3,0);
        try(ActivityScenario<Frame15ProfileDetails> scenario=ActivityScenario.launch(Frame15ProfileDetails.class)){
            fired(username);
            SessionManager.saveAccessToken(context,b);
            // No lifecycle refresh yet: the old request itself must be rejected.
            Thread.sleep(3500);
            text(screen(Frame15ProfileDetails.class),R.id.etGmail,"");
            scenario.recreate();text(screen(Frame15ProfileDetails.class),R.id.etGmail,otherEmail);
        }
        String expired=control("/expired-access?email="+URLEncoder.encode(email,"UTF-8"),null).json.getString("access_token");
        SessionManager.saveAccessToken(context,expired);
        fault(username+"401","/api/profile/me","GET",3,0);
        try(ActivityScenario<Frame15ProfileDetails> scenario=ActivityScenario.launch(Frame15ProfileDetails.class)){
            fired(username+"401");SessionManager.saveAccessToken(context,b);
            scenario.recreate();text(screen(Frame15ProfileDetails.class),R.id.etGmail,otherEmail);
            Thread.sleep(3500);assertTrue("New login session must survive the old response",b.equals(SessionManager.getAccessToken(context)));
            assertNotNull(screen(Frame15ProfileDetails.class));
        }
    }
    @Test public void delayedOwnerProfileAndPrivateRecipeCannotRenderAfterAccountSwitch() throws Exception {
        fault(username,"/api/profile/me","GET",3,0);
        try(ActivityScenario<Frame25MyProfileActivity> scenario=ActivityScenario.launch(Frame25MyProfileActivity.class)){
            fired(username);SessionManager.saveAccessToken(context,b);Thread.sleep(3500);
            Frame25MyProfileActivity profile=screen(Frame25MyProfileActivity.class);
            main(()->assertNotEquals("Live Test User",value(profile,R.id.tvProfileFullName)));
            scenario.recreate();text(screen(Frame25MyProfileActivity.class),R.id.tvProfileFullName,"Second Account");
        }
        SessionManager.saveAccessToken(context,a);seed(a);
        assertEquals(200,auth("/api/recipes/"+recipe,"PUT",recipeBody("ONLY_ME"),a).status);
        fault(username+"recipe","/api/recipes/"+recipe,"GET",3,0);
        try(ActivityScenario<CatalogRecipeDetailActivity> scenario=ActivityScenario.launch(CatalogRecipeDetailActivity.createIntent(context,recipe))){
            fired(username+"recipe");SessionManager.saveAccessToken(context,b);Thread.sleep(3500);
            CatalogRecipeDetailActivity detail=screen(CatalogRecipeDetailActivity.class);
            main(()->assertEquals(View.GONE,detail.findViewById(R.id.recipeOverviewCard).getVisibility()));
            scenario.recreate();CatalogRecipeDetailActivity refreshed=screen(CatalogRecipeDetailActivity.class);
            waitFor(()->!value(refreshed,R.id.recipeDetailStatus).startsWith("Đang tải"));
            main(()->assertEquals(View.GONE,refreshed.findViewById(R.id.recipeOverviewCard).getVisibility()));
        }
    }
    @Test public void logoutThenRealLoginDoesNotLeakPreviousAccountData() throws Exception {
        seed(a);
        try(ActivityScenario<Frame7SettingActivity> scenario=ActivityScenario.launch(Frame7SettingActivity.class)){
            Frame7SettingActivity settings=screen(Frame7SettingActivity.class);text(settings,R.id.tvSubtitle,"Quản lý tài khoản của Live Test User");
            main(()->settings.findViewById(R.id.btnLogOut).performClick());
            Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(android.R.id.button1)).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(androidx.test.espresso.action.ViewActions.click());
            LoginActivity login=screen(LoginActivity.class);assertFalse(SessionManager.hasAccessToken(context));waitFor(settings::isDestroyed);
            main(()->{input(login,R.id.edtLoginIdentifier,otherEmail);input(login,R.id.edtPassword,FIXTURE_PASSWORD);login.findViewById(R.id.btnDangNhap).performClick();});
            screen(ManHinhChinhActivity.class);
            try(ActivityScenario<Frame15ProfileDetails> details=ActivityScenario.launch(Frame15ProfileDetails.class)){text(screen(Frame15ProfileDetails.class),R.id.etGmail,otherEmail);}
            try(ActivityScenario<Frame14SavedList> saved=ActivityScenario.launch(Frame14SavedList.class)){text(screen(Frame14SavedList.class),R.id.recipeListStatus,"Chưa có công thức đã lưu");}
            try(ActivityScenario<Frame12FavoritesList> favorites=ActivityScenario.launch(Frame12FavoritesList.class)){text(screen(Frame12FavoritesList.class),R.id.recipeListStatus,"Chưa có công thức yêu thích");}
            try(ActivityScenario<Frame13CookingSchedule> calendar=ActivityScenario.launch(Frame13CookingSchedule.createIntent(context,day))){Frame13CookingSchedule c=screen(Frame13CookingSchedule.class);waitFor(()->!value(c,R.id.scheduleStatus).startsWith("Đang tải"));main(()->assertNull(tagged(c.findViewById(R.id.scheduleDays),scheduleId)));}
            String current=SessionManager.getAccessToken(context);
            assertEquals(0,auth("/api/recipes/saved/me","GET",null,current).array.length());
            assertEquals(0,auth("/api/recipes/favorites/me","GET",null,current).array.length());
            assertEquals(0,auth("/api/schedules","GET",null,current).array.length());
            assertEquals(1,auth("/api/recipes/saved/me","GET",null,a).array.length());
        }
    }
    @Test public void expiryClearsExistingScreensAndRedirectsToLogin() throws Exception {
        seed(a);
        String expired=control("/expired-access?email="+URLEncoder.encode(email,"UTF-8"),null).json.getString("access_token");
        for(Class<? extends Activity> type:new Class[]{Frame15ProfileDetails.class,Frame14SavedList.class,Frame12FavoritesList.class,Frame13CookingSchedule.class,Frame10Myactivity.class}){
            SessionManager.saveAccessToken(context,a);
            try(ActivityScenario<? extends Activity> scenario=ActivityScenario.launch(type)){
                Activity previous=screen(type);
                if(type==Frame15ProfileDetails.class)text(previous,R.id.etGmail,email);
                scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED);SessionManager.saveAccessToken(context,expired);
                scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);screen(LoginActivity.class);
                assertFalse(SessionManager.hasAccessToken(context));waitFor(previous::isDestroyed);
            }
        }
    }
    @Test public void networkTimeoutRetriesAndLostUnsaveResponseMatchesDatabase() throws Exception {
        seed(a);
        fault(username,"/api/recipes/saved/me","GET",12,0);
        try(ActivityScenario<Frame14SavedList> scenario=ActivityScenario.launch(Frame14SavedList.class)){
            Frame14SavedList list=screen(Frame14SavedList.class);
            waitFor(()->value(list,R.id.recipeListStatus).contains("Không thể kết nối"));
            main(()->assertEquals(0,((ViewGroup)list.findViewById(R.id.recipeList)).getChildCount()));
            main(()->list.findViewById(R.id.recipeListRetry).performClick());waitFor(()->tagged(list.findViewById(R.id.recipeList),recipe)!=null);
            fault(username+"toggle","/api/recipes/"+recipe+"/save","POST",12,0);
            main(()->tagged(list.findViewById(R.id.recipeList),recipe).findViewById(R.id.listRecipeRemove).performClick());
            text(list,R.id.recipeListStatus,"Chưa có công thức đã lưu");
            assertEquals(0,auth("/api/recipes/saved/me","GET",null,a).array.length());
            assertEquals(1,auth("/api/recipes/favorites/me","GET",null,a).array.length());
        }
    }
    @Test public void privateRecipeRefreshHidesDetailsAcrossListsAndCalendar() throws Exception {
        seed(b);SessionManager.saveAccessToken(context,b);
        try(ActivityScenario<Frame14SavedList> scenario=ActivityScenario.launch(Frame14SavedList.class)){
            Frame14SavedList list=screen(Frame14SavedList.class);waitFor(()->tagged(list.findViewById(R.id.recipeList),recipe)!=null);
            assertEquals(200,auth("/api/recipes/"+recipe,"PUT",recipeBody("ONLY_ME"),a).status);
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED);scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
            waitFor(()->{View row=tagged(list.findViewById(R.id.recipeList),recipe);return row!=null && "Công thức không còn khả dụng".equals(value((TextView)row.findViewById(R.id.listRecipeTitle)));});
            main(()->assertFalse(tagged(list.findViewById(R.id.recipeList),recipe).isClickable()));
        }
        try(ActivityScenario<Frame12FavoritesList> favorites=ActivityScenario.launch(Frame12FavoritesList.class)){
            Frame12FavoritesList list=screen(Frame12FavoritesList.class);waitFor(()->tagged(list.findViewById(R.id.recipeList),recipe)!=null);
            main(()->assertEquals("Công thức không còn khả dụng",value((TextView)tagged(list.findViewById(R.id.recipeList),recipe).findViewById(R.id.listRecipeTitle))));
        }
        JSONArray schedules=auth("/api/schedules","GET",null,b).array;int scheduleId=schedules.getJSONObject(0).getInt("id");
        assertFalse(schedules.getJSONObject(0).getBoolean("available"));
        try(ActivityScenario<Frame13CookingSchedule> scenario=ActivityScenario.launch(Frame13CookingSchedule.createIntent(context,day))){
            Frame13CookingSchedule calendar=screen(Frame13CookingSchedule.class);waitFor(()->tagged(calendar.findViewById(R.id.scheduleDays),scheduleId)!=null);
            main(()->{View row=tagged(calendar.findViewById(R.id.scheduleDays),scheduleId);assertFalse(row.isClickable());assertFalse(value((TextView)row.findViewById(R.id.scheduleItemTitle)).contains("Account A Private Meal"));});
        }
        assertEquals(403,auth("/api/recipes/"+recipe,"GET",null,b).status);
    }
    private String value(TextView view){return view.getText().toString();}
}

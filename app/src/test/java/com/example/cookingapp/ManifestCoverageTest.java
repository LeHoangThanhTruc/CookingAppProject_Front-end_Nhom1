package com.example.cookingapp;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.Test;

public class ManifestCoverageTest {
    private static final String[] ACTIVITIES = {
            "WelcomeActivity", "LoginActivity", "RegisterActivity", "ForgotPasswordActivity",
            "ResetPasswordActivity", "ManHinhChinhActivity", "SearchActivity", "CatalogRecipeDetailActivity",
            "ReviewActivity", "MainActivity", "PlaceholderActivity", "Frame7SettingActivity",
            "Frame10Myactivity", "Frame11Dadanhgia",
            "Frame12FavoritesList", "Frame13CookingSchedule", "Frame14SavedList", "Frame15ProfileDetails",
            "Frame16ChangeAccountName", "Frame17ChangeGmailAddress", "Frame18EnterGmailOTP",
            "Frame19ChangePhoneNumber", "Frame23EnterCurrentPassword", "Frame25MyProfileActivity",
            "Frame26BioActivity", "Frame27FriendsActivity", "Frame31CreateRecipeActivity",
            "Frame32PrivacyActivity", };

    @Test
    public void everyActivityExistsAndIsDeclared() throws Exception {
        Path manifest = Paths.get("src/main/AndroidManifest.xml");
        if (!Files.exists(manifest)) {
            manifest = Paths.get("app/src/main/AndroidManifest.xml");
        }
        String xml = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);

        for (String activity : ACTIVITIES) {
            Class.forName("com.example.cookingapp." + activity);
            assertTrue(activity + " is missing from AndroidManifest.xml",
                    xml.contains("android:name=\"." + activity + "\""));
        }
    }
    @Test
    public void retiredActivitiesAreAbsentFromManifestAndSource() throws Exception {
        Path main = Paths.get("src/main");
        if (!Files.exists(main)) main = Paths.get("app/src/main");
        String manifest = new String(Files.readAllBytes(main.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        for (String activity : new String[]{"Frame8Language","Frame9Contactus","Frame20SelectAMethod","Frame21OTPZalo","Frame22OTPSDT","Frame24OtherProfileActivity","Frame28FollowingActivity","Frame29MessagesActivity","Frame30ChatDetailActivity","Frame33NotificationsActivity","Frame34OtherBioActivity"}) {
            assertFalse(activity, manifest.contains("android:name=\"." + activity + "\""));
            assertFalse(activity, Files.exists(main.resolve("java/com/example/cookingapp/" + activity + ".java")));
        }
    }
    @Test
    public void removedIntegrationsHaveNoFrontendEntryPoints() throws Exception {
        Path main = Paths.get("src/main");
        if (!Files.exists(main)) main = Paths.get("app/src/main");
        String manifest = new String(Files.readAllBytes(main.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        assertFalse(manifest.contains("com.facebook"));
        for (java.lang.reflect.Method method : ApiService.class.getDeclaredMethods()) {
            assertFalse("Retired API remains: " + method.getName(), java.util.Arrays.asList(
                    "sendMessage", "getConversation", "getConversations", "sharePostToMessage",
                    "getFollowing", "toggleFollow", "getNotifications", "markNotificationRead", "deleteNotification")
                    .contains(method.getName()));
        }
        assertFalse(Files.exists(main.resolve("java/com/example/cookingapp/FriendAdapter.java")));
        assertFalse(Files.exists(main.resolve("res/layout/item_friend_share.xml")));
    }
}

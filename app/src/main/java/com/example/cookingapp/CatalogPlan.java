package com.example.cookingapp;
import java.util.List;
public final class CatalogPlan {
 public static class Review {public int id,recipe_id,rating; public String title,content,cover_image_url,created_at,updated_at;}
 public static class Slot {public int id; public String schedule_date,meal_type,start_time,end_time; public List<Item> items;}
 public static class Item {public int id,recipe_id; public String title,cover_image_url; public int available;}
 public static class Request {public String schedule_date,meal_type,start_time,end_time; public int recipe_id; public Request(String d,String m){schedule_date=d;meal_type=m;}}
}

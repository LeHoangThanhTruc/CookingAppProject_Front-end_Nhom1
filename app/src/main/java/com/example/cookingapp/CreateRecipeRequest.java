package com.example.cookingapp;

import java.util.ArrayList;
import java.util.List;

public class CreateRecipeRequest {

    public String title;
    public String description;
    public String cover_image_url;

    public int servings;
    public int servings_to;

    public int cooking_time;
    public String cooking_time_unit;

    public String difficulty;
    public String privacy;

    public List<IngredientInput> ingredients =
            new ArrayList<>();

    public List<MediaInput> ingredient_media =
            new ArrayList<>();

    public List<StepInput> steps =
            new ArrayList<>();

    public static class IngredientInput {

        public String name;
        public double amount;
        public String unit;

        public IngredientInput(
                String name,
                double amount,
                String unit
        ) {
            this.name = name;
            this.amount = amount;
            this.unit = unit;
        }
    }

    public static class MediaInput {

        public String media_url;
        public String media_type;

        public MediaInput(
                String mediaUrl,
                String mediaType
        ) {
            this.media_url = mediaUrl;
            this.media_type = mediaType;
        }
    }

    public static class StepInput {

        public int step_number;
        public String instruction;

        public List<MediaInput> media_list =
                new ArrayList<>();

        public StepInput(
                int stepNumber,
                String instruction
        ) {
            this.step_number = stepNumber;
            this.instruction = instruction;
        }
    }
}
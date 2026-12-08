package com.example.cookingapp;

import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

public class RecipeDraft {

    private final String title;
    private final String description;
    private final Uri coverUri;

    private final int servings;
    private final int servingsTo;

    private final int cookingTime;
    private final String cookingTimeUnit;

    private final String difficulty;
    private final String privacy;

    private final List<RecipeIngredientDraft> ingredients;

    private final List<SelectedPostMedia> ingredientMedia;

    private final List<RecipeStepDraft> steps;

    public RecipeDraft(
            String title,
            String description,
            Uri coverUri,
            int servings,
            int servingsTo,
            int cookingTime,
            String cookingTimeUnit,
            String difficulty,
            String privacy,
            List<RecipeIngredientDraft> ingredients,
            List<SelectedPostMedia> ingredientMedia,
            List<RecipeStepDraft> steps
    ) {
        this.title = title;
        this.description = description;
        this.coverUri = coverUri;
        this.servings = servings;
        this.servingsTo = servingsTo;
        this.cookingTime = cookingTime;
        this.cookingTimeUnit = cookingTimeUnit;
        this.difficulty = difficulty;
        this.privacy = privacy;

        this.ingredients = new ArrayList<>(ingredients);

        this.ingredientMedia = new ArrayList<>(ingredientMedia);

        this.steps = new ArrayList<>(steps);
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Uri getCoverUri() {
        return coverUri;
    }

    public int getServings() {
        return servings;
    }

    public int getServingsTo() {
        return servingsTo;
    }

    public int getCookingTime() {
        return cookingTime;
    }

    public String getCookingTimeUnit() {
        return cookingTimeUnit;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public String getPrivacy() {
        return privacy;
    }

    public List<RecipeIngredientDraft> getIngredients() {
        return new ArrayList<>(ingredients);
    }

    public List<SelectedPostMedia> getIngredientMedia() {
        return new ArrayList<>(ingredientMedia);
    }

    public List<RecipeStepDraft> getSteps() {
        return new ArrayList<>(steps);
    }
}
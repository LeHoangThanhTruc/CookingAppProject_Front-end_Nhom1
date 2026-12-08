package com.example.cookingapp;

import java.util.ArrayList;
import java.util.List;

public class RecipeStepDraft {

    private final int stepNumber;
    private final String instruction;

    private final List<SelectedPostMedia> mediaList;

    public RecipeStepDraft(
            int stepNumber,
            String instruction,
            List<SelectedPostMedia> mediaList
    ) {
        this.stepNumber = stepNumber;
        this.instruction = instruction;
        this.mediaList = new ArrayList<>(mediaList);
    }

    public int getStepNumber() {
        return stepNumber;
    }

    public String getInstruction() {
        return instruction;
    }

    public List<SelectedPostMedia> getMediaList() {
        return new ArrayList<>(mediaList);
    }
}
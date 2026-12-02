package com.example.cookingapp;

public class RecipeIngredientDraft {

    private final String name;
    private final double amount;
    private final String unit;

    public RecipeIngredientDraft(
            String name,
            double amount,
            String unit
    ) {
        this.name = name;
        this.amount = amount;
        this.unit = unit;
    }

    public String getName() {
        return name;
    }

    public double getAmount() {
        return amount;
    }

    public String getUnit() {
        return unit;
    }
}
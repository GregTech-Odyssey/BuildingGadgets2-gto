package com.direwolf20.buildinggadgets2.datagen;

import com.direwolf20.buildinggadgets2.setup.Registration;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.Tags;

import java.util.function.Consumer;

public class BG2Recipes extends RecipeProvider {

    public BG2Recipes(PackOutput packOutput) {
        super(packOutput);
    }

    @Override
    protected void buildRecipes(Consumer<FinishedRecipe> consumer) {
        //Gadgets
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, Registration.Matter_Manipulator.get())
                .pattern("iri")
                .pattern("drd")
                .pattern("ili")
                .define('r', Tags.Items.DUSTS_REDSTONE)
                .define('i', Tags.Items.INGOTS_IRON)
                .define('d', Tags.Items.GEMS_DIAMOND)
                .define('l', Tags.Items.GEMS_LAPIS)
                .group("buildinggadgets2")
                .unlockedBy("has_diamond", InventoryChangeTrigger.TriggerInstance.hasItems(Items.DIAMOND))
                .save(consumer);

        //Blocks
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, Registration.TemplateManager.get())
                .pattern("iri")
                .pattern("prp")
                .pattern("ili")
                .define('r', Tags.Items.DUSTS_REDSTONE)
                .define('i', Tags.Items.INGOTS_IRON)
                .define('p', Items.PAPER)
                .define('l', Tags.Items.GEMS_LAPIS)
                .group("buildinggadgets2")
                .unlockedBy("has_paper", InventoryChangeTrigger.TriggerInstance.hasItems(Items.PAPER))
                .save(consumer);
    }
}
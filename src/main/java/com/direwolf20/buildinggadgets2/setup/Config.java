package com.direwolf20.buildinggadgets2.setup;

import com.gregtechceu.gtceu.api.GTValues;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

public class Config {
    public static final ForgeConfigSpec.Builder COMMON_BUILDER = new ForgeConfigSpec.Builder();

    public static final String CATEGORY_GENERAL = "general";
    public static final String CATEGORY_POWER = "power";
    public static final String SUBCATEGORY_MATTER_MANIPULATOR = "matter_manipulator";

    public static ForgeConfigSpec COMMON_SPEC;

    public static ForgeConfigSpec.LongValue MATTER_MANIPULATOR_MAXPOWER;
    public static ForgeConfigSpec.LongValue MATTER_MANIPULATOR_COST;
    public static ForgeConfigSpec.IntValue MATTER_MANIPULATOR_TIER;

    public static ForgeConfigSpec.IntValue RAYTRACE_RANGE;
    public static ForgeConfigSpec.BooleanValue DYNAMIC_ENERGY_COST;
    public static ForgeConfigSpec.DoubleValue DISTANCE_COST_FACTOR;

    public static void register() {
        COMMON_BUILDER.comment("General settings").push(CATEGORY_GENERAL);
        generalConfig();
        COMMON_BUILDER.pop();

        COMMON_BUILDER.comment("EU Power settings").push(CATEGORY_POWER);
        powerConfig();
        COMMON_BUILDER.pop();

        COMMON_SPEC = COMMON_BUILDER.build();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, COMMON_SPEC);
    }

    public static boolean isLoaded() {
        return COMMON_SPEC != null && COMMON_SPEC.isLoaded();
    }

    private static void generalConfig() {
        RAYTRACE_RANGE = COMMON_BUILDER.comment("Maximum distance you can build at (further capped by gadget MK tier)")
                .defineInRange("rayTraceRange", 128, 1, 256);
        DYNAMIC_ENERGY_COST = COMMON_BUILDER.comment("Scale EU cost by block hardness, block-entity multiplier, and distance squared (GTNH Matter Manipulator formula)")
                .define("dynamicEnergyCost", true);
        DISTANCE_COST_FACTOR = COMMON_BUILDER.comment("Additional EU per block of squared distance when dynamicEnergyCost is enabled")
                .defineInRange("distanceCostFactor", 0.25D, 0.0D, 100.0D);
    }

    private static void powerConfig() {
        COMMON_BUILDER.comment("Matter Manipulator").push(SUBCATEGORY_MATTER_MANIPULATOR);
        MATTER_MANIPULATOR_MAXPOWER = COMMON_BUILDER.comment("Maximum EU capacity for the Matter Manipulator")
                .defineInRange("maxPowerEU", 64_000_000L, 0L, Long.MAX_VALUE);
        MATTER_MANIPULATOR_COST = COMMON_BUILDER.comment("Base EU cost per block operation")
                .defineInRange("baseCostEU", 64L, 0L, Long.MAX_VALUE);
        MATTER_MANIPULATOR_TIER = COMMON_BUILDER.comment("GregTech voltage tier (0=ULV..14=MAX)")
                .defineInRange("tier", GTValues.ZPM, GTValues.ULV, GTValues.MAX);
        COMMON_BUILDER.pop();
    }
}

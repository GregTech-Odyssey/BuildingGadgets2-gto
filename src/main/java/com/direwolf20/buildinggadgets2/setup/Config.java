package com.direwolf20.buildinggadgets2.setup;

import com.gregtechceu.gtceu.api.GTValues;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

public class Config {
    public static final ForgeConfigSpec.Builder COMMON_BUILDER = new ForgeConfigSpec.Builder();

    public static final String CATEGORY_GENERAL = "general";
    public static final String CATEGORY_POWER = "power";
    public static final String SUBCATEGORY_BUILDINGGADGET = "building_gadget";
    public static final String SUBCATEGORY_EXCHANGINGGADGET = "exchanging_gadget";
    public static final String SUBCATEGORY_CUTPASTEGADGET = "cutpaste_gadget";
    public static final String SUBCATEGORY_COPYPASTEGADGET = "copypaste_gadget";
    public static final String SUBCATEGORY_DESTRUCTIONGADGET = "destruction_gadget";

    public static ForgeConfigSpec COMMON_SPEC;

    public static ForgeConfigSpec.LongValue BUILDINGGADGET_MAXPOWER;
    public static ForgeConfigSpec.LongValue BUILDINGGADGET_COST;
    public static ForgeConfigSpec.IntValue BUILDINGGADGET_TIER;

    public static ForgeConfigSpec.LongValue EXCHANGINGGADGET_MAXPOWER;
    public static ForgeConfigSpec.LongValue EXCHANGINGGADGET_COST;
    public static ForgeConfigSpec.IntValue EXCHANGINGGADGET_TIER;

    public static ForgeConfigSpec.LongValue CUTPASTEGADGET_MAXPOWER;
    public static ForgeConfigSpec.LongValue CUTPASTEGADGET_NEWCOST;
    public static ForgeConfigSpec.IntValue CUTPASTEGADGET_TIER;

    public static ForgeConfigSpec.LongValue COPYPASTEGADGET_MAXPOWER;
    public static ForgeConfigSpec.LongValue COPYPASTEGADGET_COST;
    public static ForgeConfigSpec.IntValue COPYPASTEGADGET_TIER;

    public static ForgeConfigSpec.LongValue DESTRUCTIONGADGET_MAXPOWER;
    public static ForgeConfigSpec.LongValue DESTRUCTIONGADGET_COST;
    public static ForgeConfigSpec.IntValue DESTRUCTIONGADGET_TIER;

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
        COMMON_BUILDER.comment("Building Gadget").push(SUBCATEGORY_BUILDINGGADGET);
        BUILDINGGADGET_MAXPOWER = COMMON_BUILDER.comment("Maximum EU capacity for the Building Gadget")
                .defineInRange("maxPowerEU", 4_000_000L, 0L, Long.MAX_VALUE);
        BUILDINGGADGET_COST = COMMON_BUILDER.comment("Base EU cost per block placed")
                .defineInRange("baseCostEU", 64L, 0L, Long.MAX_VALUE);
        BUILDINGGADGET_TIER = COMMON_BUILDER.comment("GregTech voltage tier (0=ULV..14=MAX)")
                .defineInRange("tier", GTValues.HV, GTValues.ULV, GTValues.MAX);
        COMMON_BUILDER.pop();

        COMMON_BUILDER.comment("Exchanging Gadget").push(SUBCATEGORY_EXCHANGINGGADGET);
        EXCHANGINGGADGET_MAXPOWER = COMMON_BUILDER.comment("Maximum EU capacity for the Exchanging Gadget")
                .defineInRange("maxPowerEU", 4_000_000L, 0L, Long.MAX_VALUE);
        EXCHANGINGGADGET_COST = COMMON_BUILDER.comment("Base EU cost per block exchanged")
                .defineInRange("baseCostEU", 128L, 0L, Long.MAX_VALUE);
        EXCHANGINGGADGET_TIER = COMMON_BUILDER.comment("GregTech voltage tier (0=ULV..14=MAX)")
                .defineInRange("tier", GTValues.HV, GTValues.ULV, GTValues.MAX);
        COMMON_BUILDER.pop();

        COMMON_BUILDER.comment("Cut Paste Gadget").push(SUBCATEGORY_CUTPASTEGADGET);
        CUTPASTEGADGET_MAXPOWER = COMMON_BUILDER.comment("Maximum EU capacity for the Cut and Paste Gadget")
                .defineInRange("maxPowerEU", 64_000_000L, 0L, Long.MAX_VALUE);
        CUTPASTEGADGET_NEWCOST = COMMON_BUILDER.comment("Base EU cost per block - Checked during CUT, Charged during PASTE")
                .defineInRange("baseCostEU", 256L, 0L, Long.MAX_VALUE);
        CUTPASTEGADGET_TIER = COMMON_BUILDER.comment("GregTech voltage tier (0=ULV..14=MAX)")
                .defineInRange("tier", GTValues.IV, GTValues.ULV, GTValues.MAX);
        COMMON_BUILDER.pop();

        COMMON_BUILDER.comment("Copy Paste Gadget").push(SUBCATEGORY_COPYPASTEGADGET);
        COPYPASTEGADGET_MAXPOWER = COMMON_BUILDER.comment("Maximum EU capacity for the Copy and Paste Gadget")
                .defineInRange("maxPowerEU", 16_000_000L, 0L, Long.MAX_VALUE);
        COPYPASTEGADGET_COST = COMMON_BUILDER.comment("Base EU cost per block Paste (Copy is Free)")
                .defineInRange("baseCostEU", 128L, 0L, Long.MAX_VALUE);
        COPYPASTEGADGET_TIER = COMMON_BUILDER.comment("GregTech voltage tier (0=ULV..14=MAX)")
                .defineInRange("tier", GTValues.EV, GTValues.ULV, GTValues.MAX);
        COMMON_BUILDER.pop();

        COMMON_BUILDER.comment("Destruction Gadget").push(SUBCATEGORY_DESTRUCTIONGADGET);
        DESTRUCTIONGADGET_MAXPOWER = COMMON_BUILDER.comment("Maximum EU capacity for the Destruction Gadget")
                .defineInRange("maxPowerEU", 16_000_000L, 0L, Long.MAX_VALUE);
        DESTRUCTIONGADGET_COST = COMMON_BUILDER.comment("Base EU cost per block Destroyed")
                .defineInRange("baseCostEU", 256L, 0L, Long.MAX_VALUE);
        DESTRUCTIONGADGET_TIER = COMMON_BUILDER.comment("GregTech voltage tier (0=ULV..14=MAX)")
                .defineInRange("tier", GTValues.EV, GTValues.ULV, GTValues.MAX);
        COMMON_BUILDER.pop();
    }
}

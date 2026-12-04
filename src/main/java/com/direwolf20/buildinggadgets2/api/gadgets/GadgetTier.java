package com.direwolf20.buildinggadgets2.api.gadgets;

import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.gregtechceu.gtceu.api.GTValues;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * GTNH Matter Manipulator tier levels (MK0-MK3) governing range, speed, ME access, and auto-crafting.
 */
public enum GadgetTier {
    MK0("MK0", GTValues.HV, 32, 1, false, false),
    MK1("MK1", GTValues.IV, 64, 3, true, false),
    MK2("MK2", GTValues.LuV, 128, 13, true, false),
    MK3("MK3", GTValues.ZPM, 128, 26, true, true);

    public static final String NBT_TIER = "mm_tier";
    private static final GadgetTier[] VALUES = values();

    public final String displayName;
    public final int voltageTier;
    public final int maxRange;
    public final int blocksPerTick;
    public final boolean canAccessME;
    public final boolean canAutoCraft;

    GadgetTier(String displayName, int voltageTier, int maxRange, int blocksPerTick, boolean canAccessME, boolean canAutoCraft) {
        this.displayName = displayName;
        this.voltageTier = voltageTier;
        this.maxRange = maxRange;
        this.blocksPerTick = blocksPerTick;
        this.canAccessME = canAccessME;
        this.canAutoCraft = canAutoCraft;
    }

    public static GadgetTier get(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(NBT_TIER)) {
            int ord = tag.getByte(NBT_TIER);
            if (ord >= 0 && ord < VALUES.length) return VALUES[ord];
        }
        if (stack.getItem() instanceof BaseGadget gadget) {
            return gadget.getDefaultGadgetTier();
        }
        return MK1;
    }

    public static void set(ItemStack stack, GadgetTier tier) {
        stack.getOrCreateTag().putByte(NBT_TIER, (byte) tier.ordinal());
    }
}

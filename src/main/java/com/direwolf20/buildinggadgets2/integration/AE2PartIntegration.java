package com.direwolf20.buildinggadgets2.integration;

import com.direwolf20.buildinggadgets2.util.BuildingUtils;
import com.direwolf20.buildinggadgets2.util.DimBlockPos;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.implementations.parts.ICablePart;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.core.definitions.AEBlocks;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * AE2 Cable Bus integration for copying, rotating, pasting, and line-placing AE2 cables and parts.
 */
public final class AE2PartIntegration {

    public static final String TAG_AE2_PARTS = "bg2_ae2_parts";
    public static final String NBT_PICKED_CABLE = "ae2cable";

    private static final String KEY_PARTS = "parts";
    private static final String KEY_SIDE = "side";
    private static final String KEY_ITEM = "item";
    private static final String KEY_DATA = "data";
    private static final byte SIDE_CENTER = -1;
    private static final Direction[] DIRECTIONS = Direction.values();

    private AE2PartIntegration() {}

    public static boolean isCableBus(BlockState state) {
        return state.is(AEBlocks.CABLE_BUS.block());
    }

    public static boolean isPartConfigTag(@Nullable CompoundTag tag) {
        return tag != null && tag.getBoolean(TAG_AE2_PARTS);
    }

    public static boolean isCableItem(Item item) {
        return item instanceof IPartItem<?> partItem && ICablePart.class.isAssignableFrom(partItem.getPartClass());
    }

    @Nullable
    public static ResourceLocation getCenterCableId(@Nullable BlockEntity be) {
        if (!(be instanceof IPartHost host)) return null;
        IPart center = host.getPart(null);
        if (center == null) return null;
        Item item = center.getPartItem().asItem();
        if (!isCableItem(item)) return null;
        return BuiltInRegistries.ITEM.getKey(item);
    }

    public static CompoundTag createCableTag(ResourceLocation cableItemId) {
        var entry = new CompoundTag();
        entry.putByte(KEY_SIDE, SIDE_CENTER);
        entry.putString(KEY_ITEM, cableItemId.toString());
        var list = new ListTag();
        list.add(entry);
        var tag = new CompoundTag();
        tag.putBoolean(TAG_AE2_PARTS, true);
        tag.put(KEY_PARTS, list);
        return tag;
    }

    @Nullable
    public static CompoundTag captureParts(@Nullable BlockEntity be) {
        if (!(be instanceof IPartHost host)) return null;
        var list = new ListTag();
        capturePart(host.getPart(null), SIDE_CENTER, list);
        for (Direction side : DIRECTIONS) {
            capturePart(host.getPart(side), (byte) side.ordinal(), list);
        }
        if (list.isEmpty()) return null;
        var tag = new CompoundTag();
        tag.putBoolean(TAG_AE2_PARTS, true);
        tag.put(KEY_PARTS, list);
        return tag;
    }

    private static void capturePart(@Nullable IPart part, byte sideByte, ListTag out) {
        if (part == null) return;
        Item item = part.getPartItem().asItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        var entry = new CompoundTag();
        entry.putByte(KEY_SIDE, sideByte);
        entry.putString(KEY_ITEM, id.toString());
        var data = new CompoundTag();
        part.writeToNBT(data);
        if (!data.isEmpty()) {
            entry.put(KEY_DATA, data);
        }
        out.add(entry);
    }

    public static CompoundTag rotatePartsClockwise90(CompoundTag source) {
        var tag = source.copy();
        if (!tag.contains(KEY_PARTS, Tag.TAG_LIST)) return tag;
        ListTag parts = tag.getList(KEY_PARTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < parts.size(); i++) {
            CompoundTag entry = parts.getCompound(i);
            byte sideByte = entry.getByte(KEY_SIDE);
            if (sideByte >= 0 && sideByte < DIRECTIONS.length) {
                Direction dir = DIRECTIONS[sideByte];
                if (dir.getAxis().isHorizontal()) {
                    entry.putByte(KEY_SIDE, (byte) dir.getClockWise().ordinal());
                }
            }
        }
        return tag;
    }

    public static void applyParts(ServerLevel level, BlockEntity be, CompoundTag tag,
                                  @Nullable ServerPlayer player, boolean creativeOwner,
                                  @Nullable DimBlockPos boundPos, @Nullable Direction boundDir) {
        if (!(be instanceof IPartHost host)) return;
        if (!tag.contains(KEY_PARTS, Tag.TAG_LIST)) return;
        // Survival part placement requires an online player to pay part items; never grant free parts when offline
        if (!creativeOwner && player == null) return;
        boolean consumeItem = !creativeOwner && !player.isCreative();

        ListTag parts = tag.getList(KEY_PARTS, Tag.TAG_COMPOUND);
        boolean modified = false;
        for (int i = 0; i < parts.size(); i++) {
            CompoundTag entry = parts.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(entry.getString(KEY_ITEM));
            if (id == null) continue;
            Item item = BuiltInRegistries.ITEM.get(id);
            if (!(item instanceof IPartItem<?> partItem)) continue;

            byte sideByte = entry.getByte(KEY_SIDE);
            Direction side = sideByte < 0 ? null : DIRECTIONS[sideByte];
            ItemStack reqStack = new ItemStack(item);
            if (!host.canAddPart(reqStack, side)) continue;

            List<ItemStack> req = null;
            if (consumeItem) {
                req = Collections.singletonList(reqStack);
                if (!BuildingUtils.removeStacksFromInventory(player, req, true, boundPos, boundDir)) {
                    continue;
                }
            }

            IPart added = host.addPart(partItem, side, player);
            if (added != null) {
                if (consumeItem) {
                    BuildingUtils.removeStacksFromInventory(player, req, false, boundPos, boundDir);
                }
                if (entry.contains(KEY_DATA, Tag.TAG_COMPOUND)) {
                    added.readFromNBT(entry.getCompound(KEY_DATA));
                }
                modified = true;
            }
        }

        if (modified) {
            host.markForSave();
            host.markForUpdate();
        }
    }
}

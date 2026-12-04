package com.direwolf20.buildinggadgets2.integration;

import com.direwolf20.buildinggadgets2.util.BuildingUtils;
import com.direwolf20.buildinggadgets2.util.DimBlockPos;
import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.block.PipeBlock;
import com.gregtechceu.gtceu.api.blockentity.GTBlockEntity;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.blockentity.PipeBlockEntity;
import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.cover.CoverBehavior;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IAutoOutputFluid;
import com.gregtechceu.gtceu.api.machine.feature.IAutoOutputItem;
import com.gregtechceu.gtceu.api.machine.feature.IMufflableMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IDistinctPart;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.CircuitHandler;
import com.gregtechceu.gtceu.api.machine.feature.IVoidable.VoidingMode;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import com.gto.datasynclib.datastream.codec.JavaValueOps;
import com.gto.datasynclib.network.DataSyncNetwork;
import com.suried.gtoutils.schedule.Schedulers;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * GregTech-Modern integration for preserving machine/pipe settings, covers, and auto-connecting cables.
 */
public final class GTIntegration {

    public static final String TAG_GT_COPY_CONFIG = "bg2_gt_config";
    public static final String TAG_CABLE_CONNECT_MASK = "bg2_gt_cable_mask";

    private static final String KEY_FRONT_FACING = "frontFacing";
    private static final String KEY_PAINT_COLOR = "paintColor";
    private static final String KEY_WORKING = "working";
    private static final String KEY_MUFFLED = "muffled";
    private static final String KEY_DISTINCT = "distinct";
    private static final String KEY_ITEM_OUT_FACE = "itemOutFace";
    private static final String KEY_ITEM_AUTO_OUT = "itemAutoOut";
    private static final String KEY_ITEM_ALLOW_IN = "itemAllowIn";
    private static final String KEY_FLUID_OUT_FACE = "fluidOutFace";
    private static final String KEY_FLUID_AUTO_OUT = "fluidAutoOut";
    private static final String KEY_FLUID_ALLOW_IN = "fluidAllowIn";
    private static final String KEY_GHOST_CIRCUIT = "ghostCircuit";
    private static final String KEY_RECIPE_TYPE = "recipeType";
    private static final String KEY_VOIDING_MODE = "voidingMode";
    private static final String KEY_BATCH_ENABLED = "batchEnabled";
    private static final String KEY_CONNECTIONS = "connections";
    private static final String KEY_BLOCKED = "blocked";
    private static final String KEY_COVERS = "covers";
    private static final String KEY_COVER_SIDE = "side";
    private static final String KEY_COVER_ID = "id";
    private static final String KEY_COVER_ITEM = "item";
    private static final String KEY_COVER_DATA = "data";

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final VoidingMode[] VOIDING_MODES = VoidingMode.values();

    private GTIntegration() {}

    public static boolean isGTBlock(BlockState state) {
        var block = state.getBlock();
        return block instanceof MetaMachineBlock || block instanceof PipeBlock<?, ?, ?>;
    }

    public static boolean isCopyConfigTag(@Nullable CompoundTag tag) {
        return tag != null && (tag.getBoolean(TAG_GT_COPY_CONFIG) || tag.contains(TAG_CABLE_CONNECT_MASK));
    }

    public static CompoundTag createCableConnectTag(int connectionMask) {
        var tag = new CompoundTag();
        tag.putInt(TAG_CABLE_CONNECT_MASK, connectionMask);
        return tag;
    }

    /// Rotate GT copy configuration 90 degrees clockwise around Y axis

    public static CompoundTag rotateCopyConfigClockwise90(CompoundTag source) {
        var tag = source.copy();
        if (tag.contains(TAG_CABLE_CONNECT_MASK)) {
            tag.putInt(TAG_CABLE_CONNECT_MASK, rotateMaskClockwise90(tag.getInt(TAG_CABLE_CONNECT_MASK)));
        }
        if (tag.contains(KEY_FRONT_FACING)) {
            tag.putByte(KEY_FRONT_FACING, (byte) rotateDirClockwise90(DIRECTIONS[tag.getByte(KEY_FRONT_FACING)]).ordinal());
        }
        if (tag.contains(KEY_ITEM_OUT_FACE)) {
            tag.putByte(KEY_ITEM_OUT_FACE, (byte) rotateDirClockwise90(DIRECTIONS[tag.getByte(KEY_ITEM_OUT_FACE)]).ordinal());
        }
        if (tag.contains(KEY_FLUID_OUT_FACE)) {
            tag.putByte(KEY_FLUID_OUT_FACE, (byte) rotateDirClockwise90(DIRECTIONS[tag.getByte(KEY_FLUID_OUT_FACE)]).ordinal());
        }
        if (tag.contains(KEY_CONNECTIONS)) {
            tag.putInt(KEY_CONNECTIONS, rotateMaskClockwise90(tag.getInt(KEY_CONNECTIONS)));
        }
        if (tag.contains(KEY_BLOCKED)) {
            tag.putInt(KEY_BLOCKED, rotateMaskClockwise90(tag.getInt(KEY_BLOCKED)));
        }
        if (tag.contains(KEY_COVERS, Tag.TAG_LIST)) {
            ListTag covers = tag.getList(KEY_COVERS, Tag.TAG_COMPOUND);
            for (int i = 0; i < covers.size(); i++) {
                CompoundTag entry = covers.getCompound(i);
                Direction side = DIRECTIONS[entry.getByte(KEY_COVER_SIDE)];
                entry.putByte(KEY_COVER_SIDE, (byte) rotateDirClockwise90(side).ordinal());
            }
        }
        return tag;
    }

    private static Direction rotateDirClockwise90(Direction dir) {
        return dir.getAxis().isHorizontal() ? dir.getClockWise() : dir;
    }

    private static int rotateMaskClockwise90(int mask) {
        int rotated = 0;
        for (Direction side : DIRECTIONS) {
            if ((mask & (1 << side.ordinal())) != 0) {
                rotated |= 1 << rotateDirClockwise90(side).ordinal();
            }
        }
        return rotated;
    }

    /// Capture GT configuration during Copy

    @Nullable
    public static CompoundTag captureCopyConfig(@Nullable BlockEntity be) {
        if (be instanceof MetaMachineBlockEntity mbe) {
            return captureMachineConfig(mbe.getMetaMachine());
        }
        if (be instanceof PipeBlockEntity<?, ?> pipe) {
            return capturePipeConfig(pipe);
        }
        return null;
    }

    @Nullable
    private static CompoundTag captureMachineConfig(MetaMachine machine) {
        var tag = new CompoundTag();
        boolean hasData = false;

        if (machine.hasFrontFacing()) {
            tag.putByte(KEY_FRONT_FACING, (byte) machine.getFrontFacing().ordinal());
            hasData = true;
        }
        if (machine.getPaintingColor() != machine.getDefaultPaintingColor()) {
            tag.putInt(KEY_PAINT_COLOR, machine.getPaintingColor());
            hasData = true;
        }
        if (machine instanceof IControllable controllable) {
            tag.putBoolean(KEY_WORKING, controllable.isWorkingEnabled());
            hasData = true;
        }
        if (machine instanceof IMufflableMachine mufflable && mufflable.isMuffled()) {
            tag.putBoolean(KEY_MUFFLED, true);
            hasData = true;
        }
        if (machine instanceof IDistinctPart distinct && distinct.isDistinct()) {
            tag.putBoolean(KEY_DISTINCT, true);
            hasData = true;
        }
        if (machine instanceof IAutoOutputItem autoItem) {
            Direction outFace = autoItem.getOutputFacingItems();
            if (outFace != null) tag.putByte(KEY_ITEM_OUT_FACE, (byte) outFace.ordinal());
            tag.putBoolean(KEY_ITEM_AUTO_OUT, autoItem.isAutoOutputItems());
            tag.putBoolean(KEY_ITEM_ALLOW_IN, autoItem.isAllowInputFromOutputSideItems());
            hasData = true;
        }
        if (machine instanceof IAutoOutputFluid autoFluid) {
            Direction outFace = autoFluid.getOutputFacingFluids();
            if (outFace != null) tag.putByte(KEY_FLUID_OUT_FACE, (byte) outFace.ordinal());
            tag.putBoolean(KEY_FLUID_AUTO_OUT, autoFluid.isAutoOutputFluids());
            tag.putBoolean(KEY_FLUID_ALLOW_IN, autoFluid.isAllowInputFromOutputSideFluids());
            hasData = true;
        }

        CircuitHandler[] circuits = machine.getTraits(CircuitHandler.class);
        if (circuits.length > 0) {
            int cfg = circuits[0].getConfiguration();
            if (cfg > 0) {
                tag.putByte(KEY_GHOST_CIRCUIT, (byte) cfg);
                hasData = true;
            }
        }
        if (machine instanceof IRecipeLogicMachine rlm && rlm.getRecipeTypes().length > 1) {
            int activeType = rlm.getActiveRecipeType();
            if (activeType > 0) {
                tag.putInt(KEY_RECIPE_TYPE, activeType);
                hasData = true;
            }
        }
        if (machine instanceof WorkableMultiblockMachine multi) {
            VoidingMode voiding = multi.getVoidingMode();
            if (voiding != VoidingMode.VOID_NONE) {
                tag.putByte(KEY_VOIDING_MODE, (byte) voiding.ordinal());
                hasData = true;
            }
            if (multi.isBatchEnabled()) {
                tag.putBoolean(KEY_BATCH_ENABLED, true);
                hasData = true;
            }
        }

        ListTag covers = captureCovers(machine.getCoverContainer());
        if (!covers.isEmpty()) {
            tag.put(KEY_COVERS, covers);
            hasData = true;
        }

        if (!hasData) return null;
        tag.putBoolean(TAG_GT_COPY_CONFIG, true);
        return tag;
    }

    @Nullable
    private static CompoundTag capturePipeConfig(PipeBlockEntity<?, ?> pipe) {
        var tag = new CompoundTag();
        tag.putInt(KEY_CONNECTIONS, pipe.getConnections());
        int blocked = pipe.getBlockedConnections();
        if (blocked != 0) tag.putInt(KEY_BLOCKED, blocked);
        if (pipe.getPaintingColor() != pipe.getDefaultPaintingColor()) {
            tag.putInt(KEY_PAINT_COLOR, pipe.getPaintingColor());
        }
        if (!pipe.isWorkingEnabled()) {
            tag.putBoolean(KEY_WORKING, false);
        }
        ListTag covers = captureCovers(pipe.getCoverContainer());
        if (!covers.isEmpty()) {
            tag.put(KEY_COVERS, covers);
        }
        tag.putBoolean(TAG_GT_COPY_CONFIG, true);
        return tag;
    }

    private static ListTag captureCovers(ICoverable coverable) {
        var list = new ListTag();
        for (Direction side : DIRECTIONS) {
            CoverBehavior cover = coverable.getCoverAtSide(side);
            if (cover == null) continue;
            var entry = new CompoundTag();
            entry.putByte(KEY_COVER_SIDE, (byte) side.ordinal());
            entry.putString(KEY_COVER_ID, cover.coverDefinition.getId().toString());
            entry.put(KEY_COVER_ITEM, cover.getAttachItem().copyWithCount(1).save(new CompoundTag()));
            entry.putByteArray(KEY_COVER_DATA, JavaValueOps.INSTANCE.toBytes(cover.getFieldDataManager().writeToValue(JavaValueOps.INSTANCE)));
            list.add(entry);
        }
        return list;
    }

    /// Apply GT configuration or cable connections after placement

    public static void applyCopyConfig(ServerLevel level, BlockEntity be, CompoundTag tag,
                                       @Nullable ServerPlayer player, boolean creativeOwner,
                                       @Nullable DimBlockPos boundPos, @Nullable Direction boundDir) {
        if (tag.contains(TAG_CABLE_CONNECT_MASK) && be instanceof PipeBlockEntity<?, ?> pipe) {
            int mask = tag.getInt(TAG_CABLE_CONNECT_MASK);
            for (Direction side : DIRECTIONS) {
                if ((mask & (1 << side.ordinal())) != 0) {
                    pipe.setConnection(side, true, false);
                }
            }
            onBlockEntityRestored(level, pipe);
            return;
        }

        if (be instanceof MetaMachineBlockEntity mbe) {
            applyMachineConfig(mbe.getMetaMachine(), tag, player, creativeOwner, boundPos, boundDir);
            onBlockEntityRestored(level, mbe);
        } else if (be instanceof PipeBlockEntity<?, ?> pipe) {
            applyPipeConfig(pipe, tag, player, creativeOwner, boundPos, boundDir);
            onBlockEntityRestored(level, pipe);
        }
    }

    private static void applyMachineConfig(MetaMachine machine, CompoundTag tag,
                                           @Nullable ServerPlayer player, boolean creativeOwner,
                                           @Nullable DimBlockPos boundPos, @Nullable Direction boundDir) {
        if (tag.contains(KEY_FRONT_FACING) && machine.hasFrontFacing()) {
            Direction facing = DIRECTIONS[tag.getByte(KEY_FRONT_FACING)];
            if (machine.isFacingValid(facing)) {
                machine.setFrontFacing(facing);
            }
        }
        if (tag.contains(KEY_PAINT_COLOR)) {
            machine.setPaintingColor(tag.getInt(KEY_PAINT_COLOR));
        }
        if (tag.contains(KEY_WORKING) && machine instanceof IControllable controllable) {
            controllable.setWorkingEnabled(tag.getBoolean(KEY_WORKING));
        }
        if (tag.getBoolean(KEY_MUFFLED) && machine instanceof IMufflableMachine mufflable) {
            mufflable.setMuffled(true);
        }
        if (tag.getBoolean(KEY_DISTINCT) && machine instanceof IDistinctPart distinct) {
            distinct.setDistinct(true);
        }
        if (machine instanceof IAutoOutputItem autoItem) {
            if (tag.contains(KEY_ITEM_OUT_FACE)) {
                Direction outFace = DIRECTIONS[tag.getByte(KEY_ITEM_OUT_FACE)];
                if (outFace != machine.getFrontFacing()) {
                    autoItem.setOutputFacingItems(outFace);
                }
            }
            if (tag.contains(KEY_ITEM_AUTO_OUT)) autoItem.setAutoOutputItems(tag.getBoolean(KEY_ITEM_AUTO_OUT));
            if (tag.contains(KEY_ITEM_ALLOW_IN)) autoItem.setAllowInputFromOutputSideItems(tag.getBoolean(KEY_ITEM_ALLOW_IN));
        }
        if (machine instanceof IAutoOutputFluid autoFluid) {
            if (tag.contains(KEY_FLUID_OUT_FACE)) {
                Direction outFace = DIRECTIONS[tag.getByte(KEY_FLUID_OUT_FACE)];
                if (outFace != machine.getFrontFacing()) {
                    autoFluid.setOutputFacingFluids(outFace);
                }
            }
            if (tag.contains(KEY_FLUID_AUTO_OUT)) autoFluid.setAutoOutputFluids(tag.getBoolean(KEY_FLUID_AUTO_OUT));
            if (tag.contains(KEY_FLUID_ALLOW_IN)) autoFluid.setAllowInputFromOutputSideFluids(tag.getBoolean(KEY_FLUID_ALLOW_IN));
        }
        if (tag.contains(KEY_GHOST_CIRCUIT)) {
            CircuitHandler[] circuits = machine.getTraits(CircuitHandler.class);
            if (circuits.length > 0) {
                circuits[0].setConfiguration(tag.getByte(KEY_GHOST_CIRCUIT));
            }
        }
        if (tag.contains(KEY_RECIPE_TYPE) && machine instanceof IRecipeLogicMachine rlm) {
            int idx = tag.getInt(KEY_RECIPE_TYPE);
            if (idx >= 0 && idx < rlm.getRecipeTypes().length) {
                rlm.setActiveRecipeType(idx);
            }
        }
        if (machine instanceof WorkableMultiblockMachine multi) {
            if (tag.contains(KEY_VOIDING_MODE)) {
                int ord = tag.getByte(KEY_VOIDING_MODE);
                if (ord >= 0 && ord < VOIDING_MODES.length) {
                    multi.setVoidingMode(VOIDING_MODES[ord]);
                }
            }
            if (tag.getBoolean(KEY_BATCH_ENABLED)) {
                multi.setBatchEnabled(true);
            }
        }
        if (tag.contains(KEY_COVERS, Tag.TAG_LIST)) {
            applyCovers(machine.getCoverContainer(), tag.getList(KEY_COVERS, Tag.TAG_COMPOUND), player, creativeOwner, boundPos, boundDir);
        }
    }

    private static void applyPipeConfig(PipeBlockEntity<?, ?> pipe, CompoundTag tag,
                                        @Nullable ServerPlayer player, boolean creativeOwner,
                                        @Nullable DimBlockPos boundPos, @Nullable Direction boundDir) {
        if (tag.contains(KEY_PAINT_COLOR)) {
            pipe.setPaintingColor(tag.getInt(KEY_PAINT_COLOR));
        }
        if (tag.contains(KEY_WORKING)) {
            pipe.setWorkingEnabled(tag.getBoolean(KEY_WORKING));
        }
        if (tag.contains(KEY_CONNECTIONS)) {
            int connections = tag.getInt(KEY_CONNECTIONS);
            for (Direction side : DIRECTIONS) {
                pipe.setConnection(side, (connections & (1 << side.ordinal())) != 0, false);
            }
        }
        if (tag.contains(KEY_BLOCKED)) {
            int blocked = tag.getInt(KEY_BLOCKED);
            for (Direction side : DIRECTIONS) {
                pipe.setBlocked(side, (blocked & (1 << side.ordinal())) != 0);
            }
        }
        if (tag.contains(KEY_COVERS, Tag.TAG_LIST)) {
            applyCovers(pipe.getCoverContainer(), tag.getList(KEY_COVERS, Tag.TAG_COMPOUND), player, creativeOwner, boundPos, boundDir);
        }
    }

    private static void applyCovers(ICoverable coverable, ListTag covers,
                                    @Nullable ServerPlayer player, boolean creativeOwner,
                                    @Nullable DimBlockPos boundPos, @Nullable Direction boundDir) {
        // Survival cover placement requires an online player to pay cover items; never grant free covers when offline
        if (!creativeOwner && player == null) return;
        boolean consumeItem = !creativeOwner && !player.isCreative();
        for (int i = 0; i < covers.size(); i++) {
            CompoundTag entry = covers.getCompound(i);
            Direction side = DIRECTIONS[entry.getByte(KEY_COVER_SIDE)];
            ResourceLocation id = ResourceLocation.tryParse(entry.getString(KEY_COVER_ID));
            if (id == null) continue;
            CoverDefinition def = GTRegistries.COVERS.get(id);
            if (def == null || !coverable.canPlaceCoverOnSide(def, side)) continue;
            if (!def.createCoverBehavior(coverable, side).canAttach()) continue;

            ItemStack coverStack = ItemStack.of(entry.getCompound(KEY_COVER_ITEM));
            if (coverStack.isEmpty()) continue;

            List<ItemStack> req = null;
            if (consumeItem) {
                req = Collections.singletonList(coverStack);
                if (!BuildingUtils.removeStacksFromInventory(player, req, true, boundPos, boundDir)) {
                    continue;
                }
            }

            if (coverable.placeCoverOnSide(side, coverStack, def, player)) {
                if (consumeItem) {
                    BuildingUtils.removeStacksFromInventory(player, req, false, boundPos, boundDir);
                }
                CoverBehavior placed = coverable.getCoverAtSide(side);
                if (placed != null && entry.contains(KEY_COVER_DATA, Tag.TAG_BYTE_ARRAY)) {
                    var value = JavaValueOps.INSTANCE.fromBytes(entry.getByteArray(KEY_COVER_DATA));
                    placed.getFieldDataManager().readFromValue(value, JavaValueOps.INSTANCE);
                }
            }
        }
    }

    /// Post-restore sync for GTO DataSyncLib GTBlockEntity (1 tick later so client has created the BE)

    public static void onBlockEntityRestored(ServerLevel level, BlockEntity be) {
        if (!(be instanceof GTBlockEntity gtBE)) return;
        gtBE.sync = true;
        gtBE.setChanged();
        BlockPos pos = gtBE.getBlockPos();
        // Sync 1 tick later so client has received the block placement before DataSyncNetwork updates fields
        Schedulers.of(level).schedule(1, () -> {
            if (!level.isLoaded(pos)) return;
            BlockEntity current = level.getBlockEntity(pos);
            if (current instanceof GTBlockEntity currentGT && !currentGT.isRemoved()) {
                currentGT.sync = true;
                DataSyncNetwork.syncBlockEntityToClient(currentGT);
                BlockState state = level.getBlockState(pos);
                level.sendBlockUpdated(pos, state, state, 3);
            }
        });
    }
}

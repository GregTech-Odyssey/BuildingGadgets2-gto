package com.direwolf20.buildinggadgets2.common.items;

import com.direwolf20.buildinggadgets2.api.gadgets.GadgetTarget;
import com.direwolf20.buildinggadgets2.api.gadgets.GadgetTier;
import com.direwolf20.buildinggadgets2.client.screen.ScreenOpener;
import com.direwolf20.buildinggadgets2.common.blocks.RenderBlock;
import com.direwolf20.buildinggadgets2.common.events.ServerBuildList;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.datagen.BG2BlockTags;
import com.direwolf20.buildinggadgets2.integration.AE2PartIntegration;
import com.direwolf20.buildinggadgets2.integration.GTIntegration;
import com.direwolf20.buildinggadgets2.setup.Config;
import com.direwolf20.buildinggadgets2.util.*;
import com.direwolf20.buildinggadgets2.util.context.ItemActionContext;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.datatypes.TagPos;
import com.direwolf20.buildinggadgets2.util.modes.BaseMode;
import com.direwolf20.buildinggadgets2.util.modes.CableLine;
import com.direwolf20.buildinggadgets2.util.modes.Copy;
import com.direwolf20.buildinggadgets2.util.modes.Cut;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.PipeBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.*;

import static com.direwolf20.buildinggadgets2.util.BuildingUtils.hasEnoughEnergy;
import static com.direwolf20.buildinggadgets2.util.BuildingUtils.useEnergy;

/**
 * Unified GTNH Matter Manipulator tool combining Build/Cable, Exchange, Copy-Paste, Move (Cut-Paste), and Destruction.
 */
public class MatterManipulatorItem extends BaseGadget {

    public static final String NBT_ACTIVE_TARGET = "mm_target";
    private static final GadgetTarget[] TARGETS = GadgetTarget.values();

    public MatterManipulatorItem() {
        super();
    }

    public static GadgetTarget getActiveTarget(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(NBT_ACTIVE_TARGET)) {
            int ord = tag.getByte(NBT_ACTIVE_TARGET);
            if (ord >= 0 && ord < TARGETS.length) return TARGETS[ord];
        }
        return GadgetTarget.BUILDING;
    }

    public static void setActiveTarget(ItemStack stack, GadgetTarget target) {
        stack.getOrCreateTag().putByte(NBT_ACTIVE_TARGET, (byte) target.ordinal());
        // Reset sub-mode to the target's default mode so mode always belongs to the active target
        stack.getOrCreateTag().remove("mode");
    }

    public static boolean isTargetUnlocked(ItemStack stack, GadgetTarget target, boolean creative) {
        if (creative) return true;
        GadgetTier tier = GadgetTier.get(stack);
        return switch (target) {
            case BUILDING, DESTRUCTION -> true;
            case EXCHANGING, COPYPASTE -> tier.ordinal() >= GadgetTier.MK1.ordinal();
            case CUTPASTE -> tier.ordinal() >= GadgetTier.MK2.ordinal();
        };
    }

    public static boolean isBuilding(ItemStack stack) {
        return getActiveTarget(stack) == GadgetTarget.BUILDING;
    }

    public static boolean isExchanging(ItemStack stack) {
        return getActiveTarget(stack) == GadgetTarget.EXCHANGING;
    }

    public static boolean isCopyPaste(ItemStack stack) {
        return getActiveTarget(stack) == GadgetTarget.COPYPASTE;
    }

    public static boolean isCutPaste(ItemStack stack) {
        return getActiveTarget(stack) == GadgetTarget.CUTPASTE;
    }

    public static boolean isDestruction(ItemStack stack) {
        return getActiveTarget(stack) == GadgetTarget.DESTRUCTION;
    }

    @Override
    public GadgetTarget gadgetTarget(ItemStack stack) {
        return getActiveTarget(stack);
    }

    @Override
    public GadgetTarget gadgetTarget() {
        return GadgetTarget.BUILDING;
    }

    @Override
    public long getEnergyMax() {
        return Config.MATTER_MANIPULATOR_MAXPOWER.get();
    }

    @Override
    public long getEnergyCost() {
        return Config.MATTER_MANIPULATOR_COST.get();
    }

    @Override
    public int getEnergyTier() {
        return Config.MATTER_MANIPULATOR_TIER.get();
    }

    @Override
    protected long getDefaultEnergyMax() {
        return 64_000_000L;
    }

    @Override
    protected int getDefaultEnergyTier() {
        return GTValues.ZPM;
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        Minecraft mc = Minecraft.getInstance();
        if (level == null || mc.player == null) return;

        GadgetTarget target = getActiveTarget(stack);
        tooltip.add(Component.translatable("buildinggadgets2.tooltips.target",
                Component.translatable("buildinggadgets2.target." + target.name().toLowerCase(Locale.ROOT)))
                .setStyle(Styles.GOLD));

        if (target == GadgetTarget.DESTRUCTION || ((target == GadgetTarget.COPYPASTE || target == GadgetTarget.CUTPASTE) && GadgetNBT.getPasteReplace(stack))) {
            tooltip.add(Component.translatable("buildinggadgets2.voidwarning").withStyle(ChatFormatting.RED));
        }

        if (target == GadgetTarget.COPYPASTE) {
            String templateName = GadgetNBT.getTemplateName(stack);
            if (!templateName.isEmpty()) {
                tooltip.add(Component.translatable("buildinggadgets2.templatename", templateName).withStyle(ChatFormatting.AQUA));
            }
        }

        if (Screen.hasShiftDown() && (target == GadgetTarget.BUILDING || target == GadgetTarget.EXCHANGING)) {
            BaseMode mode = GadgetNBT.getMode(stack);
            tooltip.add(Component.translatable("buildinggadgets2.tooltips.mode", Component.translatable(mode.i18n())).setStyle(Styles.AQUA));
            tooltip.add(Component.translatable("buildinggadgets2.tooltips.range", GadgetNBT.getToolRange(stack)).setStyle(Styles.LT_PURPLE));
            tooltip.add(Component.translatable("buildinggadgets2.tooltips.blockstate", GadgetNBT.getGadgetBlockState(stack).getBlock().getName()).setStyle(Styles.DK_GREEN));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack gadget = player.getItemInHand(hand);
        if (getActiveTarget(gadget) == GadgetTarget.DESTRUCTION && player.isShiftKeyDown() && !GadgetNBT.getSetting(gadget, "bind")) {
            if (level.isClientSide()) {
                ScreenOpener.openDestructionScreen(gadget);
            }
            return InteractionResultHolder.success(gadget);
        }
        return super.use(level, player, hand);
    }

    @Override
    InteractionResultHolder<ItemStack> onAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        return switch (getActiveTarget(gadget)) {
            case BUILDING -> onBuildAction(context);
            case EXCHANGING -> onExchangeAction(context);
            case COPYPASTE -> onCopyPasteAction(context);
            case CUTPASTE -> onCutPasteAction(context);
            case DESTRUCTION -> onDestructionAction(context);
        };
    }

    @Override
    InteractionResultHolder<ItemStack> onShiftAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        return switch (getActiveTarget(gadget)) {
            case BUILDING, EXCHANGING -> onPickBlockAction(context);
            case COPYPASTE -> onCopyShiftAction(context);
            case CUTPASTE -> onCutShiftAction(context);
            case DESTRUCTION -> InteractionResultHolder.pass(gadget);
        };
    }

    private InteractionResultHolder<ItemStack> onBuildAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        BlockState setState = GadgetNBT.getGadgetBlockState(gadget);
        if (setState.isAir()) return InteractionResultHolder.pass(gadget);

        BaseMode mode = GadgetNBT.getMode(gadget);
        Direction hitSide = context.hitResult().getDirection();
        ArrayList<StatePos> buildList = mode.collect(hitSide, context.player(), getHitPos(context), setState);

        UUID buildUUID = BuildingUtils.build(context.level(), context.player(), buildList, getHitPos(context), gadget, true);
        if (mode instanceof CableLine && setState.getBlock() instanceof PipeBlock<?, ?, ?> && !buildList.isEmpty()) {
            ArrayList<TagPos> cableTags = new ArrayList<>(buildList.size());
            int forwardBit = 1 << hitSide.ordinal();
            int backBit = 1 << hitSide.getOpposite().ordinal();
            int lastIdx = buildList.size() - 1;
            for (int i = 0; i <= lastIdx; i++) {
                int mask = backBit;
                if (i < lastIdx) mask |= forwardBit;
                cableTags.add(new TagPos(GTIntegration.createCableConnectTag(mask), buildList.get(i).pos));
            }
            ServerTickHandler.addTEData(buildUUID, cableTags, true);
        } else if (AE2PartIntegration.isCableBus(setState) && !buildList.isEmpty()) {
            String cableStr = gadget.getOrCreateTag().getString(AE2PartIntegration.NBT_PICKED_CABLE);
            ResourceLocation cableId = ResourceLocation.tryParse(cableStr);
            if (cableId != null) {
                ArrayList<TagPos> cableTags = new ArrayList<>(buildList.size());
                for (StatePos sp : buildList) {
                    cableTags.add(new TagPos(AE2PartIntegration.createCableTag(cableId), sp.pos));
                }
                ServerTickHandler.addTEData(buildUUID, cableTags, true);
            }
        }
        GadgetUtils.addToUndoList(context.level(), gadget, new ArrayList<>(), buildUUID);
        GadgetNBT.clearAnchorPos(gadget);
        return InteractionResultHolder.success(gadget);
    }

    private InteractionResultHolder<ItemStack> onExchangeAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        BlockState setState = GadgetNBT.getGadgetBlockState(gadget);
        if (setState.isAir()) return InteractionResultHolder.pass(gadget);

        BaseMode mode = GadgetNBT.getMode(gadget);
        ArrayList<StatePos> buildList = mode.collect(context.hitResult().getDirection(), context.player(), getHitPos(context), setState);

        UUID buildUUID = BuildingUtils.exchange(context.level(), context.player(), buildList, getHitPos(context), gadget, true, true);
        GadgetUtils.addToUndoList(context.level(), gadget, new ArrayList<>(), buildUUID);
        GadgetNBT.clearAnchorPos(gadget);
        return InteractionResultHolder.success(gadget);
    }

    private InteractionResultHolder<ItemStack> onPickBlockAction(ItemActionContext context) {
        BlockState blockState = context.level().getBlockState(context.pos());
        if (!GadgetUtils.isValidBlockState(blockState, context.level(), context.pos()) || blockState.getBlock() instanceof RenderBlock) {
            context.player().displayClientMessage(Component.translatable("buildinggadgets2.messages.invalidblock"), true);
            return InteractionResultHolder.pass(context.stack());
        }
        if (GadgetUtils.setBlockState(context.stack(), blockState)) {
            ResourceLocation ae2Cable = AE2PartIntegration.isCableBus(blockState)
                    ? AE2PartIntegration.getCenterCableId(context.level().getBlockEntity(context.pos())) : null;
            if (ae2Cable != null) {
                context.stack().getOrCreateTag().putString(AE2PartIntegration.NBT_PICKED_CABLE, ae2Cable.toString());
            } else {
                context.stack().getOrCreateTag().remove(AE2PartIntegration.NBT_PICKED_CABLE);
            }
            return InteractionResultHolder.success(context.stack());
        }
        return InteractionResultHolder.pass(context.stack());
    }

    private InteractionResultHolder<ItemStack> onCopyPasteAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        BaseMode mode = GadgetNBT.getMode(gadget);
        if (mode.getId().getPath().equals("copy")) {
            GadgetNBT.setCopyStartPos(gadget, context.pos());
            buildAndStore(context, gadget);
        } else if (mode.getId().getPath().equals("paste")) {
            UUID uuid = GadgetNBT.getUUID(gadget);
            BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(context.player().level().getServer()).overworld());
            ArrayList<StatePos> buildList = bg2Data.getCopyPasteList(uuid, false);
            if (buildList == null || buildList.isEmpty()) return InteractionResultHolder.pass(gadget);
            UUID buildUUID;
            boolean replace = GadgetNBT.getPasteReplace(gadget);
            BlockPos pasteOrigin = getHitPos(context).above().offset(GadgetNBT.getRelativePaste(gadget));
            if (!replace) {
                buildUUID = BuildingUtils.build(context.level(), context.player(), buildList, pasteOrigin, gadget, true);
            } else {
                buildUUID = BuildingUtils.exchange(context.level(), context.player(), buildList, pasteOrigin, gadget, true, false);
            }
            ArrayList<TagPos> gtConfigs = bg2Data.peekTEMap(uuid);
            if (gtConfigs != null && !gtConfigs.isEmpty()) {
                ArrayList<TagPos> copyTags = new ArrayList<>(gtConfigs.size());
                for (TagPos tp : gtConfigs) {
                    copyTags.add(new TagPos(tp.tag.copy(), tp.pos));
                }
                ServerTickHandler.addTEData(buildUUID, copyTags, true);
            }
            GadgetUtils.addToUndoList(context.level(), gadget, new ArrayList<>(), buildUUID);
        } else {
            return InteractionResultHolder.pass(gadget);
        }
        return InteractionResultHolder.success(gadget);
    }

    private InteractionResultHolder<ItemStack> onCopyShiftAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        if (GadgetNBT.getMode(gadget).getId().getPath().equals("copy")) {
            GadgetNBT.setCopyEndPos(gadget, context.pos());
            buildAndStore(context, gadget);
            return InteractionResultHolder.success(gadget);
        }
        return InteractionResultHolder.pass(gadget);
    }

    public void buildAndStore(ItemActionContext context, ItemStack gadget) {
        ArrayList<StatePos> buildList = new Copy().collect(context.hitResult().getDirection(), context.player(), context.pos(), Blocks.AIR.defaultBlockState());
        UUID uuid = GadgetNBT.getUUID(gadget);
        GadgetNBT.setCopyUUID(gadget);
        BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(context.player().level().getServer()).overworld());
        bg2Data.addToCopyPaste(uuid, buildList);

        BlockPos copyStart = GadgetNBT.getCopyStartPos(gadget);
        ArrayList<TagPos> gtConfigs = new ArrayList<>();
        if (!copyStart.equals(GadgetNBT.nullPos)) {
            Level level = context.level();
            for (StatePos sp : buildList) {
                if (GTIntegration.isGTBlock(sp.state)) {
                    BlockEntity be = level.getBlockEntity(copyStart.offset(sp.pos));
                    CompoundTag cfg = GTIntegration.captureCopyConfig(be);
                    if (cfg != null) gtConfigs.add(new TagPos(cfg, sp.pos));
                } else if (AE2PartIntegration.isCableBus(sp.state)) {
                    BlockEntity be = level.getBlockEntity(copyStart.offset(sp.pos));
                    CompoundTag cfg = AE2PartIntegration.captureParts(be);
                    if (cfg != null) gtConfigs.add(new TagPos(cfg, sp.pos));
                }
            }
        }
        bg2Data.addToTEMap(uuid, gtConfigs);
        context.player().displayClientMessage(Component.translatable("buildinggadgets2.messages.copyblocks", buildList.size()), true);
    }

    private InteractionResultHolder<ItemStack> onCutPasteAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        BaseMode mode = GadgetNBT.getMode(gadget);
        if (mode.getId().getPath().equals("cut")) {
            GadgetNBT.setCopyStartPos(gadget, context.pos());
        } else if (mode.getId().getPath().equals("paste")) {
            UUID uuid = GadgetNBT.getUUID(gadget);
            if (ServerTickHandler.gadgetWorking(uuid)) {
                context.player().displayClientMessage(Component.translatable("buildinggadgets2.messages.cutinprogress"), true);
                return InteractionResultHolder.pass(gadget);
            }
            BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(context.player().level().getServer()).overworld());
            ArrayList<StatePos> buildList = bg2Data.getCopyPasteList(uuid, false);
            if (buildList == null || buildList.isEmpty()) return InteractionResultHolder.pass(gadget);
            Collections.reverse(buildList);
            ArrayList<TagPos> tagList = bg2Data.peekTEMap(uuid);

            ArrayList<StatePos> actuallyBuiltList = BuildingUtils.buildWithTileData(context.level(), context.player(), buildList, getHitPos(context).above().offset(GadgetNBT.getRelativePaste(gadget)), tagList, gadget);
            if (!actuallyBuiltList.isEmpty()) GadgetNBT.clearAnchorPos(gadget);
            GadgetNBT.clearCopyUUID(gadget);
            GadgetNBT.setMode(gadget, new Cut());
        } else {
            return InteractionResultHolder.pass(gadget);
        }
        return InteractionResultHolder.success(gadget);
    }

    private InteractionResultHolder<ItemStack> onCutShiftAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        if (GadgetNBT.getMode(gadget).getId().getPath().equals("cut")) {
            GadgetNBT.setCopyEndPos(gadget, context.pos());
            return InteractionResultHolder.success(gadget);
        }
        return InteractionResultHolder.pass(gadget);
    }

    public void cutAndStore(Player player, ItemStack gadget) {
        if (ServerTickHandler.gadgetWorking(GadgetNBT.getUUID(gadget))) return;
        ArrayList<StatePos> buildList = new ArrayList<>();
        ArrayList<TagPos> teData = new ArrayList<>();
        UUID buildUUID = UUID.randomUUID();
        Level level = player.level();
        BlockPos cutStart = GadgetNBT.getCopyStartPos(gadget);
        BlockPos cutEnd = GadgetNBT.getCopyEndPos(gadget);
        if (cutStart.equals(GadgetNBT.nullPos) || cutEnd.equals(GadgetNBT.nullPos)) return;

        AABB area = new AABB(cutStart, cutEnd);
        long size = BlockPos.betweenClosedStream(area).count();
        int maxSize = 100000;
        if (size > maxSize) {
            player.displayClientMessage(Component.translatable("buildinggadgets2.messages.areatoolarge", maxSize, size), false);
            return;
        }

        long totalCost = getEnergyCost() * size;
        if (!player.isCreative() && !BuildingUtils.hasEnoughEnergy(gadget, totalCost)) {
            player.displayClientMessage(Component.translatable("buildinggadgets2.messages.notenoughenergy", totalCost, BuildingUtils.getEnergyStored(gadget)), false);
            return;
        }

        BlockPos.betweenClosedStream(area).map(BlockPos::immutable).sorted(Comparator.comparingInt(Vec3i::getY).reversed()).forEach(pos ->
                ServerTickHandler.addToMap(buildUUID, new StatePos(Blocks.AIR.defaultBlockState(), pos), level, GadgetNBT.getRenderTypeByte(gadget), player, false, false, gadget, ServerBuildList.BuildType.CUT, false, BlockPos.ZERO));
        ServerTickHandler.setCutStart(buildUUID, cutStart);
        GadgetNBT.setCopyStartPos(gadget, GadgetNBT.nullPos);
        GadgetNBT.setCopyEndPos(gadget, GadgetNBT.nullPos);
        player.displayClientMessage(Component.translatable("buildinggadgets2.messages.cutblocks", size), true);

        UUID uuid = GadgetNBT.getUUID(gadget);
        GadgetNBT.setCopyUUID(gadget, buildUUID);
        BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(player.level().getServer()).overworld());
        bg2Data.addToCopyPaste(uuid, buildList);
        bg2Data.addToTEMap(uuid, teData);
    }

    public static boolean customCutValidation(BlockState blockState, Level level, Player player, BlockPos blockPos) {
        if (blockState.is(BG2BlockTags.NO_MOVE)) return false;
        return EventHelpers.canBreak(level, player, blockPos);
    }

    private InteractionResultHolder<ItemStack> onDestructionAction(ItemActionContext context) {
        ItemStack gadget = context.stack();
        BlockPos anchor = GadgetNBT.getAnchorPos(gadget);
        Direction anchorSide = GadgetNBT.getAnchorSide(gadget);

        if (context.level().getBlockState(VectorHelper.getLookingAt(context.player(), gadget).getBlockPos()) == Blocks.AIR.defaultBlockState() && anchor.equals(GadgetNBT.nullPos)) {
            return InteractionResultHolder.pass(gadget);
        }

        BlockPos startBlock = getHitPos(context);
        Direction facing = (anchorSide == null) ? context.hitResult().getDirection() : anchorSide;

        ArrayList<StatePos> destroyList = GadgetUtils.getDestructionArea(context.level(), startBlock, facing, context.player(), gadget);
        ArrayList<BlockPos> destroyPosList = new ArrayList<>(destroyList.size());
        for (StatePos sp : destroyList) destroyPosList.add(sp.pos);
        destroyPosList.sort(Comparator.comparingDouble(blockPos -> blockPos.distSqr(context.player().blockPosition())));

        UUID buildUUID = BuildingUtils.removeTickHandler(context.level(), context.player(), destroyPosList, false, true, gadget);
        GadgetUtils.addToUndoList(context.level(), gadget, new ArrayList<>(), buildUUID);
        GadgetNBT.clearAnchorPos(gadget);
        return InteractionResultHolder.success(gadget);
    }

    @Override
    public void undo(Level level, Player player, ItemStack gadget) {
        GadgetTarget target = getActiveTarget(gadget);
        if (target == GadgetTarget.CUTPASTE) return;
        if (target == GadgetTarget.EXCHANGING) {
            if (!canUndo(level, player, gadget)) return;
            BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(level.getServer()).overworld());
            UUID buildUUID = GadgetNBT.popUndoList(gadget);
            ServerTickHandler.stopBuilding(buildUUID);
            ArrayList<StatePos> undoList = bg2Data.popUndoList(buildUUID);
            if (undoList == null || undoList.isEmpty()) return;
            Collections.reverse(undoList);
            UUID newBuildUUID = UUID.randomUUID();

            for (StatePos pos : undoList) {
                if (pos.state.isAir() || !pos.state.canSurvive(level, pos.pos)) continue;
                if (!player.isCreative() && !hasEnoughEnergy(gadget)) {
                    player.displayClientMessage(Component.translatable("buildinggadgets2.messages.outofpower"), true);
                    break;
                }
                if (!player.isCreative()) useEnergy(gadget);
                ServerTickHandler.addToMap(newBuildUUID, new StatePos(pos.state, pos.pos), level, GadgetNBT.getRenderTypeByte(gadget), player, true, true, gadget, ServerBuildList.BuildType.EXCHANGE, true, GadgetNBT.nullPos);
            }
            return;
        }
        if (target == GadgetTarget.DESTRUCTION) {
            if (!canUndo(level, player, gadget)) return;
            BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(level.getServer()).overworld());
            UUID buildUUID = GadgetNBT.popUndoList(gadget);
            UUID newBuildUUID = UUID.randomUUID();
            ServerTickHandler.stopBuilding(buildUUID);
            ArrayList<StatePos> undoList = bg2Data.popUndoList(buildUUID);
            if (undoList == null || undoList.isEmpty()) return;
            Collections.reverse(undoList);

            for (StatePos statePos : undoList) {
                if (statePos.state.isAir()) continue;
                ServerTickHandler.addToMap(newBuildUUID, statePos, level, GadgetNBT.getRenderTypeByte(gadget), player, false, false, gadget, ServerBuildList.BuildType.UNDO_DESTROY, false, BlockPos.ZERO);
            }
            return;
        }
        super.undo(level, player, gadget);
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return 3;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return EnchantmentHelper.getEnchantments(book).containsKey(Enchantments.SILK_TOUCH) || super.isBookEnchantable(stack, book);
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return enchantment == Enchantments.SILK_TOUCH || super.canApplyAtEnchantingTable(stack, enchantment);
    }
}

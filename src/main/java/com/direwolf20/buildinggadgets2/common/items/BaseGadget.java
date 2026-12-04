package com.direwolf20.buildinggadgets2.common.items;

import com.direwolf20.buildinggadgets2.api.gadgets.GadgetModes;
import com.direwolf20.buildinggadgets2.api.gadgets.GadgetTarget;
import com.direwolf20.buildinggadgets2.api.gadgets.GadgetTier;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.setup.Config;
import com.direwolf20.buildinggadgets2.util.*;
import com.direwolf20.buildinggadgets2.util.context.ItemActionContext;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.modes.BaseMode;
import com.google.common.collect.ImmutableSortedSet;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.item.IElectricItem;
import com.gregtechceu.gtceu.api.item.IComponentItem;
import com.gregtechceu.gtceu.api.item.component.ElectricStats;
import com.gregtechceu.gtceu.api.item.component.IItemComponent;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;

import javax.annotation.Nullable;
import java.util.*;

public abstract class BaseGadget extends Item implements IComponentItem {

    private List<IItemComponent> components;

    public BaseGadget() {
        super(new Properties().stacksTo(1));
    }

    /// GregTech EU Energy

    public abstract long getEnergyMax();

    public abstract long getEnergyCost();

    public abstract int getEnergyTier();

    @Override
    public List<IItemComponent> getComponents() {
        if (components == null) {
            if (!Config.isLoaded()) {
                return List.of(ElectricStats.createElectricItem(getDefaultEnergyMax(), getDefaultEnergyTier()));
            }
            components = List.of(ElectricStats.createElectricItem(getEnergyMax(), getEnergyTier()));
        }
        return components;
    }

    @Override
    public void attachComponents(IItemComponent... extra) {
        var list = new ArrayList<>(getComponents());
        Collections.addAll(list, extra);
        this.components = List.copyOf(list);
    }

    public GadgetTier getDefaultGadgetTier() {
        return GadgetTier.MK1;
    }

    protected abstract long getDefaultEnergyMax();

    protected abstract int getDefaultEnergyTier();

    @Nullable
    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return IComponentItem.super.initCapabilities(stack, nbt);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(stack);
        return electricItem != null && electricItem.getMaxCharge() > 0 && electricItem.getCharge() < electricItem.getMaxCharge();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (electricItem == null || electricItem.getMaxCharge() <= 0) return 0;
        return (int) Math.min(13L * electricItem.getCharge() / electricItem.getMaxCharge(), 13L);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (electricItem == null || electricItem.getMaxCharge() <= 0) return super.getBarColor(stack);
        float ratio = (float) ((double) electricItem.getCharge() / (double) electricItem.getMaxCharge());
        return Mth.hsvToRgb(Math.max(0.0F, ratio) / 3.0F, 1.0F, 1.0F);
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        Minecraft mc = Minecraft.getInstance();

        if (level == null || mc.player == null) {
            return;
        }

        boolean sneakPressed = Screen.hasShiftDown();

        if (!sneakPressed) {
            tooltip.add(Component.translatable("buildinggadgets2.tooltips.holdshift", "shift")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            DimBlockPos boundTo = GadgetNBT.getBoundPos(stack);
            if (boundTo != null) {
                tooltip.add(Component.translatable("buildinggadgets2.tooltips.boundto", boundTo.levelKey.location().getPath(), "[" + boundTo.blockPos.toShortString() + "]").setStyle(Styles.GOLD));
            }
        }

        GadgetTier tier = GadgetTier.get(stack);
        tooltip.add(Component.translatable("buildinggadgets2.tooltips.tier",
                tier.displayName, tier.maxRange, tier.blocksPerTick * 20).withStyle(ChatFormatting.AQUA));

        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (electricItem != null) {
            ElectricStats.addCurrentChargeTooltip(tooltip, electricItem.getCharge(), electricItem.getMaxCharge(), electricItem.getTier());
        }
    }

    /// Actions

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack gadget = player.getItemInHand(hand);

        if (level.isClientSide())
            return InteractionResultHolder.success(gadget);

        BlockHitResult lookingAt = VectorHelper.getLookingAt(player, gadget);
        if (level.getBlockState(lookingAt.getBlockPos()).isAir() && GadgetNBT.getAnchorPos(gadget).equals(GadgetNBT.nullPos))
            return InteractionResultHolder.success(gadget);
        ItemActionContext context = new ItemActionContext(lookingAt.getBlockPos(), lookingAt, player, level, hand, gadget);

        if (player.isShiftKeyDown()) {
            if (GadgetNBT.getSetting(gadget, "bind")) {
                if (bindToInventory(level, player, gadget, lookingAt)) {
                    GadgetNBT.toggleSetting(gadget, "bind");
                    return InteractionResultHolder.success(gadget);
                } else {
                    return InteractionResultHolder.fail(gadget);
                }
            }
            return this.onShiftAction(context);
        }

        return this.onAction(context);
    }

    InteractionResultHolder<ItemStack> onAction(ItemActionContext context) {
        return InteractionResultHolder.pass(context.stack());
    }

    InteractionResultHolder<ItemStack> onShiftAction(ItemActionContext context) {
        return InteractionResultHolder.pass(context.stack());
    }

    public boolean bindToInventory(Level level, Player player, ItemStack gadget, BlockHitResult lookingAt) {
        BlockEntity blockEntity = level.getBlockEntity(lookingAt.getBlockPos());
        if (blockEntity != null) {
            // Support direct in-world binding to AE2 Wireless Access Points as well as item containers
            if (blockEntity instanceof IWirelessAccessPoint) {
                GadgetNBT.setBoundPos(gadget, new DimBlockPos(level, lookingAt.getBlockPos()));
                GadgetNBT.setToolValue(gadget, -1, "binddirection");
                player.displayClientMessage(Component.translatable("buildinggadgets2.messages.bindsuccess", lookingAt.getBlockPos().toShortString()), true);
                return true;
            }
            LazyOptional<IItemHandler> handler = blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER, lookingAt.getDirection());
            if (handler.isPresent()) {
                GadgetNBT.setBoundPos(gadget, new DimBlockPos(level, lookingAt.getBlockPos()));
                GadgetNBT.setToolValue(gadget, lookingAt.getDirection().ordinal(), "binddirection");
                player.displayClientMessage(Component.translatable("buildinggadgets2.messages.bindsuccess", lookingAt.getBlockPos().toShortString()), true);
                return true;
            }
        }
        DimBlockPos existingBind = GadgetNBT.getBoundPos(gadget);
        if (existingBind == null) {
            player.displayClientMessage(Component.translatable("buildinggadgets2.messages.bindfailed"), true);
        } else {
            GadgetNBT.clearBoundPos(gadget);
            player.displayClientMessage(Component.translatable("buildinggadgets2.messages.bindremoved"), true);
            return true;
        }
        return false;
    }

    public ResourceLocation rotateModes(ItemStack stack) {
        ImmutableSortedSet<BaseMode> modesForGadget = GadgetModes.INSTANCE.getModesForGadget(this.gadgetTarget(stack));
        if (modesForGadget.isEmpty()) return GadgetNBT.getMode(stack).getId();
        var arrayOfModes = new ArrayList<>(modesForGadget);
        var currentMode = GadgetNBT.getMode(stack);

        var modeIndex = arrayOfModes.indexOf(currentMode);

        if (modeIndex == -1 || (++modeIndex >= arrayOfModes.size())) {
            modeIndex = 0;
        }

        var mode = arrayOfModes.get(modeIndex);
        GadgetNBT.setMode(stack, mode);

        return mode.getId();
    }

    public GadgetTarget gadgetTarget(ItemStack stack) {
        return gadgetTarget();
    }

    public abstract GadgetTarget gadgetTarget();

    public static ItemStack getGadget(Player player) {
        ItemStack heldItem = player.getMainHandItem();
        if (!(heldItem.getItem() instanceof BaseGadget)) {
            heldItem = player.getOffhandItem();
            if (!(heldItem.getItem() instanceof BaseGadget)) {
                return ItemStack.EMPTY;
            }
        }
        return heldItem;
    }

    public static BlockPos getHitPos(ItemActionContext context) {
        BlockPos anchorPos = GadgetNBT.getAnchorPos(context.stack());
        return anchorPos.equals(GadgetNBT.nullPos) ? context.pos() : anchorPos;
    }

    public boolean canUndo(Level level, Player player, ItemStack gadget) {
        BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(level.getServer()).overworld());
        ArrayList<StatePos> undoList = bg2Data.peekUndoList(GadgetNBT.peekUndoList(gadget));
        for (StatePos statePos : undoList) {
            if (!level.isLoaded(statePos.pos)) {
                player.displayClientMessage(Component.translatable("buildinggadgets2.messages.undofailedunloaded", statePos.pos.toShortString()), true);
                return false;
            }
        }
        return true;
    }

    public void undo(Level level, Player player, ItemStack gadget) {
        if (!canUndo(level, player, gadget)) return;
        BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(level.getServer()).overworld());
        UUID buildUUID = GadgetNBT.popUndoList(gadget);
        ServerTickHandler.stopBuilding(buildUUID);
        ArrayList<StatePos> undoList = bg2Data.popUndoList(buildUUID);
        if (undoList.isEmpty()) return;
        Collections.reverse(undoList);

        ArrayList<BlockPos> todoList = new ArrayList<>(undoList.size());
        for (StatePos statePos : undoList) {
            todoList.add(statePos.pos);
        }
        boolean giveItemsBack = !player.isCreative();
        BuildingUtils.removeTickHandler(level, player, todoList, giveItemsBack, giveItemsBack, gadget);
    }
}

package com.direwolf20.buildinggadgets2.integration;

import com.direwolf20.buildinggadgets2.api.gadgets.GadgetTier;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.util.BuildingUtils;
import com.direwolf20.buildinggadgets2.util.DimBlockPos;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.GadgetUtils;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.datatypes.TagPos;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidStack;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.features.IGridLinkableHandler;
import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import com.suried.gtoutils.schedule.Schedulers;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Future;

public class AE2Methods {

    public static final IGridLinkableHandler LINKABLE_HANDLER = new LinkableHandler();

    // GTO AE2 15.2611.26+ WirelessSignalHooks bridge (published Maven artifact is 15.2611.25)
    private static final @Nullable MethodHandle SIGNAL_GET;
    private static final @Nullable MethodHandle SIGNAL_IS_GRID_BLOCKED;
    private static final @Nullable MethodHandle SIGNAL_IS_NODE_BLOCKED;

    static {
        MethodHandle get = null, gridBlocked = null, nodeBlocked = null;
        try {
            var lookup = MethodHandles.publicLookup();
            Class<?> hooks = Class.forName("com.gto.ae.hooks.WirelessSignalHooks");
            Class<?> blocker = Class.forName("com.gto.ae.hooks.IWirelessSignalBlocker");
            get = lookup.findStatic(hooks, "get", MethodType.methodType(blocker));
            gridBlocked = lookup.findVirtual(blocker, "isGridBlocked", MethodType.methodType(boolean.class, Level.class, IGrid.class));
            nodeBlocked = lookup.findVirtual(blocker, "isBlocked", MethodType.methodType(boolean.class, Level.class, IGridNode.class));
        } catch (ReflectiveOperationException ignored) {
            // AE2 build does not include GTO WirelessSignalHooks; treat wireless signals as unblocked.
        }
        SIGNAL_GET = get;
        SIGNAL_IS_GRID_BLOCKED = gridBlocked;
        SIGNAL_IS_NODE_BLOCKED = nodeBlocked;
    }

    public record GridAccess(IGrid grid, MEStorage storage, IActionSource source) {}

    public static void registerItems() {
        GridLinkables.register(Registration.Building_Gadget.get(), LINKABLE_HANDLER);
        GridLinkables.register(Registration.Exchanging_Gadget.get(), LINKABLE_HANDLER);
        GridLinkables.register(Registration.CopyPaste_Gadget.get(), LINKABLE_HANDLER);
        GridLinkables.register(Registration.CutPaste_Gadget.get(), LINKABLE_HANDLER);
        GridLinkables.register(Registration.Destruction_Gadget.get(), LINKABLE_HANDLER);
    }

    public static class LinkableHandler implements IGridLinkableHandler {
        @Override
        public boolean canLink(ItemStack stack) {
            return stack.getItem() instanceof BaseGadget;
        }

        @Override
        public void link(ItemStack itemStack, GlobalPos pos) {
            GadgetNBT.setBoundPos(itemStack, new DimBlockPos(pos.dimension(), pos.pos()));
            GadgetNBT.setToolValue(itemStack, -1, "binddirection");
        }

        @Override
        public void unlink(ItemStack itemStack) {
            GadgetNBT.clearBoundPos(itemStack);
        }
    }

    @Nullable
    private static GridAccess resolveGrid(DimBlockPos boundInventory, Player player) {
        if (player.getServer() == null) return null;
        Level level = boundInventory.getLevel(player.getServer());
        if (level == null || !level.isLoaded(boundInventory.blockPos)) return null;
        BlockEntity blockEntity = level.getBlockEntity(boundInventory.blockPos);
        if (!(blockEntity instanceof IWirelessAccessPoint accessPoint)) return null;
        IGrid grid = accessPoint.getGrid();
        if (grid == null || !grid.getEnergyService().isNetworkPowered()) return null;
        if (isGridSignalBlocked(player.level(), grid)) return null;

        // Check bound access point first, then any other active WAP on the same ME grid
        IWirelessAccessPoint activeWap = isWithinWapRange(player, accessPoint, grid) ? accessPoint : findActiveWap(player, grid);
        if (activeWap == null) return null;

        return new GridAccess(grid, grid.getStorageService().getInventory(), IActionSource.ofPlayer(player, activeWap));
    }

    @Nullable
    public static GridAccess resolveGridAccess(DimBlockPos boundInventory, Player player) {
        return resolveGrid(boundInventory, player);
    }

    private static boolean isGridSignalBlocked(Level level, IGrid grid) {
        if (SIGNAL_GET == null) return false;
        try {
            Object blocker = SIGNAL_GET.invoke();
            return (boolean) SIGNAL_IS_GRID_BLOCKED.invoke(blocker, level, grid);
        } catch (Throwable ignored) {
            // Degrade gracefully if hook invocation fails unexpectedly.
            return false;
        }
    }

    private static boolean isNodeSignalBlocked(Level level, @Nullable IGridNode node) {
        if (SIGNAL_GET == null) return false;
        try {
            Object blocker = SIGNAL_GET.invoke();
            return (boolean) SIGNAL_IS_NODE_BLOCKED.invoke(blocker, level, node);
        } catch (Throwable ignored) {
            // Degrade gracefully if hook invocation fails unexpectedly.
            return false;
        }
    }

    private static boolean isWithinWapRange(Player player, IWirelessAccessPoint wap, IGrid grid) {
        if (wap.getGrid() != grid || !wap.isActive()) return false;
        if (isNodeSignalBlocked(player.level(), wap.getActionableNode())) return false;
        var loc = wap.getLocation();
        if (loc.getLevel() != player.level()) return false;
        var pos = loc.getPos();
        // Match AE2 WirelessTerminalMenuHost#getWapSqDistance: origin-to-player distance strictly less than range
        double distSq = player.distanceToSqr(pos.getX(), pos.getY(), pos.getZ());
        double range = wap.getRange();
        return distSq < range * range;
    }

    @Nullable
    private static IWirelessAccessPoint findActiveWap(Player player, IGrid grid) {
        for (WirelessAccessPointBlockEntity wap : grid.getActiveMachines(WirelessAccessPointBlockEntity.class)) {
            if (isWithinWapRange(player, wap, grid)) {
                return wap;
            }
        }
        return null;
    }

    public static void checkAE2ForItems(DimBlockPos boundInventory, Player player, List<ItemStack> testArray, boolean simulate) {
        checkAE2ForItems(resolveGrid(boundInventory, player), testArray, simulate);
    }

    public static void checkAE2ForItems(@Nullable GridAccess access, List<ItemStack> testArray, boolean simulate) {
        if (access == null) return;
        Iterator<ItemStack> iterator = testArray.iterator();
        while (iterator.hasNext()) {
            ItemStack itemStack = iterator.next();
            AEItemKey itemKey = AEItemKey.of(itemStack);
            if (itemKey == null) continue;
            long amountExtracted = access.storage.extract(itemKey, itemStack.getCount(), Actionable.SIMULATE, access.source);
            if (amountExtracted == itemStack.getCount()) {
                if (!simulate) {
                    access.storage.extract(itemKey, itemStack.getCount(), Actionable.MODULATE, access.source);
                }
                iterator.remove();
            }
        }
    }

    public static void checkAE2ForFluids(DimBlockPos boundInventory, Player player, FluidStack fluidStack, boolean simulate) {
        checkAE2ForFluids(resolveGrid(boundInventory, player), fluidStack, simulate);
    }

    public static void checkAE2ForFluids(@Nullable GridAccess access, FluidStack fluidStack, boolean simulate) {
        if (access == null) return;
        AEFluidKey fluidKey = AEFluidKey.of(fluidStack);
        if (fluidKey == null) return;
        long amountExtracted = access.storage.extract(fluidKey, fluidStack.getAmount(), Actionable.SIMULATE, access.source);
        if (amountExtracted == fluidStack.getAmount()) {
            if (!simulate) {
                access.storage.extract(fluidKey, fluidStack.getAmount(), Actionable.MODULATE, access.source);
            }
            fluidStack.shrink(fluidStack.getAmount());
        }
    }

    public static void insertIntoAE2(Player player, DimBlockPos boundInventory, ItemStack tempReturnedItem) {
        GridAccess access = resolveGrid(boundInventory, player);
        if (access == null) return;
        AEItemKey itemKey = AEItemKey.of(tempReturnedItem);
        if (itemKey == null) return;
        long amountInserted = access.storage.insert(itemKey, tempReturnedItem.getCount(), Actionable.MODULATE, access.source);
        tempReturnedItem.shrink((int) amountInserted);
    }

    public static void insertFluidIntoAE2(Player player, DimBlockPos boundInventory, FluidStack returnedFluid) {
        GridAccess access = resolveGrid(boundInventory, player);
        if (access == null) return;
        AEFluidKey fluidKey = AEFluidKey.of(returnedFluid);
        if (fluidKey == null) return;
        long amountInserted = access.storage.insert(fluidKey, returnedFluid.getAmount(), Actionable.SIMULATE, access.source);
        if (amountInserted == returnedFluid.getAmount()) {
            access.storage.insert(fluidKey, returnedFluid.getAmount(), Actionable.MODULATE, access.source);
            returnedFluid.shrink(returnedFluid.getAmount());
        }
    }

    /// MK3 AE2 Auto-Craft for missing blueprint materials

    private record PendingCraft(AEItemKey key, Future<ICraftingPlan> future) {}

    public static void orderMissingMaterials(ServerPlayer player, ItemStack gadget, List<StatePos> buildList, @Nullable List<TagPos> teMap) {
        GadgetTier tier = GadgetTier.get(gadget);
        if (!tier.canAutoCraft && !player.isCreative()) {
            player.displayClientMessage(Component.translatable("buildinggadgets2.messages.autocraft_tier_required"), true);
            return;
        }
        DimBlockPos boundPos = GadgetNBT.getBoundPos(gadget);
        if (boundPos == null) {
            player.displayClientMessage(Component.translatable("buildinggadgets2.messages.autocraft_no_me"), true);
            return;
        }
        GridAccess access = resolveGrid(boundPos, player);
        if (access == null) {
            player.displayClientMessage(Component.translatable("buildinggadgets2.messages.autocraft_no_me"), true);
            return;
        }

        ServerLevel serverLevel = player.serverLevel();
        var required = new Object2LongOpenHashMap<AEItemKey>();

        for (StatePos sp : buildList) {
            if (sp.state.isAir() || !sp.state.getFluidState().isEmpty() || AE2PartIntegration.isCableBus(sp.state)) continue;
            List<ItemStack> drops = GadgetUtils.getDropsForBlockState(serverLevel, BlockPos.ZERO, sp.state, player);
            for (ItemStack stack : drops) {
                AEItemKey key = AEItemKey.of(stack);
                if (key != null) required.addTo(key, stack.getCount());
            }
        }
        if (teMap != null) {
            for (TagPos tp : teMap) {
                CompoundTag tag = tp.tag;
                if (AE2PartIntegration.isPartConfigTag(tag) && tag.contains("parts", Tag.TAG_LIST)) {
                    ListTag parts = tag.getList("parts", Tag.TAG_COMPOUND);
                    for (int i = 0; i < parts.size(); i++) {
                        ResourceLocation id = ResourceLocation.tryParse(parts.getCompound(i).getString("item"));
                        if (id == null) continue;
                        Item item = BuiltInRegistries.ITEM.get(id);
                        AEItemKey key = AEItemKey.of(item);
                        if (key != null) required.addTo(key, 1L);
                    }
                } else if (GTIntegration.isCopyConfigTag(tag) && tag.contains("covers", Tag.TAG_LIST)) {
                    ListTag covers = tag.getList("covers", Tag.TAG_COMPOUND);
                    for (int i = 0; i < covers.size(); i++) {
                        ItemStack coverStack = ItemStack.of(covers.getCompound(i).getCompound("item"));
                        AEItemKey key = AEItemKey.of(coverStack);
                        if (key != null) required.addTo(key, 1L);
                    }
                }
            }
        }

        ICraftingService craftingService = access.grid.getCraftingService();
        List<PendingCraft> pending = new ArrayList<>();
        int uncraftable = 0;
        var it = required.object2LongEntrySet().fastIterator();
        while (it.hasNext()) {
            var entry = it.next();
            AEItemKey key = entry.getKey();
            long needed = entry.getLongValue();
            long inInv = BuildingUtils.countItemStacks(player, key.toStack());
            long inME = access.storage.extract(key, needed, Actionable.SIMULATE, access.source);
            long missing = needed - inInv - inME;
            if (missing <= 0L) continue;
            if (!craftingService.isCraftable(key)) {
                uncraftable++;
                continue;
            }
            Future<ICraftingPlan> future = craftingService.beginCraftingCalculation(
                    serverLevel, () -> access.source, key, missing, CalculationStrategy.CRAFT_LESS);
            pending.add(new PendingCraft(key, future));
        }

        if (pending.isEmpty()) {
            if (uncraftable > 0) {
                player.displayClientMessage(Component.translatable("buildinggadgets2.messages.autocraft_none_craftable", uncraftable), true);
            } else {
                player.displayClientMessage(Component.translatable("buildinggadgets2.messages.autocraft_nothing_missing"), true);
            }
            return;
        }

        final int totalUncraftable = uncraftable;
        pollCraftingPlans(serverLevel, player, access, craftingService, pending, totalUncraftable, 0, 0, 0);
    }

    private static void pollCraftingPlans(ServerLevel level, ServerPlayer player, GridAccess access,
                                          ICraftingService craftingService, List<PendingCraft> pending,
                                          int uncraftable, int ordered, int failed, int ticks) {
        Iterator<PendingCraft> iter = pending.iterator();
        while (iter.hasNext()) {
            PendingCraft job = iter.next();
            if (!job.future.isDone()) continue;
            iter.remove();
            try {
                ICraftingPlan plan = job.future.get();
                if (plan != null && !plan.simulation() && craftingService.submitJob(plan, null, null, false, access.source).successful()) {
                    ordered++;
                } else {
                    failed++;
                }
            } catch (Exception ignored) {
                // Calculation cancelled or failed asynchronously; count as failed order.
                failed++;
            }
        }
        if (pending.isEmpty() || ticks >= 40) {
            failed += pending.size();
            for (PendingCraft leftover : pending) {
                leftover.future.cancel(true);
            }
            player.displayClientMessage(Component.translatable("buildinggadgets2.messages.autocraft_result", ordered, failed, uncraftable), true);
            return;
        }
        final int nextOrdered = ordered;
        final int nextFailed = failed;
        final int nextTicks = ticks + 1;
        Schedulers.of(level).schedule(1, () -> pollCraftingPlans(level, player, access, craftingService, pending, uncraftable, nextOrdered, nextFailed, nextTicks));
    }
}

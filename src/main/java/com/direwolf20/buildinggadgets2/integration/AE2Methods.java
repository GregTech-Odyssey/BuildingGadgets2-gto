package com.direwolf20.buildinggadgets2.integration;

import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.util.DimBlockPos;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;

import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.player.Player;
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
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Iterator;
import java.util.List;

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

    public record GridAccess(MEStorage storage, IActionSource source) {}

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

        return new GridAccess(grid.getStorageService().getInventory(), IActionSource.ofPlayer(player, activeWap));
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

    public static long countItemsInAE2(DimBlockPos boundInventory, Player player, ItemStack itemStack) {
        GridAccess access = resolveGrid(boundInventory, player);
        if (access == null) return 0L;
        AEItemKey itemKey = AEItemKey.of(itemStack);
        if (itemKey == null) return 0L;
        return access.storage.extract(itemKey, Integer.MAX_VALUE, Actionable.SIMULATE, access.source);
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
}

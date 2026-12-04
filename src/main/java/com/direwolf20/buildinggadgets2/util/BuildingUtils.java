package com.direwolf20.buildinggadgets2.util;

import com.direwolf20.buildinggadgets2.api.gadgets.GadgetTier;
import com.direwolf20.buildinggadgets2.common.events.ServerBuildList;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.items.MatterManipulatorItem;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.integration.AE2Methods;
import com.direwolf20.buildinggadgets2.integration.AE2PartIntegration;
import com.direwolf20.buildinggadgets2.integration.CuriosIntegration;
import com.direwolf20.buildinggadgets2.setup.Config;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.datatypes.TagPos;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.item.IElectricItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

import org.jetbrains.annotations.Nullable;

import java.util.*;

import static com.direwolf20.buildinggadgets2.integration.AE2Methods.*;

public class BuildingUtils {

    public static IItemHandler getHandlerFromBound(Player player, DimBlockPos boundInventory, Direction direction) {
        Level level = boundInventory.getLevel(player.getServer());
        if (level == null) return null;
        BlockEntity blockEntity = level.getBlockEntity(boundInventory.blockPos);
        if (blockEntity == null) return null;
        LazyOptional<IItemHandler> handler = blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER, direction);
        if (handler.isPresent()) {
            return handler.resolve().get();
        }
        return null;
    }

    public static ItemStack checkFluidHandlerForFluids(IFluidHandlerItem handler, FluidStack fluidStack, boolean simulate) {
        FluidStack drainedStack = handler.drain(fluidStack, IFluidHandler.FluidAction.SIMULATE);
        if (drainedStack.getAmount() == fluidStack.getAmount()) {
            if (!simulate)
                handler.drain(fluidStack, IFluidHandler.FluidAction.EXECUTE);
            fluidStack.shrink(drainedStack.getAmount());
            return handler.getContainer();
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack insertFluidIntoHandler(IFluidHandlerItem handler, FluidStack fluidStack, boolean simulate) {
        int filled = handler.fill(fluidStack, IFluidHandler.FluidAction.SIMULATE);
        if (filled == fluidStack.getAmount()) {
            if (!simulate)
                handler.fill(fluidStack, IFluidHandler.FluidAction.EXECUTE);
            fluidStack.shrink(filled);
            return handler.getContainer();
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack checkItemForFluids(ItemStack itemStack, FluidStack fluidStack, boolean simulate) {
        LazyOptional<IItemHandler> itemStackCapability = itemStack.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
        if (itemStackCapability.isPresent()) {
            IItemHandler slotHandler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
            checkItemHandlerForFluids(slotHandler, fluidStack, simulate);
            if (fluidStack.isEmpty())
                return ItemStack.EMPTY; //The Item Handler removed this for us, so no need to remove it again!
        }
        LazyOptional<IFluidHandlerItem> fluidStackCapability = itemStack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM, null);
        if (fluidStackCapability.isPresent()) {
            IFluidHandlerItem fluidHandlerItem = fluidStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
            ItemStack returnedStack = checkFluidHandlerForFluids(fluidHandlerItem, fluidStack, simulate);
            if (fluidStack.isEmpty())
                return returnedStack;
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack insertFluidIntoItem(ItemStack itemStack, FluidStack fluidStack, boolean simulate) {
        LazyOptional<IItemHandler> itemStackCapability = itemStack.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
        if (itemStackCapability.isPresent()) {
            IItemHandler slotHandler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
            insertFluidIntoItemHandler(slotHandler, fluidStack, simulate);
            if (fluidStack.isEmpty())
                return ItemStack.EMPTY; //The Item Handler removed this for us, so no need to remove it again!
        }
        LazyOptional<IFluidHandlerItem> fluidStackCapability = itemStack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM, null);
        if (fluidStackCapability.isPresent()) {
            IFluidHandlerItem fluidHandlerItem = fluidStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
            ItemStack returnedStack = insertFluidIntoHandler(fluidHandlerItem, fluidStack, simulate);
            if (fluidStack.isEmpty())
                return returnedStack;
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack checkItemHandlerForFluids(IItemHandler handler, FluidStack fluidStack, boolean simulate) {
        for (int j = 0; j < handler.getSlots(); j++) {
            ItemStack itemInSlot = handler.getStackInSlot(j);
            ItemStack returnedStack = checkItemForFluids(itemInSlot.copy(), fluidStack, simulate);
            if (fluidStack.isEmpty()) {
                if (!simulate && !returnedStack.isEmpty()) {
                    if (itemInSlot.getCount() == 1) {
                        handler.extractItem(j, 1, false);
                        handler.insertItem(j, returnedStack, false);
                    } else {
                        handler.extractItem(j, 1, false);
                        ItemHandlerHelper.insertItemStacked(handler, returnedStack, false);
                    }
                }
                return returnedStack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack insertFluidIntoItemHandler(IItemHandler handler, FluidStack fluidStack, boolean simulate) {
        for (int j = 0; j < handler.getSlots(); j++) {
            ItemStack itemInSlot = handler.getStackInSlot(j);
            ItemStack returnedStack = insertFluidIntoItem(itemInSlot.copy().split(1), fluidStack, simulate);
            if (fluidStack.isEmpty()) {
                if (!simulate && !returnedStack.isEmpty()) {
                    if (itemInSlot.getCount() == 1) {
                        handler.extractItem(j, 1, false);
                        handler.insertItem(j, returnedStack, false);
                    } else {
                        handler.extractItem(j, 1, false);
                        ItemHandlerHelper.insertItemStacked(handler, returnedStack, false);
                    }
                }
                return returnedStack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static void checkInventoryForFluids(Inventory inventory, FluidStack fluidStack, boolean simulate) {
        for (int j = 0; j < inventory.getContainerSize(); j++) {
            ItemStack itemInSlot = inventory.getItem(j);
            ItemStack returnedStack = checkItemForFluids(itemInSlot, fluidStack, simulate);
            if (fluidStack.isEmpty()) { //Got all the fluids we need
                if (!simulate && !returnedStack.isEmpty()) {
                    inventory.setItem(j, returnedStack);
                }
                break;
            }
        }
    }

    public static boolean removeFluidStacksFromInventory(Player player, FluidStack fluidStack, boolean simulate, DimBlockPos boundInventory, Direction direction) {
        AE2Methods.GridAccess gridAccess = boundInventory == null || fluidStack.isEmpty()
                ? null : AE2Methods.resolveGridAccess(boundInventory, player);
        return removeFluidStacksFromInventory(player, fluidStack, simulate, boundInventory, direction, gridAccess);
    }

    public static boolean removeFluidStacksFromInventory(Player player, FluidStack fluidStack, boolean simulate, DimBlockPos boundInventory, Direction direction, @Nullable AE2Methods.GridAccess gridAccess) {
        if (fluidStack.isEmpty()) return false;
        //Check Bound Inventory First
        if (boundInventory != null) {
            AE2Methods.checkAE2ForFluids(gridAccess, fluidStack, simulate);
            if (fluidStack.isEmpty()) return true;
            IItemHandler boundHandler = getHandlerFromBound(player, boundInventory, direction);
            if (boundHandler != null) {
                checkItemHandlerForFluids(boundHandler, fluidStack, simulate);
            }
        }

        if (fluidStack.isEmpty()) return true;
        //Check curious slots second:
        if (CuriosIntegration.isLoaded()) {
            LazyOptional<ICuriosItemHandler> curiosOpt = CuriosApi.getCuriosHelper().getCuriosHandler(player);
            if (curiosOpt.isPresent()) {
                curiosOpt.resolve().get().getCurios().forEach((id, stackHandler) -> {
                    for (int j = 0; j < stackHandler.getSlots(); j++) {
                        ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(j);
                        checkItemForFluids(itemInSlot, fluidStack, simulate);
                    }
                });
            }
        }
        if (fluidStack.isEmpty()) return true;

        Inventory playerInventory = player.getInventory();
        checkInventoryForFluids(playerInventory, fluidStack, simulate);
        if (fluidStack.isEmpty()) return true;
        return false;
    }

    public static void checkHandlerForItems(IItemHandler handler, List<ItemStack> testArray, boolean simulate) {
        for (int j = 0; j < handler.getSlots(); j++) {
            ItemStack itemInSlot = handler.getStackInSlot(j);
            LazyOptional<IItemHandler> itemStackCapability = itemInSlot.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
            if (itemStackCapability.isPresent()) {
                IItemHandler slotHandler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
                checkHandlerForItems(slotHandler, testArray, simulate);
                if (testArray.isEmpty()) break;
            } else {
                for (int i = 0; i < testArray.size(); i++) {
                    ItemStack matchingStack = testArray.get(i);
                    if (ItemStack.isSameItem(matchingStack, itemInSlot) && itemInSlot.getCount() >= matchingStack.getCount()) {
                        handler.extractItem(j, matchingStack.getCount(), simulate);
                        testArray.remove(i);
                        break;
                    }
                }
            }
            if (testArray.isEmpty()) break;
        }
    }

    public static void checkInventoryForItems(Inventory inventory, List<ItemStack> testArray, boolean simulate) {
        for (int j = 0; j < inventory.getContainerSize(); j++) {
            ItemStack itemInSlot = inventory.getItem(j);
            LazyOptional<IItemHandler> itemStackCapability = itemInSlot.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
            if (itemStackCapability.isPresent()) {
                IItemHandler slotHandler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
                checkHandlerForItems(slotHandler, testArray, simulate);
                if (testArray.isEmpty()) break;
            } else {
                for (int i = 0; i < testArray.size(); i++) {
                    ItemStack matchingStack = testArray.get(i);
                    if (ItemStack.isSameItem(matchingStack, itemInSlot) && itemInSlot.getCount() >= matchingStack.getCount()) {
                        if (!simulate)
                            itemInSlot.shrink(matchingStack.getCount());
                        testArray.remove(i);
                        break;
                    }
                }
            }
            if (testArray.isEmpty()) break;
        }
    }

    public static boolean removeStacksFromInventory(Player player, List<ItemStack> itemStacks, boolean simulate, DimBlockPos boundInventory, Direction direction) {
        AE2Methods.GridAccess gridAccess = boundInventory == null || itemStacks.isEmpty()
                ? null : AE2Methods.resolveGridAccess(boundInventory, player);
        return removeStacksFromInventory(player, itemStacks, simulate, boundInventory, direction, gridAccess);
    }

    public static boolean removeStacksFromInventory(Player player, List<ItemStack> itemStacks, boolean simulate, DimBlockPos boundInventory, Direction direction, @Nullable AE2Methods.GridAccess gridAccess) {
        if (itemStacks.isEmpty() || itemStacks.contains(Items.AIR.getDefaultInstance())) return false;
        ArrayList<ItemStack> testArray = new ArrayList<>(itemStacks);
        //Check Bound Inventory First
        if (boundInventory != null) {
            AE2Methods.checkAE2ForItems(gridAccess, testArray, simulate);
            if (testArray.isEmpty()) return true;
            IItemHandler boundHandler = getHandlerFromBound(player, boundInventory, direction);
            if (boundHandler != null) {
                checkHandlerForItems(boundHandler, testArray, simulate);
            }
        }

        if (testArray.isEmpty()) return true;
        //Check curious slots second:
        if (CuriosIntegration.isLoaded()) {
            LazyOptional<ICuriosItemHandler> curiosOpt = CuriosApi.getCuriosHelper().getCuriosHandler(player);
            if (curiosOpt.isPresent()) {
                curiosOpt.resolve().get().getCurios().forEach((id, stackHandler) -> {
                    for (int j = 0; j < stackHandler.getSlots(); j++) {
                        ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(j);
                        LazyOptional<IItemHandler> itemStackCapability = itemInSlot.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
                        if (itemStackCapability.isPresent()) {
                            IItemHandler slotHandler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
                            checkHandlerForItems(slotHandler, testArray, simulate);
                            if (testArray.isEmpty()) break;
                        }
                    }
                });
            }
        }
        if (testArray.isEmpty()) return true;

        Inventory playerInventory = player.getInventory();
        checkInventoryForItems(playerInventory, testArray, simulate);
        if (testArray.isEmpty()) return true;
        return false;
    }

    public static int countItemStacks(Player player, ItemStack itemStack) {
        if (itemStack.isEmpty() || itemStack.is(Items.AIR)) return 0;
        Inventory playerInventory = player.getInventory();
        final int[] counter = {0};

        //Check curious slots first:
        if (CuriosIntegration.isLoaded()) {
            LazyOptional<ICuriosItemHandler> curiosOpt = CuriosApi.getCuriosHelper().getCuriosHandler(player);
            if (curiosOpt.isPresent()) {
                curiosOpt.resolve().get().getCurios().forEach((id, stackHandler) -> {
                    for (int i = 0; i < stackHandler.getSlots(); i++) {
                        ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(i);
                        LazyOptional<IItemHandler> itemStackCapability = itemInSlot.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
                        if (itemStackCapability.isPresent()) {
                            IItemHandler slotHandler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
                            for (int j = 0; j < slotHandler.getSlots(); j++) {
                                ItemStack itemInBagSlot = slotHandler.getStackInSlot(j);
                                if (ItemStack.isSameItem(itemInBagSlot, itemStack))
                                    counter[0] += itemInBagSlot.getCount();
                            }
                        }
                    }
                });
            }
        }

        for (int i = 0; i < playerInventory.getContainerSize(); i++) {
            ItemStack slotStack = playerInventory.getItem(i);
            LazyOptional<IItemHandler> itemStackCapability = slotStack.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
            if (itemStackCapability.isPresent()) {
                IItemHandler handler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
                for (int j = 0; j < handler.getSlots(); j++) {
                    ItemStack itemInSlot = handler.getStackInSlot(j);
                    if (ItemStack.isSameItem(itemInSlot, itemStack))
                        counter[0] += itemInSlot.getCount();
                }
            } else {
                if (ItemStack.isSameItem(slotStack, itemStack))
                    counter[0] += slotStack.getCount();
            }
        }
        return counter[0];
    }

    public static void giveFluidToPlayer(Player player, FluidStack returnedFluid, DimBlockPos boundInventory, Direction direction) {
        //Check Bound Inventory First
        if (boundInventory != null) {
            insertFluidIntoAE2(player, boundInventory, returnedFluid);
            if (returnedFluid.isEmpty()) return;
            IItemHandler boundHandler = getHandlerFromBound(player, boundInventory, direction);
            if (boundHandler != null) {
                insertFluidIntoItemHandler(boundHandler, returnedFluid, false);
            }
        }
        if (returnedFluid.isEmpty()) return;

        //Look for matching itemstacks inside curios inventories second - if found, insert there!
        if (CuriosIntegration.isLoaded()) {
            LazyOptional<ICuriosItemHandler> curiosOpt = CuriosApi.getCuriosHelper().getCuriosHandler(player);
            if (curiosOpt.isPresent()) {
                curiosOpt.resolve().get().getCurios().forEach((id, stackHandler) -> {
                    for (int i = 0; i < stackHandler.getSlots(); i++) {
                        ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(i);
                        insertFluidIntoItem(itemInSlot, returnedFluid, false);
                        if (returnedFluid.isEmpty()) return;
                    }
                });
            }
        }
        //Now look inside the players inventory
        Inventory playerInventory = player.getInventory();
        for (int i = 0; i < playerInventory.getContainerSize(); i++) { //If this fails the fluid just gets voided!
            ItemStack slotStack = playerInventory.getItem(i);
            ItemStack returnedStack = insertFluidIntoItem(slotStack.copy().split(1), returnedFluid, false);
            if (!returnedStack.isEmpty()) {
                if (slotStack.getCount() == 1) {
                    playerInventory.setItem(i, returnedStack);
                } else {
                    slotStack.shrink(1);
                    if (!player.addItem(returnedStack)) {
                        BlockPos dropPos = player.getOnPos();
                        ItemEntity itementity = new ItemEntity(player.level(), dropPos.getX(), dropPos.getY(), dropPos.getZ(), returnedStack);
                        itementity.setPickUpDelay(40);
                        player.level().addFreshEntity(itementity);
                    }
                }
                return;
            }
        }
    }

    public static void giveItemToPlayer(Player player, ItemStack returnedItem, DimBlockPos boundInventory, Direction direction) {
        //Check Bound Inventory First
        ItemStack tempReturnedItem = returnedItem.copy();
        if (boundInventory != null) {
            insertIntoAE2(player, boundInventory, tempReturnedItem);
            if (tempReturnedItem.isEmpty()) return;
            IItemHandler boundHandler = getHandlerFromBound(player, boundInventory, direction);
            if (boundHandler != null) {
                tempReturnedItem = ItemHandlerHelper.insertItemStacked(boundHandler, returnedItem, false);
            }
        }
        if (tempReturnedItem.isEmpty()) return;
        ItemStack realReturnedItem = tempReturnedItem.copy();

        //Look for matching itemstacks inside curios inventories second - if found, insert there!
        if (CuriosIntegration.isLoaded()) {
            LazyOptional<ICuriosItemHandler> curiosOpt = CuriosApi.getCuriosHelper().getCuriosHandler(player);
            if (curiosOpt.isPresent()) {
                curiosOpt.resolve().get().getCurios().forEach((id, stackHandler) -> {
                    for (int i = 0; i < stackHandler.getSlots(); i++) {
                        ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(i);
                        LazyOptional<IItemHandler> itemStackCapability = itemInSlot.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
                        if (itemStackCapability.isPresent()) {
                            IItemHandler slotHandler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
                            for (int j = 0; j < slotHandler.getSlots(); j++) {
                                ItemStack itemInBagSlot = slotHandler.getStackInSlot(j);
                                if (ItemStack.isSameItem(itemInBagSlot, realReturnedItem))
                                    slotHandler.insertItem(j, realReturnedItem.split(slotHandler.getSlotLimit(j) - itemInBagSlot.getCount()), false);
                                if (realReturnedItem.isEmpty()) return;
                            }
                        }
                    }
                });
            }
            if (realReturnedItem.isEmpty()) return;
        }
        //Now look for bags inside the players inventory
        Inventory playerInventory = player.getInventory();
        for (int i = 0; i < playerInventory.getContainerSize(); i++) {
            ItemStack slotStack = playerInventory.getItem(i);
            LazyOptional<IItemHandler> itemStackCapability = slotStack.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
            if (itemStackCapability.isPresent()) {
                IItemHandler handler = itemStackCapability.orElseThrow(IllegalStateException::new); // This should never throw
                for (int j = 0; j < handler.getSlots(); j++) {
                    ItemStack itemInSlot = handler.getStackInSlot(j);
                    if (ItemStack.isSameItem(itemInSlot, realReturnedItem))
                        handler.insertItem(j, realReturnedItem.split(handler.getSlotLimit(j) - itemInSlot.getCount()), false);
                    if (realReturnedItem.isEmpty()) break;
                }
            }
        }
        if (realReturnedItem.isEmpty()) return;

        //Finally just give it to the player already!
        if (!player.addItem(realReturnedItem)) {
            BlockPos dropPos = player.getOnPos();
            ItemEntity itementity = new ItemEntity(player.level(), dropPos.getX(), dropPos.getY(), dropPos.getZ(), realReturnedItem);
            itementity.setPickUpDelay(40);
            player.level().addFreshEntity(itementity);
        }
    }

    public static long getEnergyStored(ItemStack gadget) {
        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(gadget);
        return electricItem != null ? electricItem.getCharge() : 0L;
    }

    public static long getEnergyCost(ItemStack gadget) {
        if (gadget.getItem() instanceof BaseGadget baseGadget) {
            return baseGadget.getEnergyCost();
        }
        return -1L;
    }

    public static long calculateEnergyCost(ItemStack gadget, Level level, Player player, BlockPos worldPos, BlockState state) {
        long baseCost = getEnergyCost(gadget);
        if (baseCost <= 0L || !Config.DYNAMIC_ENERGY_COST.get()) return baseCost;
        float destroySpeed = state.getDestroySpeed(level, worldPos);
        double hardness = destroySpeed <= 0f ? 1.0 : Math.min(destroySpeed, 50.0);
        long teMult = state.hasBlockEntity() ? 4L : 1L;
        long distCost = (long) (player.blockPosition().distSqr(worldPos) * Config.DISTANCE_COST_FACTOR.get());
        return Math.max(baseCost, (long) (baseCost * hardness) * teMult + distCost);
    }

    public static boolean hasEnoughEnergy(ItemStack gadget) {
        long energyCost = getEnergyCost(gadget);
        return energyCost >= 0 && hasEnoughEnergy(gadget, energyCost);
    }

    public static boolean hasEnoughEnergy(ItemStack gadget, long cost) {
        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(gadget);
        return electricItem != null && electricItem.canUse(cost);
    }

    public static void useEnergy(ItemStack gadget) {
        long cost = getEnergyCost(gadget);
        if (cost > 0) {
            useEnergy(gadget, cost);
        }
    }

    public static void useEnergy(ItemStack gadget, long cost) {
        IElectricItem electricItem = GTCapabilityHelper.getElectricItem(gadget);
        if (electricItem != null) {
            electricItem.discharge(cost, Integer.MAX_VALUE, true, false, false);
        }
    }

    public static UUID build(Level level, Player player, ArrayList<StatePos> blockPosList, BlockPos lookingAt, ItemStack gadget, boolean needItems) {
        UUID buildUUID = UUID.randomUUID();
        FakeRenderingWorld fakeRenderingWorld = new FakeRenderingWorld(level, blockPosList, lookingAt);
        DimBlockPos boundPos = GadgetNBT.getBoundPos(gadget);
        int dir = boundPos == null ? -1 : GadgetNBT.getToolValue(gadget, "binddirection");
        Direction direction = dir == -1 ? null : Direction.values()[dir];
        AE2Methods.GridAccess gridAccess = player.isCreative() || boundPos == null || !needItems || !GadgetTier.get(gadget).canAccessME
                ? null : AE2Methods.resolveGridAccess(boundPos, player);
        for (StatePos pos : blockPosList) {
            if (pos.state.isAir()) continue; //Since we store air now
            BlockPos blockPos = pos.pos;
            if (!EventHelpers.mayPlace((ServerLevel)level, player, blockPos))
                continue; //Chunk Protection like spawn and FTB Utils
            if (!level.getBlockState(blockPos.offset(lookingAt)).canBeReplaced())
                continue; //Skip this block if it can't be placed (Avoids using energy)
            if (MatterManipulatorItem.isBuilding(gadget) && needItems && !pos.state.canSurvive(level, blockPos.offset(lookingAt)))
                continue; //Don't do this validation for copy/paste
            if (pos.state.getFluidState().isEmpty()) { //Check for items
                if (!player.isCreative() && needItems && !AE2PartIntegration.isCableBus(pos.state)) { //AE2 cable bus parts are consumed inside AE2PartIntegration#applyParts
                    List<ItemStack> neededItems = GadgetUtils.getDropsForBlockState((ServerLevel) level, blockPos.offset(lookingAt), pos.state, player);
                    if (!removeStacksFromInventory(player, neededItems, true, boundPos, direction, gridAccess))
                        continue; //Continue to the next position
                }
            } else { //Check For Fluids
                FluidState fluidState = pos.state.getFluidState();
                if (!fluidState.isEmpty() && fluidState.isSource()) { //This should always be true since we only copy sources
                    Fluid fluid = fluidState.getType();
                    FluidStack fluidStack = new FluidStack(fluid, 1000); //Sources are always 1000, right?
                    if (!player.isCreative() && needItems) { //Check if player has needed items before using energy -- a real check happens again in ServerTicks
                        if (!removeFluidStacksFromInventory(player, fluidStack, true, boundPos, direction, gridAccess))
                            continue; //Continue to the next position
                    }
                }
            }
            long cost = calculateEnergyCost(gadget, level, player, blockPos.offset(lookingAt), pos.state);
            if (!player.isCreative() && !hasEnoughEnergy(gadget, cost)) {
                player.displayClientMessage(Component.translatable("buildinggadgets2.messages.outofpower"), true);
                break; //Break out if we're out of power
            }
            if (!player.isCreative()) {
                useEnergy(gadget, cost);
            }
            ServerTickHandler.addToMap(buildUUID, new StatePos(fakeRenderingWorld.getBlockStateWithoutReal(pos.pos), pos.pos), level, GadgetNBT.getRenderTypeByte(gadget), player, needItems, false, gadget, ServerBuildList.BuildType.BUILD, true, lookingAt);
        }
        return buildUUID;
    }

    public static UUID exchange(Level level, Player player, ArrayList<StatePos> blockPosList, BlockPos lookingAt, ItemStack gadget, boolean needItems, boolean returnItems) {
        UUID buildUUID = UUID.randomUUID();
        FakeRenderingWorld fakeRenderingWorld = new FakeRenderingWorld(level, blockPosList, lookingAt);
        DimBlockPos boundPos = GadgetNBT.getBoundPos(gadget);
        int dir = boundPos == null ? -1 : GadgetNBT.getToolValue(gadget, "binddirection");
        Direction direction = dir == -1 ? null : Direction.values()[dir];
        AE2Methods.GridAccess gridAccess = player.isCreative() || boundPos == null || !needItems || !GadgetTier.get(gadget).canAccessME
                ? null : AE2Methods.resolveGridAccess(boundPos, player);
        for (StatePos pos : blockPosList) {
            BlockPos blockPos = pos.pos;
            if (!EventHelpers.mayExchange((ServerLevel)level, player, blockPos))
                continue; //Chunk Protection like spawn and FTB Utils
            if (level.getBlockState(blockPos.offset(lookingAt)).equals(pos.state))
                continue; //No need to replace blocks if they already match!
            if (!GadgetUtils.isValidBlockState(level.getBlockState(blockPos.offset(lookingAt)), level, blockPos))
                continue;
            if (MatterManipulatorItem.isBuilding(gadget) && needItems && !pos.state.canSurvive(level, blockPos.offset(lookingAt)))
                continue;  //Don't do this validation for copy/paste
            if (pos.state.getFluidState().isEmpty()) { //Check for items
                if (!player.isCreative() && needItems && !pos.state.isAir() && !AE2PartIntegration.isCableBus(pos.state)) {
                    List<ItemStack> neededItems = GadgetUtils.getDropsForBlockState((ServerLevel) level, blockPos.offset(lookingAt), pos.state, player);
                    if (!removeStacksFromInventory(player, neededItems, true, boundPos, direction, gridAccess))
                        continue; //Continue to the next position
                }
            } else { //Check For Fluids
                FluidState fluidState = pos.state.getFluidState();
                if (!fluidState.isEmpty() && fluidState.isSource()) { //This should always be true since we only copy sources
                    Fluid fluid = fluidState.getType();
                    FluidStack fluidStack = new FluidStack(fluid, 1000); //Sources are always 1000, right?
                    if (!player.isCreative() && needItems) { //Check if player has needed items before using energy -- a real check happens again in ServerTicks
                        if (!removeFluidStacksFromInventory(player, fluidStack, true, boundPos, direction, gridAccess))
                            continue; //Continue to the next position
                    }
                }
            }
            long cost = calculateEnergyCost(gadget, level, player, blockPos.offset(lookingAt), pos.state);
            if (!player.isCreative() && !hasEnoughEnergy(gadget, cost)) {
                player.displayClientMessage(Component.translatable("buildinggadgets2.messages.outofpower"), true);
                break; //Break out if we're out of power
            }
            if (!player.isCreative()) {
                useEnergy(gadget, cost);
            }
            ServerTickHandler.addToMap(buildUUID, new StatePos(fakeRenderingWorld.getBlockStateWithoutReal(pos.pos), pos.pos), level, GadgetNBT.getRenderTypeByte(gadget), player, needItems, returnItems, gadget, ServerBuildList.BuildType.EXCHANGE, true, lookingAt);
        }
        return buildUUID;
    }

    public static ArrayList<StatePos> buildWithTileData(Level level, Player player, ArrayList<StatePos> blockPosList, BlockPos lookingAt, ArrayList<TagPos> teData, ItemStack gadget) {
        ArrayList<StatePos> actuallyBuiltList = new ArrayList<>();
        if (teData == null) return actuallyBuiltList;
        UUID buildUUID;
        boolean replace = GadgetNBT.getPasteReplace(gadget);
        if (!replace)
            buildUUID = BuildingUtils.build(level, player, blockPosList, lookingAt, gadget, false);
        else
            buildUUID = BuildingUtils.exchange(level, player, blockPosList, lookingAt, gadget, false, false);

        ServerTickHandler.addTEData(buildUUID, teData);
        BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(level.getServer()).overworld());
        if (!bg2Data.containsUndoList(GadgetNBT.getUUID(gadget))) //Only if theres not already an undo list for this gadget, otherwise it'll clear it (Duh dire)
            GadgetUtils.addToUndoList(level, gadget, new ArrayList<>(), GadgetNBT.getUUID(gadget)); //For cut gadget, undo list will be a tracker of whats been built so far! Only 1 per gadget, so use gadgetUUID
        return actuallyBuiltList;
    }

    public static UUID removeTickHandler(Level level, Player player, List<BlockPos> blockPosList, boolean giveItem, boolean dropContents, ItemStack gadget) {
        UUID buildUUID = UUID.randomUUID();
        for (BlockPos pos : blockPosList) {
            if (!EventHelpers.canBreak(level, player, pos)) continue; //Chunk Protection like spawn and FTB Utils
            BlockState oldState = level.getBlockState(pos);
            if (oldState.isAir() || !GadgetUtils.isValidBlockState(oldState, level, pos)) continue;
            long cost = calculateEnergyCost(gadget, level, player, pos, oldState);
            if (!player.isCreative() && !hasEnoughEnergy(gadget, cost)) {
                player.displayClientMessage(Component.translatable("buildinggadgets2.messages.outofpower"), true);
                break; //Break out if we're out of power
            }
            if (!player.isCreative())
                useEnergy(gadget, cost);
            ServerTickHandler.addToMap(buildUUID, new StatePos(Blocks.AIR.defaultBlockState(), pos), level, GadgetNBT.getRenderTypeByte(gadget), player, false, giveItem, gadget, ServerBuildList.BuildType.DESTROY, dropContents, BlockPos.ZERO);
        }
        return buildUUID;
    }
}

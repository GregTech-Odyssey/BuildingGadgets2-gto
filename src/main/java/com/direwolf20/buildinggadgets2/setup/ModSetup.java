package com.direwolf20.buildinggadgets2.setup;

import com.direwolf20.buildinggadgets2.BuildingGadgets2;
import com.direwolf20.buildinggadgets2.api.gadgets.GadgetTier;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.network.PacketHandler;
import com.direwolf20.buildinggadgets2.integration.AE2Methods;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.item.IElectricItem;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModSetup {
    public static void init(final FMLCommonSetupEvent event) {
        PacketHandler.register();
        MinecraftForge.EVENT_BUS.addListener(ServerTickHandler::handleTickEndEvent);
        MinecraftForge.EVENT_BUS.addListener(ServerTickHandler::onServerStopped);
        AE2Methods.registerItems();
    }

    public static final String TAB_NAME = "buildinggadgets2";
    public static DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BuildingGadgets2.MODID);
    public static RegistryObject<CreativeModeTab> TAB_BUILDINGGADGETS2 = TABS.register(TAB_NAME, () -> CreativeModeTab.builder()
            .title(Component.literal("Building Gadgets 2 GTO Edition"))
            .icon(() -> new ItemStack(Registration.Matter_Manipulator.get()))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .displayItems((featureFlags, output) -> {
                Registration.ITEMS.getEntries().forEach(e -> {
                    Item item = e.get();
                    if (item instanceof BaseGadget) {
                        for (GadgetTier tier : GadgetTier.values()) {
                            ItemStack empty = new ItemStack(item);
                            GadgetTier.set(empty, tier);
                            output.accept(empty);

                            ItemStack charged = empty.copy();
                            IElectricItem electricItem = GTCapabilityHelper.getElectricItem(charged);
                            if (electricItem != null) {
                                electricItem.charge(electricItem.getMaxCharge(), Integer.MAX_VALUE, true, false);
                                output.accept(charged);
                            }
                        }
                    } else {
                        output.accept(item);
                    }
                });
            })
            .build());
}

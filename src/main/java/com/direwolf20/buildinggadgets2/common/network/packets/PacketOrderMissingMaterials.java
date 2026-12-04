package com.direwolf20.buildinggadgets2.common.network.packets;

import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.items.MatterManipulatorItem;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.integration.AE2Methods;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.datatypes.TagPos;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

public class PacketOrderMissingMaterials {

    public PacketOrderMissingMaterials() {}

    public static PacketOrderMissingMaterials decode(FriendlyByteBuf buffer) {
        return new PacketOrderMissingMaterials();
    }

    public static void encode(PacketOrderMissingMaterials message, FriendlyByteBuf buffer) {}

    public static void handle(PacketOrderMissingMaterials message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer sender = context.get().getSender();
            if (sender == null) return;
            ItemStack gadget = BaseGadget.getGadget(sender);
            if (!(gadget.getItem() instanceof MatterManipulatorItem) || !MatterManipulatorItem.isCopyPaste(gadget)) return;
            UUID uuid = GadgetNBT.getUUID(gadget);
            BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(sender.level().getServer()).overworld());
            ArrayList<StatePos> buildList = bg2Data.getCopyPasteList(uuid, false);
            if (buildList == null || buildList.isEmpty()) return;
            ArrayList<TagPos> teMap = bg2Data.peekTEMap(uuid);
            AE2Methods.orderMissingMaterials(sender, gadget, buildList, teMap);
        });
        context.get().setPacketHandled(true);
    }
}

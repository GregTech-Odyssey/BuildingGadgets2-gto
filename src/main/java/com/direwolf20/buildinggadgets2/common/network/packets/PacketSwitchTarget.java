package com.direwolf20.buildinggadgets2.common.network.packets;

import com.direwolf20.buildinggadgets2.api.gadgets.GadgetTarget;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.items.MatterManipulatorItem;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PacketSwitchTarget {
    private static final GadgetTarget[] TARGETS = GadgetTarget.values();
    private final int targetOrdinal;

    public PacketSwitchTarget(GadgetTarget target) {
        this.targetOrdinal = target.ordinal();
    }

    private PacketSwitchTarget(int targetOrdinal) {
        this.targetOrdinal = targetOrdinal;
    }

    public static PacketSwitchTarget decode(FriendlyByteBuf buf) {
        return new PacketSwitchTarget(buf.readVarInt());
    }

    public static void encode(PacketSwitchTarget msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.targetOrdinal);
    }

    public static void handle(PacketSwitchTarget msg, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer sender = context.get().getSender();
            if (sender == null || msg.targetOrdinal < 0 || msg.targetOrdinal >= TARGETS.length) return;
            ItemStack gadget = BaseGadget.getGadget(sender);
            if (!(gadget.getItem() instanceof MatterManipulatorItem)) return;
            GadgetTarget target = TARGETS[msg.targetOrdinal];
            if (!MatterManipulatorItem.isTargetUnlocked(gadget, target, sender.isCreative())) return;
            MatterManipulatorItem.setActiveTarget(gadget, target);
        });
        context.get().setPacketHandled(true);
    }
}

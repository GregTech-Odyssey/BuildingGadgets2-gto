package com.direwolf20.buildinggadgets2.common.network.packets;

import com.direwolf20.buildinggadgets2.common.containers.TemplateManagerContainer;
import com.direwolf20.buildinggadgets2.util.datatypes.PasteData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class PacketSendCopyDataToServer {
    private CompoundTag tag;

    public PacketSendCopyDataToServer(CompoundTag tag) {
        this.tag = tag;
    }

    public static PacketSendCopyDataToServer decode(FriendlyByteBuf buf) {
        return new PacketSendCopyDataToServer(PasteData.readTemplate(buf));
    }

    public static void encode(PacketSendCopyDataToServer message, FriendlyByteBuf buf) {
        buf.writeNbt(message.tag);
    }

    public static void handle(PacketSendCopyDataToServer message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer sender = context.get().getSender();
            if (sender != null && sender.containerMenu instanceof TemplateManagerContainer container) {
                PacketSendPasteBatches.importTemplate(sender, container, message.tag, UUID.randomUUID());
            }
        });

        context.get().setPacketHandled(true);
    }
}

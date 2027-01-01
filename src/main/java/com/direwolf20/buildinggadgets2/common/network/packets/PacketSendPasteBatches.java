package com.direwolf20.buildinggadgets2.common.network.packets;

import com.direwolf20.buildinggadgets2.common.containers.TemplateManagerContainer;
import com.direwolf20.buildinggadgets2.common.network.PacketHandler;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.datatypes.PasteData;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

public record PacketSendPasteBatches(UUID copyUUID, int numberOfPackets, int position, byte[] data) {
    public static PacketSendPasteBatches decode(FriendlyByteBuf buf) {
        UUID copyUUID = buf.readUUID(); // Decode UUID
        int numberOfPackets = buf.readInt(); // Decode int
        int position = buf.readInt(); // Decode position
        // 网络缓冲区由 Forge 持有，排队到服务端线程时只携带独立字节数组。
        byte[] data = new byte[buf.readableBytes()];
        buf.readBytes(data);
        return new PacketSendPasteBatches(copyUUID, numberOfPackets, position, data);
    }

    public static void encode(PacketSendPasteBatches message, FriendlyByteBuf buf) {
        buf.writeUUID(message.copyUUID); // Write UUID to buffer
        buf.writeInt(message.numberOfPackets); // Write int to buffer
        buf.writeInt(message.position); // Write position to buffer
        buf.writeBytes(message.data);  // Write data to buffer
    }

    public static void handle(PacketSendPasteBatches message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer sender = context.get().getSender();
            if (sender == null) {
                return;
            }

            if (!(sender.containerMenu instanceof TemplateManagerContainer container)) return;
            CompoundTag assembledTag = container.acceptPasteChunk(message);
            if (assembledTag != null) importTemplate(sender, container, assembledTag, message.copyUUID);
        });

        context.get().setPacketHandled(true);
    }

    static void importTemplate(ServerPlayer sender, TemplateManagerContainer container, CompoundTag assembledTag, UUID copyUUID) {
        ItemStack templateStack = container.getSlot(1).getItem();
        if (templateStack.isEmpty()) return;
        if (!PasteData.isValidTemplate(assembledTag)) {
            sender.displayClientMessage(Component.translatable("buildinggadgets2.screen.invalidjson"), true);
            return;
        }
        ArrayList<StatePos> buildList = BG2Data.statePosListFromNBTMapArray(assembledTag);
        if (buildList.isEmpty()) return;

        if (templateStack.is(Items.PAPER)) {
            container.setItem(1, container.getStateId(), new ItemStack(Registration.Template.get()));
            templateStack = container.getSlot(1).getItem();
        }

        BG2Data bg2Data = BG2Data.get(Objects.requireNonNull(sender.level().getServer()).overworld());
        UUID templateUUID = GadgetNBT.getUUID(templateStack);
        bg2Data.addToCopyPaste(templateUUID, buildList);
        bg2Data.getTEMap(templateUUID);
        GadgetNBT.setCopyUUID(templateStack, copyUUID);

        //Update the client - Yes - even though this came from the client!! This is to make sure the server sanity checked the blocks list
        CompoundTag tag = bg2Data.getCopyPasteListAsNBTMap(templateUUID, false);
        PacketHandler.sendTo(new PacketSendCopyData(templateUUID, copyUUID, tag), sender);
    }
}

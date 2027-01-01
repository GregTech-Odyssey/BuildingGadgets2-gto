package com.direwolf20.buildinggadgets2.util.datatypes;

import com.direwolf20.buildinggadgets2.common.network.PacketHandler;
import com.direwolf20.buildinggadgets2.common.network.packets.PacketSendPasteBatches;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.UUID;

public final class PasteData {
    private static final int CHUNK_SIZE = 30_000;
    private static final int MAX_CHUNKS = Math.ceilDiv(FriendlyByteBuf.DEFAULT_NBT_QUOTA, CHUNK_SIZE);
    private static final int TIMEOUT_TICKS = 20 * 60;

    private UUID copyUUID;
    private ItemStack target;
    private byte[][] chunks;
    private int received;
    private long expiresAt;

    public boolean isPending() {
        return chunks != null;
    }

    public void clear() {
        copyUUID = null;
        target = null;
        chunks = null;
        received = 0;
    }

    public void expire(ItemStack current, long now) {
        if (chunks != null && (current != target || current.isEmpty() || now >= expiresAt)) clear();
    }

    @Nullable
    public CompoundTag accept(PacketSendPasteBatches packet, ItemStack current, long now) {
        expire(current, now);
        int count = packet.numberOfPackets();
        int index = packet.position();
        int size = packet.data().length;
        if (current.isEmpty() || count < 1 || count > MAX_CHUNKS || index < 0 || index >= count ||
                size == 0 || size > CHUNK_SIZE || index * CHUNK_SIZE + size > FriendlyByteBuf.DEFAULT_NBT_QUOTA) {
            clear();
            return null;
        }

        // 发送端从第 0 片开始。关闭、超时或被新导入替换后，迟到的后续分片不能重开传输。
        if (!packet.copyUUID().equals(copyUUID)) {
            if (index != 0) return null;
            copyUUID = packet.copyUUID();
            target = current;
            chunks = new byte[count][];
            received = 0;
        } else if (count != chunks.length) {
            clear();
            return null;
        }

        if (chunks[index] != null) return null;
        chunks[index] = packet.data();
        expiresAt = now + TIMEOUT_TICKS;
        if (++received < count) return null;

        var complete = chunks;
        clear();
        var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(count, complete));
        try {
            return readTemplate(buffer);
        } finally {
            buffer.release();
        }
    }

    public static CompoundTag readTemplate(FriendlyByteBuf buffer) {
        // 空标签表示已收齐但无法导入，和等待后续分片的 null 区分。
        try {
            CompoundTag tag = buffer.readNbt();
            return tag == null ? new CompoundTag() : tag;
        } catch (RuntimeException invalidNbt) {
            // Forge 按解码后的内存占用计量，编码长度合规的模板也可能超限。
            return new CompoundTag();
        }
    }

    public static boolean isValidTemplate(CompoundTag tag) {
        if (!hasCoordinates(tag.getCompound("startpos")) || !hasCoordinates(tag.getCompound("endpos"))) return false;
        BlockPos start = NbtUtils.readBlockPos(tag.getCompound("startpos"));
        BlockPos end = NbtUtils.readBlockPos(tag.getCompound("endpos"));
        int[] states = tag.getIntArray("statelist");
        long width = Math.abs((long) start.getX() - end.getX()) + 1;
        long height = Math.abs((long) start.getY() - end.getY()) + 1;
        long depth = Math.abs((long) start.getZ() - end.getZ()) + 1;
        if (width > states.length || width * height > states.length || width * height * depth != states.length) return false;
        var palette = tag.getList("blockstatemap", Tag.TAG_COMPOUND);
        int paletteSize = palette.size();
        for (int i = 0; i < paletteSize; i++) {
            if (palette.getCompound(i).getString("Name").isEmpty()) return false;
        }
        for (int state : states) {
            if (state < 0 || state >= paletteSize) return false;
        }
        return true;
    }

    private static boolean hasCoordinates(CompoundTag pos) {
        return pos.contains("X", Tag.TAG_INT) && pos.contains("Y", Tag.TAG_INT) && pos.contains("Z", Tag.TAG_INT);
    }

    public static boolean sendCompoundTag(CompoundTag tag) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeNbt(tag);
            if (buffer.readableBytes() > FriendlyByteBuf.DEFAULT_NBT_QUOTA) return false;
            int count = Math.ceilDiv(buffer.readableBytes(), CHUNK_SIZE);
            var copyUUID = UUID.randomUUID();
            for (int i = 0; i < count; i++) {
                byte[] chunk = new byte[Math.min(buffer.readableBytes(), CHUNK_SIZE)];
                buffer.readBytes(chunk);
                PacketHandler.sendToServer(new PacketSendPasteBatches(copyUUID, count, i, chunk));
            }
            return true;
        } finally {
            buffer.release();
        }
    }
}

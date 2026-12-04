package com.direwolf20.buildinggadgets2.common.events;

import com.direwolf20.buildinggadgets2.util.DimBlockPos;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.datatypes.TagPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.UUID;

public class ServerBuildList {
    public enum BuildType {
        BUILD,
        EXCHANGE,
        DESTROY,
        UNDO_DESTROY,
        CUT
    }

    public Level level;
    public ArrayDeque<StatePos> statePosList;
    public ArrayList<TagPos> teData;
    private final Long2ObjectOpenHashMap<CompoundTag> teDataByPos = new Long2ObjectOpenHashMap<>();
    private final Long2IntOpenHashMap teDataIndexByPos = new Long2IntOpenHashMap();
    public boolean isCopyConfig;
    public byte renderType;
    public UUID playerUUID;
    public int originalSize;
    public ArrayList<StatePos> actuallyBuildList = new ArrayList<>();
    public boolean needItems;
    public boolean returnItems;
    public ItemStack gadget;
    public UUID buildUUID;
    public BuildType buildType;
    public boolean dropContents;
    public ArrayList<BlockPos> retryList = new ArrayList<>();
    public BlockPos cutStart = BlockPos.ZERO;
    public BlockPos lookingAt = BlockPos.ZERO;
    public DimBlockPos boundPos;
    public int direction;

    public ServerBuildList(Level level, ArrayList<StatePos> statePosList, byte renderType, UUID playerUUID, boolean needItems, boolean returnItems, UUID buildUUID, ItemStack gadget, BuildType buildType, boolean dropContents, BlockPos lookingAt, DimBlockPos boundPos, int direction) {
        this.level = level;
        this.statePosList = new ArrayDeque<>(statePosList);
        this.renderType = renderType;
        this.playerUUID = playerUUID;
        this.originalSize = statePosList.size();
        this.needItems = needItems;
        this.buildUUID = buildUUID;
        this.returnItems = returnItems;
        this.gadget = gadget.copy();
        this.buildType = buildType;
        this.dropContents = dropContents;
        this.lookingAt = lookingAt;
        this.boundPos = boundPos;
        this.direction = direction;
        this.teDataIndexByPos.defaultReturnValue(-1);
    }

    public void addToBuiltList(StatePos statePos) {
        this.actuallyBuildList.add(statePos);
    }

    public void updateActuallyBuiltList(StatePos statePos) {
        for (StatePos entry : actuallyBuildList) {
            if (entry.pos.equals(statePos.pos)) {
                entry.state = statePos.state;
                break;
            }
        }
    }

    public void setTEData(ArrayList<TagPos> teData) {
        this.teData = teData;
        teDataByPos.clear();
        teDataIndexByPos.clear();
        for (int i = 0; i < teData.size(); i++) {
            TagPos data = teData.get(i);
            long pos = data.pos.asLong();
            if (!teDataIndexByPos.containsKey(pos)) {
                teDataByPos.put(pos, data.tag);
                teDataIndexByPos.put(pos, i);
            }
        }
    }

    public void addTEData(TagPos data) {
        if (teData == null) {
            teData = new ArrayList<>();
        }
        long pos = data.pos.asLong();
        if (!teDataIndexByPos.containsKey(pos)) {
            teDataIndexByPos.put(pos, teData.size());
            teDataByPos.put(pos, data.tag);
        }
        teData.add(data);
    }

    @Nullable
    public CompoundTag getTagForPos(BlockPos pos) {
        if (teData == null) return null;
        long key = BlockPos.asLong(
                pos.getX() - lookingAt.getX(),
                pos.getY() - lookingAt.getY(),
                pos.getZ() - lookingAt.getZ());
        int index = teDataIndexByPos.remove(key);
        if (index == -1) return null;
        CompoundTag tag = teDataByPos.remove(key);
        int lastIndex = teData.size() - 1;
        if (index != lastIndex) {
            TagPos last = teData.get(lastIndex);
            teData.set(index, last);
            long lastPos = last.pos.asLong();
            int mappedIndex = teDataIndexByPos.get(lastPos);
            if (mappedIndex == -1 || mappedIndex == lastIndex) {
                teDataIndexByPos.put(lastPos, index);
                teDataByPos.put(lastPos, last.tag);
            }
        }
        teData.remove(lastIndex);
        return tag;
    }

    public Direction getDirection() {
        if (direction == -1) return null;
        return Direction.values()[direction];
    }
}

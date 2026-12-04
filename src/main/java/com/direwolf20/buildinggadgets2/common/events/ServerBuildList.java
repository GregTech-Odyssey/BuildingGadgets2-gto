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
    private Long2IntOpenHashMap teDataIndexByPos;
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
        teDataIndexByPos = new Long2IntOpenHashMap(teData.size());
        teDataIndexByPos.defaultReturnValue(-1);
        for (int i = 0; i < teData.size(); i++) {
            long pos = teData.get(i).pos.asLong();
            if (!teDataIndexByPos.containsKey(pos)) {
                teDataIndexByPos.put(pos, i);
            }
        }
    }

    public void addTEData(TagPos data) {
        if (teData == null) {
            teData = new ArrayList<>();
        }
        if (teDataIndexByPos == null) {
            teDataIndexByPos = new Long2IntOpenHashMap();
            teDataIndexByPos.defaultReturnValue(-1);
        }
        long pos = data.pos.asLong();
        if (!teDataIndexByPos.containsKey(pos)) {
            teDataIndexByPos.put(pos, teData.size());
        }
        teData.add(data);
    }

    @Nullable
    public CompoundTag getTagForPos(BlockPos pos) {
        if (teData == null || teDataIndexByPos == null) return null;
        long key = BlockPos.asLong(
                pos.getX() - lookingAt.getX(),
                pos.getY() - lookingAt.getY(),
                pos.getZ() - lookingAt.getZ());
        int index = teDataIndexByPos.remove(key);
        if (index == -1) return null;
        CompoundTag tag = teData.get(index).tag;
        int lastIndex = teData.size() - 1;
        if (index != lastIndex) {
            TagPos last = teData.get(lastIndex);
            teData.set(index, last);
            long lastPos = last.pos.asLong();
            int mappedIndex = teDataIndexByPos.get(lastPos);
            if (mappedIndex == -1 || mappedIndex == lastIndex) {
                teDataIndexByPos.put(lastPos, index);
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

package com.direwolf20.buildinggadgets2.common.worlddata;

import com.direwolf20.buildinggadgets2.common.network.PacketHandler;
import com.direwolf20.buildinggadgets2.common.network.packets.PacketRequestCopyData;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;

public class BG2DataClient {
    private static final int MAX_PREVIEWS = 8;
    private static final int MIN_ACTIVE_PREVIEWS = 2;
    // 工具和模板管理器可同时预览，普通复制、剪切各最多 100,000 格。
    private static final int MAX_CACHED_POSITIONS = 200_000;
    private static final LinkedHashMap<UUID, Preview> previews = new LinkedHashMap<>(16, 0.75f, true);
    private static int cachedPositions;

    private record Preview(UUID copyUUID, ArrayList<StatePos> positions) {}

    public static boolean awaitingUpdate = false;
    public static int updateTimer = 0;

    public static void updateLookupFromNBT(UUID gadgetUUID, UUID copyUUID, ArrayList<StatePos> list) {
        var previous = previews.put(gadgetUUID, new Preview(copyUUID, list));
        cachedPositions += list.size() - (previous == null ? 0 : previous.positions.size());
        // 外部模板可能超过普通复制上限，保留最近两份，避免两个预览逐帧互相淘汰。
        while (previews.size() > MAX_PREVIEWS || (previews.size() > MIN_ACTIVE_PREVIEWS && cachedPositions > MAX_CACHED_POSITIONS)) {
            cachedPositions -= previews.pollFirstEntry().getValue().positions.size();
        }
        updateTimer = 0;
        awaitingUpdate = false;
    }

    public static void clear() {
        previews.clear();
        cachedPositions = 0;
        updateTimer = 0;
        awaitingUpdate = false;
    }

    public static boolean isClientUpToDate(ItemStack gadget) {
        UUID gadgetUUID = GadgetNBT.getUUID(gadget);
        if (!GadgetNBT.hasCopyUUID(gadget))
            return false; //If the gadget hasn't copied anything yet, lets just bail out now!
        UUID copyUUID = GadgetNBT.getCopyUUID(gadget); //Get the unique identifier of the copy from the gadget
        UUID copyPasteUUIDCache = getCopyUUID(gadgetUUID);
        if (copyPasteUUIDCache != null && copyPasteUUIDCache.equals(copyUUID)) //If the Cache'd UUID of the copy/paste matches whats on the item, we don't need to rebuild the render
            return true; //No need to rebuild cache because its up to date!
        //This classes data is not up to date - request it from server
        if (awaitingUpdate && updateTimer < 100) { //If we already requested an update from the server, don't try again for a few seconds
            updateTimer++;
            return false; //Since we're still awaiting an update, we're not good yet!
        }
        //Actually request the update from the server
        PacketHandler.sendToServer(new PacketRequestCopyData(gadgetUUID, copyUUID));
        awaitingUpdate = true;
        updateTimer = 0;
        return false;
    }


    public static ArrayList<StatePos> getLookupFromUUID(UUID gadgetUUID) {
        var preview = previews.get(gadgetUUID);
        return preview == null ? null : preview.positions;
    }

    public static UUID getCopyUUID(UUID gadgetUUID) {
        var preview = previews.get(gadgetUUID);
        return preview == null ? null : preview.copyUUID;
    }
}

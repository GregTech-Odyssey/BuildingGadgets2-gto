package com.direwolf20.buildinggadgets2.util.modes;

import com.direwolf20.buildinggadgets2.BuildingGadgets2;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;

/**
 * Straight-line placement mode tailored for GregTech cables and pipes:
 * extends outward from the clicked face up to tool range and auto-connects consecutive GT pipes/cables.
 */
public class CableLine extends BaseMode {

    public CableLine() {
        super(false);
    }

    @Override
    public ResourceLocation getId() {
        return new ResourceLocation(BuildingGadgets2.MODID, "cable_line");
    }

    @Override
    public ResourceLocation icon() {
        return new ResourceLocation(BuildingGadgets2.MODID, "textures/gui/mode/horizontal_row.png");
    }

    @Override
    public ArrayList<StatePos> collectWorld(Direction hitSide, Player player, BlockPos start, BlockState state) {
        ItemStack gadget = BaseGadget.getGadget(player);
        ArrayList<StatePos> coordinates = new ArrayList<>();
        int range = GadgetNBT.getToolRange(gadget);
        BlockPos origin = start.relative(hitSide);

        for (int i = 0; i < range; i++) {
            BlockPos target = origin.relative(hitSide, i);
            if (isPosValid(player.level(), player, target, state)) {
                coordinates.add(new StatePos(state, target.subtract(start)));
            }
        }
        return coordinates;
    }
}

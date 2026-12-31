package br.ara.incursion.content;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Coloca os quatro blocos (2x2) da plataforma de uma vez. */
public class ItemPlatform extends Item {
    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing facing, float hitX, float hitY, float hitZ) {
        BlockPos origin = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.offset(facing);
        for (int part = 0; part < 4; part++) {
            BlockPos p = origin.add(part & 1, 0, part >> 1);
            if (!world.getBlockState(p).getBlock().isReplaceable(world, p)
                    || !player.canPlayerEdit(p, facing, player.getHeldItem(hand))) {
                return EnumActionResult.FAIL;
            }
        }
        if (!world.isRemote) {
            IBlockState state = ModContent.PLATFORM_BLOCK.getDefaultState();
            for (int part = 0; part < 4; part++) {
                // a entrada de redstone fica virada para quem colocou
                world.setBlockState(origin.add(part & 1, 0, part >> 1), state.withProperty(BlockPlatform.PART, part)
                        .withProperty(BlockPlatform.FACING, player.getHorizontalFacing().getOpposite()), 2);
            }
            player.getHeldItem(hand).shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }
}

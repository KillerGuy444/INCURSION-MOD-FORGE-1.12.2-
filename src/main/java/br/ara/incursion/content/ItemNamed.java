package br.ara.incursion.content;

import net.minecraft.block.Block;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;

/** Item com nome e descrição fixos; também serve para colocar a plataforma. */
public class ItemNamed extends Item {
    private final String title;
    private final String tip;
    private Block block;

    ItemNamed(String id, String title, String tip) {
        this.title = title;
        this.tip = tip;
        setRegistryName("incursion", id);
        setCreativeTab(CreativeTabs.REDSTONE);
    }

    Item places(Block placed) {
        this.block = placed;
        return this;
    }

    Item hidden() {
        setCreativeTab(null);
        return this;
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        return title;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        if (!tip.isEmpty()) {
            lines.add(tip);
        }
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing side, float hitX, float hitY, float hitZ) {
        if (block == null) {
            return EnumActionResult.PASS;
        }
        BlockPos base = pos.offset(side);
        ItemStack stack = player.getHeldItem(hand);
        if (!player.canPlayerEdit(base, side, stack) || !BlockPlatform.place(world, base)) {
            return EnumActionResult.FAIL;
        }
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }
}

package br.ara.incursion.content;

import br.ara.incursion.server.MissileControl;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Random;

/** Plataforma 2x2. A peça 0 é a do canto noroeste. */
public class BlockPlatform extends Block {
    public enum Ammo implements IStringSerializable {
        NONE, NORMAL, ARGOS;

        @Override
        public String getName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final PropertyInteger PART = PropertyInteger.create("part", 0, 3);
    public static final PropertyEnum<Ammo> AMMO = PropertyEnum.create("ammo", Ammo.class);
    private static final int[][] OFFSET = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
    private static boolean removing;

    BlockPlatform() {
        super(Material.IRON);
        setRegistryName("incursion", "plataforma");
        setHardness(3F);
        setResistance(30F);
        setDefaultState(blockState.getBaseState().withProperty(PART, 0).withProperty(AMMO, Ammo.NONE));
    }

    private static BlockPos origin(BlockPos pos, IBlockState state) {
        int[] o = OFFSET[state.getValue(PART)];
        return pos.add(-o[0], 0, -o[1]);
    }

    static boolean place(World world, BlockPos base) {
        for (int[] o : OFFSET) {
            BlockPos p = base.add(o[0], 0, o[1]);
            if (!world.getBlockState(p).getBlock().isReplaceable(world, p)) {
                return false;
            }
        }
        if (!world.isRemote) {
            for (int i = 0; i < 4; i++) {
                world.setBlockState(base.add(OFFSET[i][0], 0, OFFSET[i][1]),
                        ModContent.PLATFORM.getDefaultState().withProperty(PART, i), 2);
            }
        }
        return true;
    }

    private static void setAmmo(World world, BlockPos origin, Ammo ammo) {
        for (int i = 0; i < 4; i++) {
            BlockPos p = origin.add(OFFSET[i][0], 0, OFFSET[i][1]);
            if (world.getBlockState(p).getBlock() == ModContent.PLATFORM) {
                world.setBlockState(p, ModContent.PLATFORM.getDefaultState().withProperty(PART, i)
                        .withProperty(AMMO, ammo), 2);
            }
        }
    }

    private void tryLaunch(World world, BlockPos origin) {
        IBlockState state = world.getBlockState(origin);
        if (world.isRemote || state.getBlock() != this || state.getValue(AMMO) == Ammo.NONE) {
            return;
        }
        for (int[] o : OFFSET) {
            if (world.isBlockPowered(origin.add(o[0], 0, o[1]))) {
                if (MissileControl.launch(world, origin, state.getValue(AMMO) == Ammo.ARGOS)) {
                    setAmmo(world, origin, Ammo.NONE);
                }
                return;
            }
        }
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getHeldItem(hand);
        Item item = held.getItem();
        if (item != ModContent.MISSILE && item != ModContent.ARGOS) {
            return false;
        }
        if (!world.isRemote) {
            BlockPos origin = origin(pos, state);
            if (world.getBlockState(origin).getValue(AMMO) != Ammo.NONE) {
                player.sendMessage(new TextComponentString("A plataforma já está carregada."));
                return true;
            }
            setAmmo(world, origin, item == ModContent.ARGOS ? Ammo.ARGOS : Ammo.NORMAL);
            if (!player.capabilities.isCreativeMode) {
                held.shrink(1);
            }
            tryLaunch(world, origin);
        }
        return true;
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        tryLaunch(world, origin(pos, state));
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!removing && !world.isRemote) {
            BlockPos origin = origin(pos, state);
            removing = true;
            spawnAsEntity(world, pos, new ItemStack(ModContent.PLATFORM_ITEM));
            if (state.getValue(AMMO) != Ammo.NONE) {
                spawnAsEntity(world, pos, new ItemStack(state.getValue(AMMO) == Ammo.ARGOS
                        ? ModContent.ARGOS : ModContent.MISSILE));
            }
            for (int[] o : OFFSET) {
                BlockPos p = origin.add(o[0], 0, o[1]);
                if (!p.equals(pos) && world.getBlockState(p).getBlock() == this) {
                    world.setBlockToAir(p);
                }
            }
            removing = false;
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(ModContent.PLATFORM_ITEM);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return new AxisAlignedBB(0, 0, 0, 1, 0.5, 1);
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, new IProperty[]{PART, AMMO});
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(PART) + state.getValue(AMMO).ordinal() * 4;
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(PART, meta & 3).withProperty(AMMO, Ammo.values()[Math.min(2, meta >> 2)]);
    }
}

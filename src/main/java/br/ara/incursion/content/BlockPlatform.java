package br.ara.incursion.content;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Random;

/** Plataforma 2x2. Energia e míssil ficam na parte 0; a redstone entra por um único lado. */
public class BlockPlatform extends Block {
    public static final PropertyInteger PART = PropertyInteger.create("part", 0, 3);
    public static final PropertyInteger LOADED = PropertyInteger.create("loaded", 0, 2);
    /** lado onde fica a entrada de redstone */
    public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    private static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 0.25, 1);

    BlockPlatform() {
        super(Material.IRON);
        setHardness(3F);
        setResistance(30F);
    }

    static BlockPos master(BlockPos pos, IBlockState state) {
        int part = state.getValue(PART);
        return pos.add(-(part & 1), 0, -(part >> 1));
    }

    /** Parte que tem a entrada, para cada lado. */
    static int portPart(EnumFacing side) {
        return side == EnumFacing.SOUTH ? 2 : side == EnumFacing.EAST ? 1 : 0;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return state.getValue(PART) == 0;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TilePlatform();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        TileEntity tile = world.getTileEntity(master(pos, state));
        if (!(tile instanceof TilePlatform)) {
            return false;
        }
        if (!world.isRemote && hand == EnumHand.MAIN_HAND) {
            TilePlatform platform = (TilePlatform) tile;
            ItemStack held = player.getHeldItem(hand);
            int kind = held.getItem() == ModContent.MISSILE ? 1 : held.getItem() == ModContent.MISSILE_ARA ? 2 : 0;
            if (kind != 0 && platform.load(kind)) {
                if (!player.isCreative()) {
                    held.shrink(1);
                }
                platform.tryLaunch();
            }
            player.sendStatusMessage(new TextComponentString(platform.describe()), true);
        }
        return true;
    }

    /** Deixa o pó de redstone se ligar à entrada. */
    @Override
    public boolean canConnectRedstone(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        EnumFacing port = state.getValue(FACING);
        return side == port.getOpposite() && state.getValue(PART) == portPart(port);
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity tile = state.getValue(PART) == 0 ? world.getTileEntity(pos) : null;
        return state.withProperty(LOADED, tile instanceof TilePlatform ? ((TilePlatform) tile).loaded() : 0);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity tile = state.getValue(PART) == 0 ? world.getTileEntity(pos) : null;
        if (tile instanceof TilePlatform && ((TilePlatform) tile).loaded() != 0) {
            spawnAsEntity(world, pos, new ItemStack(((TilePlatform) tile).loaded() == 2
                    ? ModContent.MISSILE_ARA : ModContent.MISSILE));
        }
        BlockPos base = master(pos, state);
        for (int part = 0; part < 4; part++) {
            BlockPos p = base.add(part & 1, 0, part >> 1);
            if (!p.equals(pos) && world.getBlockState(p).getBlock() == this) {
                world.setBlockToAir(p);
            }
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return ModContent.PLATFORM;
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos,
                                  EntityPlayer player) {
        return new ItemStack(ModContent.PLATFORM);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, PART, LOADED, FACING);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(PART) | state.getValue(FACING).getHorizontalIndex() << 2;
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(PART, meta & 3)
                .withProperty(FACING, EnumFacing.byHorizontalIndex(meta >> 2));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return BOX;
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
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }
}

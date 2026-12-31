package br.ara.incursion.content;

import br.ara.incursion.server.Defense;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Energia (0 a 10) e míssil guardado. Carrega 0,1 por segundo com redstone na entrada. */
public class TilePlatform extends TileEntity implements ITickable {
    /** em décimos, para não acumular erro */
    private int energy;
    private int loaded;
    private int ticks;

    public int loaded() {
        return loaded;
    }

    boolean load(int kind) {
        if (loaded != 0) {
            return false;
        }
        loaded = kind;
        changed();
        return true;
    }

    String describe() {
        String text = "Energia: " + energy / 10 + "," + energy % 10 + "/10";
        return loaded == 0 ? text : text + (energy >= 10 ? " - míssil pronto" : " - míssil aguardando energia");
    }

    private boolean powered() {
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockPlatform)) {
            return false;
        }
        EnumFacing side = state.getValue(BlockPlatform.FACING);
        int part = BlockPlatform.portPart(side);
        BlockPos port = pos.add(part & 1, 0, part >> 1);
        return world.getRedstonePower(port.offset(side), side) > 0;
    }

    @Override
    public void update() {
        if (world.isRemote) {
            return;
        }
        if (++ticks % 20 == 0 && energy < 100 && powered()) {
            energy++;
            markDirty();
        }
        if (ticks % 10 == 0) {
            tryLaunch();
        }
    }

    void tryLaunch() {
        if (loaded != 0 && energy >= 10 && Defense.launch(world, pos, loaded == 2)) {
            energy -= 10;
            loaded = 0;
            changed();
        }
    }

    private void changed() {
        markDirty();
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
    }

    @Override
    public boolean shouldRefresh(World w, BlockPos p, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        super.readFromNBT(nbt);
        energy = nbt.getInteger("energy");
        loaded = nbt.getInteger("loaded");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        super.writeToNBT(nbt);
        nbt.setInteger("energy", energy);
        nbt.setInteger("loaded", loaded);
        return nbt;
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity packet) {
        readFromNBT(packet.getNbtCompound());
        world.markBlockRangeForRenderUpdate(pos, pos);
    }
}

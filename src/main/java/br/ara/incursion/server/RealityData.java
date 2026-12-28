package br.ara.incursion.server;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import java.util.HashMap;
import java.util.Map;

/** Realidades criadas neste save. */
public class RealityData extends WorldSavedData {
    private static final String NAME = "incursion_realities";

    /** Quantas incursões já terminaram. */
    public int epoch;
    /** Dimensão onde a jornada atual acontece. */
    public int current;
    /** Dimensão criada para uma incursão ainda não concluída (0 = nenhuma). */
    public int prepared;
    private final Map<Integer, BlockPos> spawns = new HashMap<>();

    public RealityData(String name) {
        super(name);
    }

    public static RealityData get(MinecraftServer server) {
        MapStorage storage = server.getWorld(0).getMapStorage();
        RealityData data = (RealityData) storage.getOrLoadData(RealityData.class, NAME);
        if (data == null) {
            data = new RealityData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    public BlockPos getSpawn(int dimension) {
        return spawns.get(dimension);
    }

    public void setSpawn(int dimension, BlockPos pos) {
        spawns.put(dimension, pos);
        markDirty();
    }

    public Iterable<Integer> dimensions() {
        return spawns.keySet();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        epoch = nbt.getInteger("epoch");
        current = nbt.getInteger("current");
        prepared = nbt.getInteger("prepared");
        spawns.clear();
        NBTTagCompound list = nbt.getCompoundTag("spawns");
        for (String key : list.getKeySet()) {
            spawns.put(Integer.parseInt(key), BlockPos.fromLong(list.getLong(key)));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setInteger("epoch", epoch);
        nbt.setInteger("current", current);
        nbt.setInteger("prepared", prepared);
        NBTTagCompound list = new NBTTagCompound();
        for (Map.Entry<Integer, BlockPos> e : spawns.entrySet()) {
            list.setLong(String.valueOf(e.getKey()), e.getValue().toLong());
        }
        nbt.setTag("spawns", list);
        return nbt;
    }
}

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
    /** Código da realidade em que os jogadores estão ("" = a padrão). */
    public String currentCode = "";
    /** Dia em que a contagem automática começou e quantos dias ela dura (0 = não iniciada). */
    public long autoStartDay;
    /** true depois que os jogadores chegam ao Mundo Bélico. */
    public boolean warWorld;
    /** Mísseis que acertaram neste ciclo e se o mundo já foi salvo. */
    public int hits;
    public boolean saved;
    public int autoWaitDays;
    /** Ticks jogados neste ciclo, se o planeta já surgiu e qual é a realidade dele. */
    public long cycleTicks;
    public boolean appeared;
    public String invader = "";
    /** Último horário visto, para somar /time add e noites dormidas. */
    public long lastWorldTime;
    /** Ponto do chão que o planeta vai atingir. */
    public int anchorX, anchorY, anchorZ, anchorDim;
    public boolean anchored;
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
        currentCode = nbt.getString("currentCode");
        autoStartDay = nbt.getLong("autoStartDay");
        warWorld = nbt.getBoolean("warWorld");
        hits = nbt.getInteger("hits");
        saved = nbt.getBoolean("saved");
        autoWaitDays = nbt.getInteger("autoWaitDays");
        cycleTicks = nbt.getLong("cycleTicks");
        appeared = nbt.getBoolean("appeared");
        invader = nbt.getString("invader");
        lastWorldTime = nbt.getLong("lastWorldTime");
        anchorX = nbt.getInteger("anchorX");
        anchorY = nbt.getInteger("anchorY");
        anchorZ = nbt.getInteger("anchorZ");
        anchorDim = nbt.getInteger("anchorDim");
        anchored = nbt.getBoolean("anchored");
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
        nbt.setString("currentCode", currentCode);
        nbt.setLong("autoStartDay", autoStartDay);
        nbt.setBoolean("warWorld", warWorld);
        nbt.setInteger("hits", hits);
        nbt.setBoolean("saved", saved);
        nbt.setInteger("autoWaitDays", autoWaitDays);
        nbt.setLong("cycleTicks", cycleTicks);
        nbt.setBoolean("appeared", appeared);
        nbt.setString("invader", invader);
        nbt.setLong("lastWorldTime", lastWorldTime);
        nbt.setInteger("anchorX", anchorX);
        nbt.setInteger("anchorY", anchorY);
        nbt.setInteger("anchorZ", anchorZ);
        nbt.setInteger("anchorDim", anchorDim);
        nbt.setBoolean("anchored", anchored);
        NBTTagCompound list = new NBTTagCompound();
        for (Map.Entry<Integer, BlockPos> e : spawns.entrySet()) {
            list.setLong(String.valueOf(e.getKey()), e.getValue().toLong());
        }
        nbt.setTag("spawns", list);
        return nbt;
    }
}

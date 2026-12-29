package br.ara.incursion.world;

import br.ara.incursion.server.RealityData;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.WorldInfo;

/** Mundo de superfície completo, com semente própria para cada realidade. */
public class RealityWorldProvider extends WorldProvider {
    @Override
    public DimensionType getDimensionType() {
        return ModDimensions.TYPE;
    }

    @Override
    public long getSeed() {
        long x = world.getWorldInfo().getSeed() + getDimension() * 0x9E3779B97F4A7C15L;
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        return x ^ (x >>> 31);
    }

    @Override
    protected void init() {
        this.hasSkyLight = true;
        NBTTagCompound info = world.getWorldInfo().cloneNBTCompound(null);
        info.setLong("RandomSeed", getSeed());
        info.setString("generatorName", "default");
        info.setInteger("generatorVersion", 1);
        info.setString("generatorOptions", "");
        this.biomeProvider = new BiomeProvider(new WorldInfo(info));
    }

    @Override
    public IChunkGenerator createChunkGenerator() {
        return new ChunkGeneratorOverworld(world, getSeed(), world.getWorldInfo().isMapFeaturesEnabled(), "");
    }

    @Override
    public boolean canRespawnHere() {
        return true;
    }

    @Override
    public int getRespawnDimension(EntityPlayerMP player) {
        return getDimension();
    }

    @Override
    public BlockPos getSpawnPoint() {
        BlockPos stored = stored();
        return stored != null ? stored : super.getSpawnPoint();
    }

    @Override
    public BlockPos getRandomizedSpawnPoint() {
        BlockPos stored = stored();
        return stored != null ? stored : super.getRandomizedSpawnPoint();
    }

    private BlockPos stored() {
        if (world.isRemote || world.getMinecraftServer() == null) {
            return null;
        }
        return RealityData.get(world.getMinecraftServer()).getSpawn(getDimension());
    }
}

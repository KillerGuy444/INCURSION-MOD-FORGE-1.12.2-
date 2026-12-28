package br.ara.incursion.server;

import br.ara.incursion.config.IncursionConfig;
import br.ara.incursion.network.Network;
import br.ara.incursion.network.PacketRegisterDimension;
import br.ara.incursion.world.ModDimensions;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ITeleporter;

import java.util.Random;

/** Cria a nova realidade e leva os jogadores até ela sem morte nem respawn. */
public final class RealityTransfer {
    public static final String EPOCH_TAG = "IncursionEpoch";

    private RealityTransfer() {}

    /** Cria (ou reaproveita) a próxima dimensão e calcula o ponto de chegada. */
    public static int prepare(MinecraftServer server) {
        RealityData data = RealityData.get(server);
        if (data.prepared != 0) {
            return data.prepared;
        }
        int id = IncursionConfig.get().firstDimensionId;
        while (DimensionManager.isDimensionRegistered(id)) {
            id++;
        }
        ModDimensions.register(id);
        WorldServer world = server.getWorld(id);
        data.setSpawn(id, findSpawn(world));
        data.prepared = id;
        data.markDirty();
        return id;
    }

    private static BlockPos findSpawn(WorldServer world) {
        Random random = new Random(world.getSeed());
        BlockPos pos = new BlockPos(0, 80, 0);
        for (int attempt = 0; attempt < 24; attempt++) {
            BlockPos column = new BlockPos(random.nextInt(1024) - 512, 0, random.nextInt(1024) - 512);
            world.getChunk(column);
            pos = world.getTopSolidOrLiquidBlock(column);
            if (pos.getY() > 60 && !world.getBlockState(pos).getMaterial().isLiquid()) {
                return pos;
            }
        }
        // Só oceano: cria uma pequena plataforma segura na superfície.
        BlockPos platform = new BlockPos(pos.getX(), world.getSeaLevel(), pos.getZ());
        for (BlockPos p : BlockPos.getAllInBox(platform.add(-3, 0, -3), platform.add(3, 0, 3))) {
            world.setBlockState(p, Blocks.GRASS.getDefaultState());
            world.setBlockToAir(p.up());
            world.setBlockToAir(p.up(2));
        }
        return platform.up();
    }

    public static void wipe(EntityPlayerMP player) {
        if (player.isPlayerSleeping()) {
            player.wakeUpPlayer(true, true, false);
        }
        player.dismountRidingEntity();
        player.removePassengers();
        player.closeScreen();
        player.inventory.setItemStack(net.minecraft.item.ItemStack.EMPTY);
        player.inventory.clear(); // inclui armadura e mão secundária
        player.inventoryContainer.detectAndSendChanges();
        if (IncursionConfig.get().wipeEnderChest) {
            player.getInventoryEnderChest().clear();
        }
        player.clearActivePotions();
        player.experience = 0;
        player.experienceTotal = 0;
        player.experienceLevel = 0;
        player.addExperienceLevel(0); // força a atualização da barra no cliente
        player.setHealth(player.getMaxHealth());
        player.extinguish();
        player.setAir(300);
        player.fallDistance = 0;
        NBTTagCompound food = new NBTTagCompound();
        food.setInteger("foodLevel", 20);
        food.setFloat("foodSaturationLevel", 5.0F);
        player.getFoodStats().readNBT(food);
    }

    public static void send(EntityPlayerMP player, int dimension, boolean wipe) {
        MinecraftServer server = player.getServer();
        RealityData data = RealityData.get(server);
        BlockPos spawn = data.getSpawn(dimension);
        if (spawn == null) {
            return;
        }
        if (wipe) {
            wipe(player);
        }
        Network.CHANNEL.sendTo(new PacketRegisterDimension(dimension), player);
        final double x = spawn.getX() + 0.5, y = spawn.getY() + 0.1, z = spawn.getZ() + 0.5;
        if (player.dimension == dimension) {
            player.connection.setPlayerLocation(x, y, z, player.rotationYaw, 0);
        } else {
            server.getPlayerList().transferPlayerToDimension(player, dimension, (ITeleporter) (world, entity, yaw) -> {
                entity.setLocationAndAngles(x, y, z, yaw, 0);
                entity.motionX = entity.motionY = entity.motionZ = 0;
            });
            player.connection.setPlayerLocation(x, y, z, player.rotationYaw, 0);
        }
        player.fallDistance = 0;
        if (wipe) {
            player.setSpawnPoint(spawn, true);
            player.addExperienceLevel(0);
            persisted(player).setInteger(EPOCH_TAG, data.epoch);
        }
    }

    public static NBTTagCompound persisted(EntityPlayer player) {
        NBTTagCompound root = player.getEntityData();
        if (!root.hasKey(EntityPlayer.PERSISTED_NBT_TAG)) {
            root.setTag(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
        }
        return root.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }
}

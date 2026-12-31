package br.ara.incursion.network;

import br.ara.incursion.IncursionMod;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

public final class Network {
    public static SimpleNetworkWrapper CHANNEL;

    private Network() {}

    public static void init() {
        CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(IncursionMod.MODID);
        CHANNEL.registerMessage(PacketState.Handler.class, PacketState.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(PacketRegisterDimension.Handler.class, PacketRegisterDimension.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(PacketStrike.Handler.class, PacketStrike.class, 2, Side.CLIENT);
        CHANNEL.registerMessage(PacketFloat.Handler.class, PacketFloat.class, 3, Side.CLIENT);
        CHANNEL.registerMessage(PacketMissile.Handler.class, PacketMissile.class, 4, Side.CLIENT);
    }
}

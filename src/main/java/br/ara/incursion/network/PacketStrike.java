package br.ara.incursion.network;

import br.ara.incursion.IncursionMod;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Posição de um raio vermelho. */
public class PacketStrike implements IMessage {
    private int x, y, z;

    public PacketStrike() {}

    public PacketStrike(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
    }

    public static class Handler implements IMessageHandler<PacketStrike, IMessage> {
        @Override
        public IMessage onMessage(PacketStrike m, MessageContext ctx) {
            IncursionMod.proxy.strike(m.x, m.y, m.z);
            return null;
        }
    }
}

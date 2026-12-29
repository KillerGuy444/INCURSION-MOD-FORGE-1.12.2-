package br.ara.incursion.network;

import br.ara.incursion.IncursionMod;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Um bloco que se soltou do chão e começou a flutuar. */
public class PacketFloat implements IMessage {
    private int x, y, z, block;

    public PacketFloat() {}

    public PacketFloat(int x, int y, int z, int block) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.block = block;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        block = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeInt(block);
    }

    public static class Handler implements IMessageHandler<PacketFloat, IMessage> {
        @Override
        public IMessage onMessage(PacketFloat m, MessageContext ctx) {
            IncursionMod.proxy.floating(m.x, m.y, m.z, m.block);
            return null;
        }
    }
}

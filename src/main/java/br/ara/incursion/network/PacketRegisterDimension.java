package br.ara.incursion.network;

import br.ara.incursion.IncursionMod;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** O cliente precisa conhecer a dimensão nova ANTES de ser transferido para ela. */
public class PacketRegisterDimension implements IMessage {
    private int dimension;

    public PacketRegisterDimension() {}

    public PacketRegisterDimension(int dimension) {
        this.dimension = dimension;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        dimension = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(dimension);
    }

    public static class Handler implements IMessageHandler<PacketRegisterDimension, IMessage> {
        @Override
        public IMessage onMessage(PacketRegisterDimension message, MessageContext ctx) {
            IncursionMod.proxy.registerDimension(message.dimension);
            return null;
        }
    }
}

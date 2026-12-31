package br.ara.incursion.network;

import br.ara.incursion.IncursionMod;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Míssil para desenhar: 0 = nosso, 1 = nosso A•R•A, 2 = vindo do planeta; 3 = aviso da conquista. */
public class PacketMissile implements IMessage {
    private int x, y, z, kind;

    public PacketMissile() {}

    public PacketMissile(int x, int y, int z, int kind) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.kind = kind;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        kind = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeInt(kind);
    }

    public static class Handler implements IMessageHandler<PacketMissile, IMessage> {
        @Override
        public IMessage onMessage(PacketMissile m, MessageContext ctx) {
            IncursionMod.proxy.missile(m.x, m.y, m.z, m.kind);
            return null;
        }
    }
}

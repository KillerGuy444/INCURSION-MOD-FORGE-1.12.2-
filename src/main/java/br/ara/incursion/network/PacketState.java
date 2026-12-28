package br.ara.incursion.network;

import br.ara.incursion.IncursionMod;
import com.google.gson.Gson;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class PacketState implements IMessage {
    private static final Gson GSON = new Gson();
    private String json;

    public PacketState() {}

    public PacketState(IncursionState state) {
        this.json = GSON.toJson(state);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        json = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, json);
    }

    public static class Handler implements IMessageHandler<PacketState, IMessage> {
        @Override
        public IMessage onMessage(PacketState message, MessageContext ctx) {
            IncursionMod.proxy.handleState(GSON.fromJson(message.json, IncursionState.class));
            return null;
        }
    }
}

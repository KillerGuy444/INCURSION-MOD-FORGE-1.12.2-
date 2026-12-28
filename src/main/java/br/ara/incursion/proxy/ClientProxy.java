package br.ara.incursion.proxy;

import br.ara.incursion.client.ClientIncursion;
import br.ara.incursion.network.IncursionState;
import br.ara.incursion.world.ModDimensions;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        MinecraftForge.EVENT_BUS.register(new ClientIncursion());
    }

    @Override
    public void handleState(IncursionState state) {
        Minecraft.getMinecraft().addScheduledTask(() -> ClientIncursion.apply(state));
    }

    @Override
    public void strike(int x, int y, int z) {
        Minecraft.getMinecraft().addScheduledTask(() -> ClientIncursion.strike(x, y, z));
    }

    @Override
    public void registerDimension(int id) {
        Minecraft.getMinecraft().addScheduledTask(() -> ModDimensions.register(id));
    }
}

package br.ara.incursion;

import br.ara.incursion.command.CommandIncursion;
import br.ara.incursion.config.IncursionConfig;
import br.ara.incursion.network.Network;
import br.ara.incursion.proxy.CommonProxy;
import br.ara.incursion.server.IncursionManager;
import br.ara.incursion.world.ModDimensions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;

import java.io.File;

@Mod(modid = IncursionMod.MODID, name = "Incursion Mod", version = "1.1.0", acceptedMinecraftVersions = "[1.12.2]")
public class IncursionMod {
    public static final String MODID = "incursion";

    @SidedProxy(clientSide = "br.ara.incursion.proxy.ClientProxy", serverSide = "br.ara.incursion.proxy.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        IncursionConfig.init(new File(event.getModConfigurationDirectory(), "incursion.json"));
        ModDimensions.registerType(IncursionConfig.get().dimensionTypeId);
        Network.init();
        MinecraftForge.EVENT_BUS.register(new IncursionManager());
        proxy.preInit();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        IncursionManager.onServerStarting(event.getServer());
        event.registerServerCommand(new CommandIncursion());
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        IncursionManager.onServerStopped();
    }
}

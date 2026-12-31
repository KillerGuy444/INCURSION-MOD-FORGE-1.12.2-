package br.ara.incursion.content;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = "incursion")
public final class ModContent {
    public static final BlockPlatform PLATFORM = new BlockPlatform();
    public static final Item PLATFORM_ITEM = new ItemNamed("plataforma", "Plataforma de Lançamento", "Ocupa 2x2. Ative com redstone.")
            .places(PLATFORM);
    public static final Item TIMER = new ItemTimer();
    public static final Item MISSILE = new ItemNamed("missil", "Míssil", "+10 segundos por acerto").setMaxStackSize(16);
    public static final Item ARGOS = new ItemNamed("missil_argos", "Míssil ARGOS", "ARGOS Industries: +20 segundos por acerto")
            .setMaxStackSize(16);
    /** Só serve de ícone da conquista. */
    public static final Item PLANET = new ItemNamed("planeta", "Planeta Terra", "").hidden();

    private ModContent() {}

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(PLATFORM);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(PLATFORM_ITEM, TIMER, MISSILE, ARGOS, PLANET);
    }
}

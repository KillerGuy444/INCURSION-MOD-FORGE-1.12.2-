package br.ara.incursion.content;

import br.ara.incursion.IncursionMod;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = IncursionMod.MODID)
public final class ModContent {
    public static final CreativeTabs TAB = new CreativeTabs("incursion") {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(EARTH);
        }
    };

    public static final Block PLATFORM_BLOCK = new BlockPlatform().setRegistryName(IncursionMod.MODID, "platform")
            .setTranslationKey("incursion.platform");
    public static final Item TIMER = named(new ItemTimer(), "timer", 1);
    public static final Item MISSILE = named(new Item(), "missile", 16);
    public static final Item MISSILE_ARA = named(new Item(), "missile_ara", 16);
    public static final Item PLATFORM = named(new ItemPlatform(), "platform", 4);
    /** Só existe para ser o desenho da conquista. */
    public static final Item EARTH = new Item().setRegistryName(IncursionMod.MODID, "earth_icon")
            .setTranslationKey("incursion.earth_icon");

    private ModContent() {}

    private static Item named(Item item, String name, int stack) {
        return item.setRegistryName(IncursionMod.MODID, name).setTranslationKey("incursion." + name)
                .setMaxStackSize(stack).setCreativeTab(TAB);
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(PLATFORM_BLOCK);
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(TilePlatform.class,
                new net.minecraft.util.ResourceLocation(IncursionMod.MODID, "platform"));
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(TIMER, MISSILE, MISSILE_ARA, PLATFORM, EARTH);
    }
}

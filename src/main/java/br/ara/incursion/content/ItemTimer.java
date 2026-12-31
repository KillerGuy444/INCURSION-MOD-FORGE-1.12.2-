package br.ara.incursion.content;

import br.ara.incursion.IncursionMod;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

/** Segurar mostra a incursão; botão direito fixa ou esconde o painel do topo. */
public class ItemTimer extends ItemNamed {
    ItemTimer() {
        super("temporizador", "Temporizador de Incursão", "Botão direito: mostrar ou esconder o painel");
        setMaxStackSize(1);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (world.isRemote) {
            IncursionMod.proxy.toggleTimer();
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }
}

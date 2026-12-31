package br.ara.incursion.client;

import br.ara.incursion.content.ModContent;
import net.minecraft.client.gui.toasts.GuiToast;
import net.minecraft.client.gui.toasts.IToast;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

/** Aviso de conquista com o título amarelo. */
final class SavedToast implements IToast {
    @Override
    public IToast.Visibility draw(GuiToast gui, long delta) {
        gui.getMinecraft().getTextureManager().bindTexture(TEXTURE_TOASTS);
        GlStateManager.color(1, 1, 1);
        gui.drawTexturedModalRect(0, 0, 0, 0, 160, 32);
        gui.getMinecraft().fontRenderer.drawString("INCURSION?!", 30, 7, 0xFFFF00);
        gui.getMinecraft().fontRenderer.drawString("You survived an Incursion", 30, 18, 0xFFFFFF);
        RenderHelper.enableGUIStandardItemLighting();
        gui.getMinecraft().getRenderItem().renderItemAndEffectIntoGUI((EntityLivingBase) null,
                new ItemStack(ModContent.PLANET), 8, 8);
        return delta >= 8000 ? IToast.Visibility.HIDE : IToast.Visibility.SHOW;
    }
}

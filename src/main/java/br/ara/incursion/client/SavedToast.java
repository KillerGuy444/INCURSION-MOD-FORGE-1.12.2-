package br.ara.incursion.client;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.toasts.GuiToast;
import net.minecraft.client.gui.toasts.IToast;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/** Aviso da conquista: espaço ao fundo, a Terra à esquerda e duas Terras colidindo à direita. */
class SavedToast implements IToast {
    private static final ResourceLocation BACK = new ResourceLocation("incursion", "textures/gui/saved_toast.png");

    @Override
    public Visibility draw(GuiToast gui, long delta) {
        gui.getMinecraft().getTextureManager().bindTexture(BACK);
        GlStateManager.color(1, 1, 1, 1);
        Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, 160, 32, 160, 32);
        gui.getMinecraft().fontRenderer.drawStringWithShadow("INCURSION?!", 32, 6, 0xFFFF55);
        gui.getMinecraft().fontRenderer.drawStringWithShadow("You survived", 32, 16, 0xFFFFFF);
        // a frase completa fica na tela de conquistas
        gui.getMinecraft().fontRenderer.drawStringWithShadow("an Incursion", 32, 24, 0xFFFFFF);
        return delta < 8000 ? Visibility.SHOW : Visibility.HIDE;
    }
}

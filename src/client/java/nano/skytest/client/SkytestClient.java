package nano.skytest.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class SkytestClient implements ClientModInitializer {
    //private static final SimpleQuadTexture simpleQuadTexture = new SimpleQuadTexture();
    private static final SphereTexture sphereTexture = new SphereTexture();

    public static Identifier modID(String id) {
        return Identifier.fromNamespaceAndPath("skytest", id);
    }

    @Override
    public void onInitializeClient() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, modID("before_chat"), SkytestClient::extract);
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft client = Minecraft.getInstance();
        AbstractTexture texture = client.getTextureManager().getTexture(modID("textures/celestial/earth.png"));
        sphereTexture.prepareTexture(texture);
        GpuTextureView textureView = sphereTexture.getTexture();
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        graphics.blit(textureView, sampler, 0, 0, 128, 128, 0.0f, 1.0f, 1.0f, 0.0f);
    }
}
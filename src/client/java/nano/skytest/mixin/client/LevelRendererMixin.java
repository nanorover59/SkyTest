package nano.skytest.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import nano.skytest.client.SkyRenderSystem;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    @Shadow @Final private GameRenderer gameRenderer;
    @Shadow @Final private TextureManager textureManager;
    @Shadow @Final private AtlasManager atlasManager;
    @Shadow private @Nullable SkyRenderer skyRenderer;

    @WrapMethod(method = "lambda$addSkyPass$0")
    private void addSkyPass(GpuBufferSlice skyFog, SkyRenderState state, Operation<Void> original) {
        SkyRenderSystem skyRenderSystem = SkyRenderSystem.instance;

        if(skyRenderSystem != null)
            skyRenderSystem.render(skyFog, state);
        else
            original.call(skyFog, state);
    }

    @Inject(method = "addSkyPass", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;skyRenderer:Lnet/minecraft/client/renderer/SkyRenderer;", shift = At.Shift.AFTER))
    private void initializeSkyRenderer(FrameGraphBuilder frame, CameraRenderState cameraState, GpuBufferSlice skyFog, CallbackInfo info) {
        if(SkyRenderSystem.instance != null)
            SkyRenderSystem.instance.close();

        SkyRenderSystem.instance = new SkyRenderSystem(this.atlasManager, this.gameRenderer.mainRenderTarget(), this.skyRenderer);
    }
}
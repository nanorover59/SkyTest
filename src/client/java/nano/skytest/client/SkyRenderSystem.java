package nano.skytest.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.data.AtlasIds;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Optional;
import java.util.OptionalDouble;

import static nano.skytest.client.SkytestClient.modID;

public class SkyRenderSystem implements AutoCloseable {
    public static SkyRenderSystem instance;

    private final TextureAtlas celestialsAtlas;
    private final RenderSystem.AutoStorageIndexBuffer quadIndices;
    private final RenderTarget renderTarget;
    private final SkyRenderer skyRenderer; // Keep a reference to the vanilla sky renderer

    private ArrayList<CelestialRenderer> celestials;
    private Vec3 viewpoint; // Inertial frame coordinates of the viewpoint
    private Vector3f viewLook;
    private Vector3f viewUp;

    public SkyRenderSystem(AtlasManager atlasManager, RenderTarget renderTarget, SkyRenderer skyRenderer) {
        this.celestialsAtlas = atlasManager.getAtlasOrThrow(AtlasIds.CELESTIALS);
        this.quadIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        this.renderTarget = renderTarget;
        this.skyRenderer = skyRenderer;

        this.celestials = new ArrayList();
        this.viewpoint = new Vec3(0, 0, 0);
        this.viewLook = new Vector3f(0.0f, 0.0f, -1.0f);
        this.viewUp = new Vector3f(0.0f, 1.0f, 0.0f);

        CelestialRenderer test = new CelestialRenderer("test");
        celestials.add(test);
    }

    public void extractRenderState(final ClientLevel level, final float partialTicks, final Camera camera, final SkyRenderState state) {

    }

    public void render(final GpuBufferSlice skyFog, final SkyRenderState state) {
        Minecraft client = Minecraft.getInstance();
        AbstractTexture texture = client.getTextureManager().getTexture(modID("textures/celestial/earth.png"));

        //this.viewLook.set(client.gameRenderer.mainCamera().forwardVector());
        //this.viewUp.set(client.gameRenderer.mainCamera().upVector());

        PoseStack poseStack = new PoseStack();
        poseStack.pushPose();

        Matrix4f camera = new Matrix4f().lookAlong(viewLook, viewUp);
        poseStack.mulPose(camera);

        for(CelestialRenderer celestial : celestials) {
            Vec3 pos = new Vec3(50, 50, -100);
            celestial.applyTransforms(poseStack, pos, this.viewpoint, this.viewLook, this.viewUp);
            celestial.prepareTexture(texture);
        }

        poseStack.popPose();

        RenderSystem.setShaderFog(skyFog);
        GpuTextureView colorTexture = this.renderTarget.getColorTextureView();
        GpuTextureView depthTexture = this.renderTarget.getDepthTextureView();

        try (RenderPass renderPass = RenderSystem.getDevice()
                .createCommandEncoder()
                .createRenderPass(() -> "Sky", colorTexture, Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 1.0f)), depthTexture, OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(renderPass);

            for(CelestialRenderer celestial : celestials) {
                celestial.render(renderPass);
            }
        }
    }

    private float getCelestialQuadSize(double diameter, double viewDistance) {
        return (float) (8.0 * ((diameter / 696.34e6) / (viewDistance / 1.4710e11)));
    }

    @Override
    public void close() {

    }
}
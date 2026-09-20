package nano.skytest.client;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.Optional;
import java.util.OptionalDouble;

public class SphereTexture {
    public static final BindGroupLayout SPHERE_INFO = BindGroupLayout.builder().withUniform("SphereInfo", UniformType.UNIFORM_BUFFER).build();
    public static final RenderPipeline PIXEL_GEOMETRY = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(SkytestClient.modID("pipeline/pixel_geometry"))
                    .withVertexShader(SkytestClient.modID("core/sphere"))
                    .withFragmentShader(SkytestClient.modID("core/sphere"))
                    .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                    .withBindGroupLayout(SPHERE_INFO)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .build()
    );

    private static final int SIZE = 32;
    private static final int UBO_SIZE = new Std140SizeCalculator().putVec3().putVec3().putVec4().get();

    private GpuTexture texture;
    private GpuTextureView textureView;
    private GpuTexture depthTexture;
    private GpuTextureView depthTextureView;
    private MappableRingBuffer ubo;

    public SphereTexture() {
    }

    public GpuTextureView getTexture() {
        return textureView;
    }

    public void prepareTexture(AbstractTexture texture) {
        GpuDevice device = RenderSystem.getDevice();

        if(this.texture == null) {
            this.texture = device.createTexture("Test Texture", 13, GpuFormat.RGBA8_UNORM, SIZE, SIZE, 1, 1);
            this.textureView = device.createTextureView(this.texture);
            this.depthTexture = device.createTexture("Test Depth", 9, GpuFormat.D32_FLOAT, SIZE, SIZE, 1, 1);
            this.depthTextureView = device.createTextureView(this.depthTexture);
            this.ubo = new MappableRingBuffer(() -> "Test UBO", 130, UBO_SIZE);
        }

        device.createCommandEncoder().clearColorAndDepthTextures(this.texture, new Vector4f(0.0f, 0.0f, 0.0f, 0.0f), this.depthTexture, 0.0);

        long t = Minecraft.getInstance().level.getGameTime();

        try (GpuBufferSlice.MappedView view = this.ubo.currentBuffer().map(false, true)) {
            Vector3f light = new Vector3f(0.0f, 0.0f, -1.0f).rotateY(t * 0.04f);
            Vector3f viewPos = new Vector3f(0.0f, 0.0f, -1.0f);
            Vector4f sphere = new Vector4f(0.0f, 0.0f, 0.0f, 0.6f);
            Std140Builder.intoBuffer(view.data()).putVec3(viewPos).putVec3(light).putVec4(sphere);
        }

        try(RenderPass renderPass = device.createCommandEncoder().createRenderPass(() -> "Test", this.textureView, Optional.empty(), this.depthTextureView, OptionalDouble.empty())) {
            renderPass.setPipeline(RenderSystem.getCompiledPipeline(PIXEL_GEOMETRY));
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
            renderPass.setUniform("SphereInfo", this.ubo.currentBuffer());
            renderPass.draw(4, 1, 0, 0);
        }
    }
}
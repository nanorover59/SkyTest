package nano.skytest.client;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.*;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.*;

import java.lang.Math;
import java.util.Optional;

public class CelestialRenderer implements AutoCloseable {
    public static final BindGroupLayout SPHERE_INFO = BindGroupLayout.builder().withUniform("SphereInfo", UniformType.UNIFORM_BUFFER).build();
    public static final RenderPipeline PIXEL_GEOMETRY = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(SkytestClient.modID("pipeline/pixel_geometry"))
                    .withVertexShader(SkytestClient.modID("core/sphere"))
                    .withFragmentShader(SkytestClient.modID("core/planet"))
                    .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                    .withBindGroupLayout(SPHERE_INFO)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .build()
    );

    private static final int SIZE = 64;
    private static final int UBO_SIZE = new Std140SizeCalculator().putMat4f().putVec3().putVec4().get();

    private final RenderSystem.AutoStorageIndexBuffer quadIndices;
    private final GpuSampler sampler;

    private final GpuTexture texture;
    private final GpuTextureView textureView;
    private final MappableRingBuffer ubo;
    private final GpuBuffer quadBuffer;

    private final String name;

    private Matrix4f modelViewMatrix;
    private Matrix4f shaderCameraMatrix;

    public CelestialRenderer(String name) {
        GpuDevice device = RenderSystem.getDevice();
        this.quadIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        this.sampler = RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.NEAREST, FilterMode.NEAREST, false);
        this.texture = device.createTexture("Celestial Dynamic Texture", 13, GpuFormat.RGBA8_UNORM, SIZE, SIZE, 1, 1);
        this.textureView = device.createTextureView(this.texture);
        this.ubo = new MappableRingBuffer(() -> "Test UBO", 130, UBO_SIZE);
        this.quadBuffer = this.buildQuad(name);
        this.name = name;

        this.modelViewMatrix = new Matrix4f();
        this.shaderCameraMatrix = new Matrix4f();
    }

    public void render(RenderPass renderPass) {
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms().writeTransform(this.modelViewMatrix, new Vector4f(1.0f, 1.0f, 1.0f, 1.0f));
        GpuBuffer indexBuffer = quadIndices.getBuffer(6);
        renderPass.pushDebugGroup(() -> name);
        renderPass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.CELESTIAL));
        RenderSystem.bindDefaultUniforms(renderPass);
        renderPass.setUniform("DynamicTransforms", dynamicTransforms);
        renderPass.setUniform("Sampler0", this.textureView, this.sampler);
        renderPass.setVertexBuffer(0, this.quadBuffer.slice());
        renderPass.setIndexBuffer(indexBuffer, quadIndices.type());
        renderPass.drawIndexed(6, 1, 0, 0, 0);
        renderPass.popDebugGroup();
    }

    public void applyTransforms(PoseStack poseStack, Vec3 pos, Vec3 viewpoint, Vector3f viewLook, Vector3f viewUp) {
        Vector3f r = pos.subtract(viewpoint).toVector3f(); // Viewpoint to celestial vector
        Vector3f norm = new Vector3f(r).normalize();

        // Rotate by azimuth and altitude
        float azimuth = (float) Mth.atan2(norm.x(), norm.z()) % Mth.TWO_PI;
        float altitude = (float) Math.asin(norm.y());

        //Quaternionf angularPosition = new Quaternionf();
        //viewUp.rotationTo(norm, angularPosition); // Rotation between "up" and the normalized direction

        float scale = 100.0f;
        Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        modelViewStack.pushMatrix();
        modelViewStack.mul(poseStack.last().pose());
        //modelViewStack.rotate(angularPosition);
        modelViewStack.translate(0.0f, 100.0f, 0.0f);
        modelViewStack.scale(scale, 1.0f, scale);
        this.modelViewMatrix.set(modelViewStack);
        modelViewStack.popMatrix();
    }

    public void prepareTexture(AbstractTexture texture) {
        GpuDevice device = RenderSystem.getDevice();
        device.createCommandEncoder().clearColorTexture(this.texture, new Vector4f(0.0f, 0.0f, 0.0f, 0.0f));

        long t = Minecraft.getInstance().level.getGameTime();

        try(GpuBufferSlice.MappedView view = this.ubo.currentBuffer().map(false, true)) {
            Vector3f light = new Vector3f(0.0f, 0.25f, -1.0f).normalize();
            Vector4f sphere = new Vector4f(0.0f, 0.0f, 0.0f, 0.5f);
            Std140Builder.intoBuffer(view.data()).putMat4f(this.shaderCameraMatrix).putVec3(light).putVec4(sphere);
        }

        try(RenderPass renderPass = device.createCommandEncoder().createRenderPass(() -> "Celestial Dynamic Texture", this.textureView, Optional.empty())) {
            renderPass.setPipeline(RenderSystem.getCompiledPipeline(PIXEL_GEOMETRY));
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
            renderPass.setUniform("SphereInfo", this.ubo.currentBuffer());
            renderPass.draw(4, 1, 0, 0);
        }
    }

    private GpuBuffer buildQuad(String name) {
        VertexFormat format = DefaultVertexFormat.POSITION_TEX;

        try (ByteBufferBuilder byteBufferBuilder = ByteBufferBuilder.exactlySized(4 * format.getVertexSize())) {
            BufferBuilder bufferBuilder = new BufferBuilder(byteBufferBuilder, PrimitiveTopology.QUADS, format);
            bufferBuilder.addVertex(-1.0f, 0.0f, -1.0f).setUv(0.0f, 0.0f);
            bufferBuilder.addVertex(1.0f, 0.0f, -1.0f).setUv(1.0f, 0.0f);
            bufferBuilder.addVertex(1.0f, 0.0f, 1.0f).setUv(1.0f, 1.0f);
            bufferBuilder.addVertex(-1.0f, 0.0f, 1.0f).setUv(0.0f, 1.0f);

            try (MeshData mesh = bufferBuilder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> name, 32, mesh.vertexBuffer());
            }
        }
    }

    @Override
    public void close() throws Exception {
        this.quadBuffer.close();
    }
}
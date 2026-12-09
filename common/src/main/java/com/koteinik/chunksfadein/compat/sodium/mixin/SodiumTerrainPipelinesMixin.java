package com.koteinik.chunksfadein.compat.sodium.mixin;

import com.koteinik.chunksfadein.ShaderUtils;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(value = SodiumTerrainPipelines.class, remap = false)
public class SodiumTerrainPipelinesMixin {
	@Shadow
	@Final
	private static Map<TerrainRenderPass, RenderPipeline> programs;

	static {
		ShaderUtils.setClearSodiumCache(programs::clear);
	}

	@WrapOperation(
		method = "<clinit>",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/renderpearl/api/pipeline/BindGroupLayout$Builder;build()Lcom/mojang/renderpearl/api/pipeline/BindGroupLayout;",
			ordinal = 0
		)
	)
	private static BindGroupLayout cfi_injectBuffers(BindGroupLayout.Builder instance, Operation<BindGroupLayout> original) {
		return original.call(
			instance
				.withUniform("cfi_u_Globals", UniformType.UNIFORM_BUFFER)
				.withUniform("cfi_u_FadeData", UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_FLOAT)
				.withUniform("cfi_sky", UniformType.COMBINED_IMAGE_SAMPLER)
		);
	}

	@WrapOperation(
		method = "createShader",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;build()Lcom/mojang/blaze3d/pipeline/RenderPipeline;"
		)
	)
	private static RenderPipeline cfi_injectReloadThing(RenderPipeline.Builder instance, Operation<RenderPipeline> original) {
		return original.call(
			instance.withShaderDefine("CFI_CFG_VERSION", ShaderUtils.shaderVersion)
		);
	}
}

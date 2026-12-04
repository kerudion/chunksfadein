package com.koteinik.chunksfadein.compat.iris.mixin;

import com.koteinik.chunksfadein.core.SkyFBO;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.irisshaders.iris.gl.sampler.GlSampler;
import net.irisshaders.iris.gl.sampler.SamplerHolder;
import net.irisshaders.iris.pipeline.programs.ExtendedShader;
import net.irisshaders.iris.samplers.ProgramSamplers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ExtendedShader.class, remap = false)
public class ExtendedShaderMixin {
	@WrapOperation(
		method = "<init>",
		at = @At(
			value = "INVOKE",
			target = "Lnet/irisshaders/iris/samplers/ProgramSamplers;finish()V"
		)
	)
	private void cfi_registerSamplers(ProgramSamplers instance, Operation<Void> original) {
		if (instance.hasSampler("cfi_sky")) {
			instance.addDrawTextureSampler(
				new SamplerHolder.TextureBinding(
					"chunksfadein/sky",
					() -> SkyFBO.getInstance().texture.getColorTextureView(),
					() -> GlSampler.LINEAR,
					() -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
				),
				false,
				"cfi_sky"
			);
		}

		original.call(instance);
	}
}

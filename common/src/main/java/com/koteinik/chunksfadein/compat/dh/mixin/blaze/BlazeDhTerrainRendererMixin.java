package com.koteinik.chunksfadein.compat.dh.mixin.blaze;

import com.koteinik.chunksfadein.ShaderUtils;
import com.koteinik.chunksfadein.compat.dh.DHBlazeUniforms;
import com.koteinik.chunksfadein.compat.dh.LodMaskTexture;
import com.koteinik.chunksfadein.compat.dh.ext.BlazeDhTerrainRendererExt;
import com.koteinik.chunksfadein.compat.dh.ext.BlazeLodBufferContainerExt;
import com.koteinik.chunksfadein.compat.dh.ext.RenderPassWrapperExt;
import com.koteinik.chunksfadein.compat.sodium.ChunkFadeInController;
import com.koteinik.chunksfadein.compat.sodium.ext.SodiumWorldRendererExt;
import com.koteinik.chunksfadein.config.Config;
import com.koteinik.chunksfadein.core.SkyFBO;
import com.koteinik.chunksfadein.hooks.CompatibilityHook;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiTerrainRenderPass;
import com.seibel.distanthorizons.api.interfaces.render.renderDef.AbstractDhApiRenderDefinition;
import com.seibel.distanthorizons.api.interfaces.render.renderDef.objects.IDhApiTerrainBufferContainer;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.api.objects.util.IDhApiReadOnlyList;
import com.seibel.distanthorizons.common.render.blaze.BlazeDhTerrainRenderer;
import com.seibel.distanthorizons.common.render.blaze.wrappers.RenderPassWrapper;
import com.seibel.distanthorizons.common.render.blaze.wrappers.RenderPipelineBuilderWrapper;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlazeDhTerrainRenderer.class, remap = false)
public abstract class BlazeDhTerrainRendererMixin implements BlazeDhTerrainRendererExt {
	@Shadow
	private AbstractDhApiRenderDefinition currentRenderDef;

	@Override
	public void cfi_rebuildPipeline() {
		currentRenderDef = null;
	}

	@Inject(method = "<init>", at = @At(value = "TAIL"))
	private void cfi_init(CallbackInfo ci) {
		ShaderUtils.blazeLodRenderer = this;
	}

	@Inject(method = "tryInit", at = @At(value = "INVOKE", target = "Lcom/seibel/distanthorizons/common/render/blaze/wrappers/RenderPipelineBuilderWrapper;withVertexMode(Lcom/seibel/distanthorizons/common/render/blaze/wrappers/RenderPipelineBuilderWrapper$EDhVertexMode;)Lcom/seibel/distanthorizons/common/render/blaze/wrappers/RenderPipelineBuilderWrapper;"))
	private void cfi_injectStuffIntoPipeline(CallbackInfo ci, @Local(name = "pipelineBuilder") RenderPipelineBuilderWrapper pipelineBuilder) {
		pipelineBuilder.withUniformBuffer("cfi_u_Globals");
		pipelineBuilder.withUniformBuffer("cfi_u_DHPerDraw");
		pipelineBuilder.withUniformBuffer("cfi_u_DHGlobals");
		pipelineBuilder.withSampler("cfi_sky");
		pipelineBuilder.withUniformBuffer("cfi_lodMask");
	}

	@Inject(
		method = "render",
		at = @At(
			value = "INVOKE",
			target = "Lcom/seibel/distanthorizons/common/render/blaze/wrappers/uniform/BlazeUniformBufferWrapper;finishAndUpload()V",
			ordinal = 1,
			shift = At.Shift.AFTER
		)
	)
	private void cfi_setup(
		DhApiRenderParam apiRenderEventParam,
		EDhApiTerrainRenderPass renderPass,
		IDhApiReadOnlyList<? extends IDhApiTerrainBufferContainer> bufferContainers,
		CallbackInfo ci
	) {
		if (!Config.isModEnabled || !CompatibilityHook.isDHRenderingEnabled())
			return;

		DHBlazeUniforms.setUniforms();

		SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();
		if (renderer == null)
			return;

		ChunkFadeInController controller = ((SodiumWorldRendererExt) renderer).getChunkFadeInController();
		if (controller == null)
			return;

		controller.updateUniforms();
	}

	@Inject(
		method = "render",
		at = @At(
			value = "INVOKE",
			target = "Lcom/seibel/distanthorizons/common/render/blaze/wrappers/RenderPassWrapper;setUniform(Ljava/lang/String;Lcom/seibel/distanthorizons/common/render/blaze/wrappers/uniform/BlazeUniformBufferWrapper;)V",
			ordinal = 1,
			shift = At.Shift.AFTER
		)
	)
	private void cfi_setup(
		DhApiRenderParam apiRenderEventParam,
		EDhApiTerrainRenderPass renderPass,
		IDhApiReadOnlyList<? extends IDhApiTerrainBufferContainer> bufferContainers,
		CallbackInfo ci,
		@Local(name = "renderPassWrapper") RenderPassWrapper renderPassWrapper
	) {
		if (!Config.isModEnabled || !CompatibilityHook.isDHRenderingEnabled())
			return;

		RenderPass pass = ((RenderPassWrapperExt) renderPassWrapper).cfi_getPass();

		pass.setUniform("cfi_u_DHGlobals", DHBlazeUniforms.buffer);
		pass.setUniform("cfi_lodMask", LodMaskTexture.getInstance().getBuffer());
		pass.setUniform(
			"cfi_sky",
			SkyFBO.getInstance().texture.getColorTextureView(),
			RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
		);

		SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();
		if (renderer == null)
			return;

		ChunkFadeInController controller = ((SodiumWorldRendererExt) renderer).getChunkFadeInController();
		if (controller == null)
			return;

		pass.setUniform("cfi_u_Globals", controller.getUniformBuffer());
	}

	@Inject(
		method = "render",
		at = @At(
			value = "INVOKE",
			target = "Lcom/seibel/distanthorizons/common/render/blaze/wrappers/RenderPassWrapper;setUniform(Ljava/lang/String;Lcom/seibel/distanthorizons/common/render/blaze/wrappers/uniform/BlazeUniformBufferWrapper;)V",
			ordinal = 2,
			shift = At.Shift.AFTER
		)
	)
	private void cfi_bindPerDraw(
		DhApiRenderParam apiRenderEventParam,
		EDhApiTerrainRenderPass renderPass,
		IDhApiReadOnlyList<? extends IDhApiTerrainBufferContainer> bufferContainers,
		CallbackInfo ci,
		@Local(name = "renderPassWrapper") RenderPassWrapper renderPassWrapper,
		@Local(name = "apiBufferContainer") IDhApiTerrainBufferContainer bufferContainer
	) {
		if (!Config.isModEnabled || !CompatibilityHook.isDHRenderingEnabled())
			return;

		GpuBuffer fade = ((BlazeLodBufferContainerExt) bufferContainer).cfi_getBuffer();
		if (fade == null)
			return;

		((RenderPassWrapperExt) renderPassWrapper).cfi_getPass()
			.setUniform("cfi_u_DHPerDraw", fade);
	}

	@Inject(
		method = "render",
		at = @At(
			value = "INVOKE",
			target = "Lcom/seibel/distanthorizons/api/interfaces/render/renderDef/objects/IDhApiTerrainContainerUniformBufferWrapper;tryUpload(Lcom/seibel/distanthorizons/api/interfaces/render/renderDef/objects/IDhApiTerrainBufferContainer;)V",
			shift = At.Shift.AFTER
		)
	)
	private void cfi_uploadUniforms(
		DhApiRenderParam apiRenderEventParam,
		EDhApiTerrainRenderPass renderPass,
		IDhApiReadOnlyList<? extends IDhApiTerrainBufferContainer> bufferContainers,
		CallbackInfo ci,
		@Local(name = "bufferContainer") IDhApiTerrainBufferContainer bufferContainer
	) {
		if (!Config.isModEnabled || !CompatibilityHook.isDHRenderingEnabled()) return;

		((BlazeLodBufferContainerExt) bufferContainer).cfi_upload();
	}
}

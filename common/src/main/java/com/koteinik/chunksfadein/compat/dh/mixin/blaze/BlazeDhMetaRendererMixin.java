package com.koteinik.chunksfadein.compat.dh.mixin.blaze;

import com.koteinik.chunksfadein.Logger;
import com.koteinik.chunksfadein.config.Config;
import com.koteinik.chunksfadein.core.SkyFBO;
import com.koteinik.chunksfadein.hooks.CompatibilityHook;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.common.render.blaze.BlazeDhMetaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlazeDhMetaRenderer.class, remap = false)
public class BlazeDhMetaRendererMixin {
	@Inject(
		method = "copyToMcTexture",
		at = @At(value = "TAIL")
	)
	private void cfi_blitDHBufferAfterDraw(DhApiRenderParam renderParams, CallbackInfo ci) {
		if (!Config.isModEnabled || !Config.isFadeEnabled || !CompatibilityHook.isDHRenderingEnabled())
			return;

		SkyFBO fbo = SkyFBO.getInstance();
		if (fbo == null)
			return;

		GpuTexture dhColor = ((BlazeDhMetaRenderer) (Object) this).dhColorTextureWrapper.getTexture();
		if (dhColor == null)
			return;

		try {
			fbo.blitFromTexture(dhColor);
		} catch (Exception e) {
			Logger.error("Failed to blit main color texture after DH rendering:", e);
		}
	}
}

package com.koteinik.chunksfadein.compat.dh.mixin.blaze;

import com.koteinik.chunksfadein.config.Config;
import com.koteinik.chunksfadein.core.FadeShader;
import com.koteinik.chunksfadein.core.ShaderInjector;
import com.koteinik.chunksfadein.hooks.CompatibilityHook;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ShaderManager.Configs.class)
public abstract class ShaderManagerMixin {
	@ModifyReturnValue(
		method = "getShader(Lnet/minecraft/resources/Identifier;Lcom/mojang/renderpearl/api/pipeline/ShaderType;)Ljava/lang/String;",
		at = @At("RETURN")
	)
	private String cfi_modifyDhBlazeShader(
		String original,
		@Local(argsOnly = true) Identifier id,
		@Local(argsOnly = true) ShaderType type
	) {
		if (!Config.isModEnabled || original == null || !"distanthorizons".equals(id.getNamespace()))
			return original;

		String path = id.getPath();
		if (type == ShaderType.VERTEX && "terrain/blaze/vert".equals(path))
			return cfi_terrainVertexInjector().get(original);
		else if (type == ShaderType.FRAGMENT && "terrain/blaze/frag".equals(path))
			return cfi_terrainFragmentInjector().get(original);
		else
			return original;
	}

	@Unique
	private static ShaderInjector cfi_terrainVertexInjector() {
		ShaderInjector injector = new ShaderInjector();
		FadeShader shader = new FadeShader().baseLocation(9);

		injector.replace("#version 150", "#version 330 core");

		if (Config.isFadeEnabled && !CompatibilityHook.isDHDitherEnabled())
			injector.insertAfterOutVars(shader.withLoc(FadeShader.MATERIAL, "flat out uint cfi_material;"));

		injector.insertAfterOutVars(shader
			.dhUniforms(true)
			.vertOutVars()
			.utilFunctions()
			.flushMultiline());

		injector.insertAfterStr(
			"vertexWorldPos = ",
			shader
				.newLine("vec4 chunkFadeData = cfi_chunkFadeData;")
				.newLine("vec3 localPos = vec3(vPosition.xyz);")
				.newLine("vec3 offsetPos = floor((vertexWorldPos - mod(localPos, 16.0)) / 16.0) + cfi_lodMaskOrigin;")
				.vertInitOutVars("localPos", "offsetPos")
				.vertInitMod("localPos", "vertexWorldPos", false, "offsetPos", true)
				// push water and lava slightly down
				.newLine("if (materialNormalTile.x == 12u || materialNormalTile.x == 6u) { vertexWorldPos.y -= 0.115; }")
				.newLineIf(
					Config.isFadeEnabled && !CompatibilityHook.isDHDitherEnabled(),
					"cfi_material = materialNormalTile.x;"
				)
				.flushMultiline()
		);

		return injector;
	}

	@Unique
	private static ShaderInjector cfi_terrainFragmentInjector() {
		ShaderInjector injector = new ShaderInjector();
		FadeShader shader = new FadeShader().baseLocation(9);

		injector.insertAfterInVars(
			shader.dhSamplers()
				.dhUniforms(true)
				.flushMultiline()
		);

		if (Config.isFadeEnabled && !CompatibilityHook.isDHDitherEnabled())
			injector.insertAfterInVars(shader.withLoc(FadeShader.MATERIAL, "flat in uint cfi_material;"));

		injector.insertAfterInVars(
			shader.fragInVars()
				.utilFunctions()
				.flushMultiline()
		);

		shader.fragColorMod("fragColor.rgb", false);

		if (CompatibilityHook.isDHDitherEnabled()) {
			shader.newLine("bool allowDither = !uDitherDhRendering;");
			shader.dhMaskLod("allowDither = true;", "vPos", "vertexWorldPos", true);

			injector.replace(
				"if (uDitherDhRendering)",
				"if (allowDither)"
			);
		} else {
			String whenOccluded = Config.isFadeEnabled ? "if (cfi_material != 12u) { discard; }" : "discard;";
			shader.dhMaskLod(whenOccluded, "vPos", "vertexWorldPos", true);
		}

		injector.replace(
			"viewDist < uClipDistance && uClipDistance > 0.0",
			"false"
		);

		injector.insertAfterStr(
			"fragColor = vertexColor;",
			shader.flushMultiline()
		);

		return injector;
	}
}

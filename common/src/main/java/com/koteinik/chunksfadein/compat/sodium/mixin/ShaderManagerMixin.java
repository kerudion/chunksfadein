package com.koteinik.chunksfadein.compat.sodium.mixin;

import com.koteinik.chunksfadein.config.Config;
import com.koteinik.chunksfadein.core.FadeMixType;
import com.koteinik.chunksfadein.core.FadeShader;
import com.koteinik.chunksfadein.core.FogOverrideMode;
import com.koteinik.chunksfadein.core.ShaderInjector;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ShaderManager.Configs.class)
public class ShaderManagerMixin {
	@ModifyReturnValue(method = "getShader", at = @At("RETURN"))
	private String cfi_injectShaders(String source, @Local(argsOnly = true) Identifier location, @Local(argsOnly = true) ShaderType type) {
		if (source == null)
			return source;

		String path = location.getPath();

		String[] splittedPath = path.split("/");
		String shaderFileName = splittedPath[splittedPath.length - 1];
		if (!shaderFileName.startsWith("block_layer_opaque"))
			return source;

		switch (type) {
			case FRAGMENT:
				source = prepareFragmentInjector().get(source);
				break;

			case VERTEX:
				source = prepareVertexInjector().get(source);
				break;

			default:
				break;
		}

		return source;
	}

	private static ShaderInjector prepareFragmentInjector() {
		ShaderInjector injector = new ShaderInjector();
		FadeShader shader = new FadeShader().baseLocation(9);

		injector.insertAfterInVars(shader.fragInVars().flushMultiline());

		if (!Config.isModEnabled || !Config.isFadeEnabled)
			return injector;

		injector.insertAfterVersion(shader.utilFunctions().flushMultiline());

		boolean fadeEnv = Config.fogOverrideMode == FogOverrideMode.SPHERICAL;
		boolean fadeRender = Config.fogOverrideMode == FogOverrideMode.CYLINDRICAL;
		if (Config.fogOverrideMode == FogOverrideMode.BOTH) {
			fadeEnv = true;
			fadeRender = true;
		}

		injector.replace(
			"fragColor = calculateFinalColor(color);",
			"vec4 fogColor = u_FogColor;",
			"float envFog = linear_fog_value(v_FragDistance.y, u_EnvironmentFog.x, u_EnvironmentFog.y);",
			"float renderFog = linear_fog_value(v_FragDistance.x, u_RenderFog.x, u_RenderFog.y);",
			"float totalFog = max(envFog, renderFog) * fogColor.a;",
			"float skyFog = smoothstep(%s, 1.0, max(%s ? envFog : 0.0, %s ? renderFog : 0.0));"
				.formatted(Math.min(Config.fogMixStart, 0.999), fadeEnv, fadeRender),
			"vec3 fadeColor = vec3(0.0);",
			"if (cfi_FadeFactor < 1.0 || skyFog > 0.0) {",
			"fadeColor = texture(cfi_sky, gl_FragCoord.xy / cfi_screenSize).rgb;",
			"fogColor.rgb = %s(fogColor.rgb, fadeColor, skyFog);"
				.formatted(Config.fadeMixType == FadeMixType.OKLAB ? "_cfi_mix_srgb_in_oklab" : "mix"),
			"}",
			"color.rgb = mix(color.rgb, fogColor.rgb, totalFog);",
			shader.fragColorMod("color.rgb", "fadeColor", true).flushMultiline(),
			"#ifdef OIT_ACCUMULATE",
			"color = sampleColorForAccumulation(color);",
			"#endif",
			"fragColor = color;"
		);

		return injector;
	}

	private static ShaderInjector prepareVertexInjector() {
		ShaderInjector injector = new ShaderInjector();
		FadeShader shader = new FadeShader().baseLocation(9);

		injector.insertAfterStr(
			"uniform isamplerBuffer u_SectionTimeInfo;",
			shader
				.vertInVars()
				.vertOutVars()
				.flushMultiline()
		);

		injector.insertAfterVersion(shader.utilFunctions().flushMultiline());

		injector.insertAfterStr(
			"_vert_init();",
			shader
				.newLine("vec3 cfi_position = _vert_position + u_RegionOffset + _get_draw_translation(_draw_id) - u_CameraOffset;")
				.vertInitOutVarsDrawId("_vert_position", "{mesh_id}")
				.vertInitMod("_vert_position", "cfi_position", true, "vec3({mesh_id})", true)
				.flushMultiline()
		);

		if (Config.isModEnabled)
			injector.replace(
				"fadeFactor = (chunkFade < 0) ? 1.0 : fade;",
				"fadeFactor = 1.0;"
			);

		return injector;
	}
}

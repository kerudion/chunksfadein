package com.koteinik.chunksfadein.compat.sodium.mixin;

import com.koteinik.chunksfadein.config.Config;
import com.koteinik.chunksfadein.core.FadeMixType;
import com.koteinik.chunksfadein.core.FadeShader;
import com.koteinik.chunksfadein.core.FogOverrideMode;
import com.koteinik.chunksfadein.core.ShaderInjector;
import com.koteinik.chunksfadein.hooks.CompatibilityHook;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ShaderLoader.class, remap = false)
public abstract class ShaderLoaderMixin {
	@WrapMethod(method = "getShaderSource")
	private static String modifyConstructor(ResourceLocation name, Operation<String> original) {
		String source = original.call(name);
		if (source == null || CompatibilityHook.isIrisShaderPackInUse())
			return source;

		String path = name.getPath();

		String[] splittedPath = path.split("/");
		String shaderFileName = splittedPath[splittedPath.length - 1];

		switch (shaderFileName) {
			case "fog.glsl":
				source = prepareFogInjector().get(source);
				break;

			case "block_layer_opaque.fsh":
				source = prepareFragmentInjector().get(source);
				break;

			case "block_layer_opaque.vsh":
				source = prepareVertexInjector().get(source);
				break;

			default:
				break;
		}

		return source;
	}

	private static ShaderInjector prepareFogInjector() {
		ShaderInjector injector = new ShaderInjector();

		if (!Config.isModEnabled || !Config.isFadeEnabled || Config.fogOverrideMode == FogOverrideMode.NONE)
			return injector;

		if (Config.fadeMixType == FadeMixType.OKLAB)
			injector.replace(
				"mix(fragColor.rgb, fogColor.rgb, fogValue * fogColor.a)",
				"_cfi_mix_srgb_in_oklab(fragColor.rgb, fogColor.rgb, fogValue * fogColor.a)"
			);

		return injector;
	}

	private static ShaderInjector prepareFragmentInjector() {
		ShaderInjector injector = new ShaderInjector();
		FadeShader shader = new FadeShader();

		injector.insertAfterUniforms(shader.fragInVars().flushMultiline());

		if (!Config.isModEnabled || !Config.isFadeEnabled)
			return injector;

		injector.insertAfterStr("#version 330 core", shader.utilFunctions().flushMultiline());

		boolean fadeEnv = Config.fogOverrideMode == FogOverrideMode.SPHERICAL;
		boolean fadeRender = Config.fogOverrideMode == FogOverrideMode.CYLINDRICAL;
		if (Config.fogOverrideMode == FogOverrideMode.BOTH) {
			fadeEnv = true;
			fadeRender = true;
		}

		injector.replace(
			"fragColor = _linearFog({color}, v_FragDistance, u_FogColor, u_EnvironmentFog, u_RenderFog);",
			"#ifdef USE_FOG",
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
			"{frag_color} = vec4(mix({color}.rgb, fogColor.rgb, totalFog), {color}.a);",
			shader.fragColorMod("{frag_color}.rgb", "fadeColor", true).flushMultiline(),
			"#else",
			"if (cfi_FadeFactor < 1.0) {",
			"vec3 fadeColor = texture(cfi_sky, gl_FragCoord.xy / cfi_screenSize).rgb;",
			shader.fragColorMod("{frag_color}.rgb", "fadeColor", false).flushMultiline(),
			"}",
			"else {",
			"{frag_color} = {color};",
			"}",
			"#endif"
		);

		return injector;
	}

	private static ShaderInjector prepareVertexInjector() {
		ShaderInjector injector = new ShaderInjector();
		FadeShader shader = new FadeShader();

		injector.insertAfterUniforms(shader
			.vertInVars()
			.vertOutVars()
			.flushMultiline());

		injector.insertAfterStr("#version 330 core", shader.utilFunctions().flushMultiline());

		injector.insertAfterStr(
			"_vert_init();",
			shader
				.newLine("vec3 cfi_position = _vert_position + u_RegionOffset + _get_draw_translation(_draw_id);")
				.vertInitOutVarsDrawId("_vert_position", "{mesh_id}")
				.vertInitMod("_vert_position", "cfi_position", true, "vec3({mesh_id})", true)
				.flushMultiline()
		);

		return injector;
	}
}

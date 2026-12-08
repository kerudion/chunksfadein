package com.koteinik.chunksfadein.compat.sodium.mixin;

import com.koteinik.chunksfadein.compat.sodium.GlUniformFloat2v;
import com.koteinik.chunksfadein.compat.sodium.GlUniformMatrix3f;
import com.koteinik.chunksfadein.compat.sodium.ext.*;
import me.jellysquid.mods.sodium.client.gl.GlObject;
import me.jellysquid.mods.sodium.client.gl.shader.GlProgram;
import me.jellysquid.mods.sodium.client.gl.shader.uniform.GlUniformBlock;
import me.jellysquid.mods.sodium.client.gl.shader.uniform.GlUniformInt;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL32C;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GlProgram.class, remap = false)
public abstract class ShaderBindingContextMixin extends GlObject implements ShaderBindingContextExt {
	@Override
	public GlUniformBlockExt bindUniformBlock(String name) {
		int index = GL32C.glGetUniformBlockIndex(handle(), name);
		if (index < 0)
			return null;

		GL32C.glUniformBlockBinding(this.handle(), index, 13);
		return (GlUniformBlockExt) new GlUniformBlock(13);
	}

	@Override
	public GlUniformFloat2vExt bindUniformFloat2v(String name) {
		int index = GL20C.glGetUniformLocation(handle(), name);

		return index < 0 ? null : new GlUniformFloat2v(index);
	}

	@Override
	public GlUniformIntExt bindUniformInt(String name) {
		int index = GL20C.glGetUniformLocation(handle(), name);

		return index < 0 ? null : (GlUniformIntExt) new GlUniformInt(index);
	}

	@Override
	public GlUniformMatrix3fExt bindUniformMat3f(String name) {
		int index = GL20C.glGetUniformLocation(handle(), name);

		return index < 0 ? null : new GlUniformMatrix3f(index);
	}
}

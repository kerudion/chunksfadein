package com.koteinik.chunksfadein.compat.dh.mixin.ogl;

import com.seibel.distanthorizons.common.render.openGl.GlDhTerrainRenderer;
import com.seibel.distanthorizons.common.render.openGl.terrain.GlDhTerrainShaderProgram;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = GlDhTerrainRenderer.class, remap = false)
public interface GlDhTerrainRendererMixin_fabric {
	@Accessor("terrainShaderProgram")
	void setTerrainShaderProgram(GlDhTerrainShaderProgram value);
}

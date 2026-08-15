package cn.zbx1425.worldcomment.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {

#if MC_VERSION < "12111"
    @Accessor
    Frustum getCullingFrustum();
#endif
}

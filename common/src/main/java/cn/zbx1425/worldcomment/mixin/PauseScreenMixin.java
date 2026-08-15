package cn.zbx1425.worldcomment.mixin;

import cn.zbx1425.worldcomment.gui.PauseScreenAdditions;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin {

    @Inject(method = "init", at = @At("RETURN"))
    void onInit(CallbackInfo ci) {
        PauseScreenAdditions.init((Screen)(Object)this, widget -> ((ScreenAccessor)this).invokeAddRenderableWidget(widget));
    }
}

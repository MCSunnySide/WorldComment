package cn.zbx1425.worldcomment.gui;

import cn.zbx1425.worldcomment.Main;
#if MC_VERSION >= "12000" import net.minecraft.client.gui.GuiGraphics; #else import cn.zbx1425.worldcomment.util.compat.GuiGraphics; #endif
#if MC_VERSION >= "12111"
import net.minecraft.util.Util;
#else
import net.minecraft.Util;
#endif
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
#if MC_VERSION >= "12111"
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif
import net.minecraft.util.Mth;

public interface IGuiCommon {

    int SQ_SIZE = 20;
    #if MC_VERSION >= "12111" Identifier #else ResourceLocation #endif ATLAS_LOCATION = Main.id("textures/gui/comment-tool.png");

}

package dev.qmgta.scrollzh.mixin;

import dev.qmgta.scrollzh.ScrollText;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ovh.corail.tombstone.gui.ScreenReadableScroll;

@Mixin(value = ScreenReadableScroll.class, remap = false)
public abstract class ReadableScrollMixin {
    // 9.5.6 的第一次读取使用当前语言代码，后两次分别是语言和英文回退。
    @Redirect(
        method = "lambda$initScroll$3(Ljava/lang/String;)V",
        at = @At(value = "INVOKE",
            target = "Ljava/lang/Class;getResourceAsStream(Ljava/lang/String;)Ljava/io/InputStream;",
            ordinal = 0),
        remap = false, require = 1, allow = 1
    )
    private InputStream scrollZh$read(Class<?> owner, String path) {
        InputStream text = ScrollText.open(Minecraft.getInstance().getResourceManager(), path);
        return text != null ? text : owner.getResourceAsStream(path);
    }
}

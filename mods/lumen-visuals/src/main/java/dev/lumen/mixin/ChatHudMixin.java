package dev.lumen.mixin;

import dev.lumen.core.ChatTools;
import dev.lumen.modules.Modules;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.*;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @Shadow @Final private List<ChatHudLine> messages;
    @Shadow private void refresh() {}

    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V", at = @At("HEAD"), argsOnly = true)
    private Text lumen$message(Text t) {
        return ChatTools.process(t, () -> { if (!messages.isEmpty()) { messages.remove(0); refresh(); } });
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void lumen$clear(boolean history, CallbackInfo ci) { ChatTools.reset(); }

    @Inject(method = "render", at = @At("HEAD"))
    private void lumen$push(DrawContext c, int tick, int mx, int my, boolean focused, CallbackInfo ci) {
        c.getMatrices().push();
        if (Modules.MENUS.enabled && Modules.MENUS.chat.value) c.getMatrices().translate(0, (1 - Modules.MENUS.ease(ChatTools.shownAt)) * 9, 0);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void lumen$pop(DrawContext c, int tick, int mx, int my, boolean focused, CallbackInfo ci) { c.getMatrices().pop(); }
}

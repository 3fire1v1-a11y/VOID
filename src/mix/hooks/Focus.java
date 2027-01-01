package mix.hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(InGameHud.class)
abstract class Aim {
 @Inject(method="method_1736",at=@At("HEAD"),cancellable=true,remap=false)
 private void wm$clearPointer(CallbackInfo ci){
  if(MinecraftClient.getInstance().currentScreen instanceof mix.Menu)ci.cancel();
 }
}

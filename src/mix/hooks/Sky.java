package mix.hooks;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(SkyRendering.class)
abstract class Sky {
 @Inject(method="method_62302",at=@At("TAIL"),remap=false)
 private void wm$draw(int color,CallbackInfo ci){mix.Dome.draw();}
}

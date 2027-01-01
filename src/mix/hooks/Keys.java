package mix.hooks;
import net.minecraft.client.*;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Keyboard.class)
abstract class Keys {
 @Inject(method="method_1466",at=@At("HEAD"),cancellable=true,remap=false)
 private void wm$key(long window,int action,KeyInput key,CallbackInfo ci){
  if(action==1&&mix.Menu.handle(window,key.key()))ci.cancel();
 }
}

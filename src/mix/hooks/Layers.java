package mix.hooks;
import net.minecraft.client.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(RenderLayer.class)
public interface Layers {
 @Invoker(value="method_75940",remap=false)
 static RenderLayer make(String name,RenderSetup setup){throw new AssertionError();}
}

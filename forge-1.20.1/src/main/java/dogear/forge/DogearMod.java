package dogear.forge;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkConstants;

@Mod("dogear")
public class DogearMod {
    public DogearMod() {
        // мод только клиентский: на сервер ставить не нужно
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (remote, server) -> true));
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> Client.init(FMLJavaModLoadingContext.get().getModEventBus()));
    }
}

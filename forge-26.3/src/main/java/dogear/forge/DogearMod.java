package dogear.forge;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("dogear")
public class DogearMod {
    public DogearMod(FMLJavaModLoadingContext context) {
        // мод только клиентский: на сервере клиентские классы не трогаем
        if (FMLEnvironment.dist == Dist.CLIENT) Client.init(context);
    }
}

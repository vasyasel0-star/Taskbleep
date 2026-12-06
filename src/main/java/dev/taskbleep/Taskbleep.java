package dev.taskbleep;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Client-only mod: on a dedicated server it does nothing. */
@Mod(Taskbleep.MOD_ID)
public class Taskbleep {
    public static final String MOD_ID = "taskbleep";

    public Taskbleep() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientInit.init();
        }
    }
}

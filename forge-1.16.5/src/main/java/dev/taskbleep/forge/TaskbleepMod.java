package dev.taskbleep.forge;

import dev.taskbleep.core.TaskbleepCore;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(TaskbleepCore.MOD_ID)
public class TaskbleepMod {
    public TaskbleepMod() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientInit.init();
        }
    }
}

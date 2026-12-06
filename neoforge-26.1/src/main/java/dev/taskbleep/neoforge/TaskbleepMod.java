package dev.taskbleep.neoforge;

import dev.taskbleep.core.TaskbleepCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(value = TaskbleepCore.MOD_ID, dist = Dist.CLIENT)
public class TaskbleepMod {
    public TaskbleepMod(IEventBus modBus, ModContainer container) {
        ClientInit.init(modBus, container);
    }
}

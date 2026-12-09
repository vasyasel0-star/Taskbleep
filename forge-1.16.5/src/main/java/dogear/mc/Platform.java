package dogear.mc;

import java.nio.file.Path;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;

public interface Platform {
    Path configDir();
    InputMappings.Input boundKey(KeyBinding key);
}

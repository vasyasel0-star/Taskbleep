package dogear.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dogear.mc.BookScreen;

/** Кнопка настроек в Mod Menu. Загружается только если Mod Menu установлен. */
public class DogearModMenu implements ModMenuApi {
    @Override public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new BookScreen(parent, 2);
    }
}

package dogear.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dogear.core.Dogear;
import dogear.core.Key;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class BookScreen extends Screen {
    private final Screen parent;
    private final Dogear dogear = Common.dogear();

    public BookScreen(Screen parent) { this(parent, 0); }

    public BookScreen(Screen parent, boolean quick) { this(parent, quick ? 1 : 0); }

    /** mode: 0 - книжка, 1 - маленькое поле быстрой заметки, 2 - только настройки (из списка модов). */
    public BookScreen(Screen parent, int mode) {
        super(Component.literal("Dogear"));
        this.parent = parent;
        if (mode == 1) dogear.openQuick(); else if (mode == 2) dogear.openSettings(); else dogear.open();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics graphics, int mx, int my, float partial) {
        // drawManaged: все прямоугольники уходят пачками, а не отдельным вызовом на каждый
        graphics.drawManaged(() -> dogear.renderScreen(new McGfx(graphics), width, height, mx, my));
    }

    /** Пока не печатаешь, можно ходить с открытой книжкой. */
    @Override public void tick() {
        Options o = minecraft.options;
        KeyMapping[] move = {o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift, o.keySprint};
        for (KeyMapping k : move) {
            InputConstants.Key key = Common.platform.boundKey(k);
            boolean down = !dogear.typing() && key.getType() == InputConstants.Type.KEYSYM
                    && key.getValue() != InputConstants.UNKNOWN.getValue()
                    && InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key.getValue());
            k.setDown(down);
        }
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        dogear.click((int) x, (int) y, button);
        if (dogear.wantsClose()) onClose();
        return true;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        dogear.drag((int) x, (int) y);
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        dogear.release();
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double deltaX, double deltaY) {
        dogear.scroll((int) x, (int) y, deltaY, hasControlDown());
        return true;
    }

    @Override public boolean charTyped(char c, int modifiers) {
        return dogear.type(c);
    }

    @Override public boolean keyPressed(int code, int scan, int modifiers) {
        if (code == GLFW.GLFW_KEY_ESCAPE && dogear.closeMenu()) return true;
        if (code == GLFW.GLFW_KEY_F && hasControlDown() && !dogear.isQuick()) {
            dogear.openSearch();
            return true;
        }
        if (dogear.typing()) {
            dogear.key(map(code), hasShiftDown());
            if (dogear.wantsClose()) onClose();
            return true;
        }
        if (code == GLFW.GLFW_KEY_ESCAPE || Common.OPEN.matches(code, scan)) {
            onClose();
            return true;
        }
        return false;
    }

    private static Key map(int code) {
        if (isPaste(code)) return Key.PASTE;
        if (isCopy(code)) return Key.COPY;
        return switch (code) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> Key.ENTER;
            case GLFW.GLFW_KEY_BACKSPACE -> Key.BACKSPACE;
            case GLFW.GLFW_KEY_DELETE -> Key.DELETE;
            case GLFW.GLFW_KEY_LEFT -> Key.LEFT;
            case GLFW.GLFW_KEY_RIGHT -> Key.RIGHT;
            case GLFW.GLFW_KEY_UP -> Key.UP;
            case GLFW.GLFW_KEY_DOWN -> Key.DOWN;
            case GLFW.GLFW_KEY_HOME -> Key.HOME;
            case GLFW.GLFW_KEY_END -> Key.END;
            case GLFW.GLFW_KEY_TAB -> Key.TAB;
            case GLFW.GLFW_KEY_ESCAPE -> Key.ESCAPE;
            default -> Key.OTHER;
        };
    }

    @Override public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override public void removed() {
        dogear.close();
    }
}

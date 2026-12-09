package dogear.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dogear.core.Dogear;
import dogear.core.Key;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class BookScreen extends Screen {
    private final Screen parent;
    private final Dogear dogear = Common.dogear();
    private boolean textInput;

    public BookScreen(Screen parent) { this(parent, 0); }

    public BookScreen(Screen parent, boolean quick) { this(parent, quick ? 1 : 0); }

    /** mode: 0 - книжка, 1 - маленькое поле быстрой заметки, 2 - только настройки (из списка модов). */
    public BookScreen(Screen parent, int mode) {
        super(Component.literal("Dogear"));
        this.parent = parent;
        if (mode == 1) dogear.openQuick(); else if (mode == 2) dogear.openSettings(); else dogear.open();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mx, int my, float partial) {
        dogear.renderScreen(new McGfx(graphics), width, height, mx, my);
    }

    /** Пока не печатаешь, можно ходить с открытой книжкой. */
    @Override public void tick() {
        // 26.3 (SDL3): без этого игра не присылает набранные символы
        boolean typing = dogear.typing();
        if (typing != textInput) {
            textInput = typing;
            minecraft.onTextInputFocusChange(this, typing);
        }
        Options o = minecraft.options;
        KeyMapping[] move = {o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift, o.keySprint};
        for (KeyMapping k : move) {
            InputConstants.Key key = Common.platform.boundKey(k);
            boolean down = !dogear.typing() && key.getType() == InputConstants.Type.KEYBOARD
                    && key.getValue() != InputConstants.UNKNOWN.getValue()
                    && InputConstants.isKeyDown(key.getValue());
            k.setDown(down);
        }
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        dogear.click((int) event.x(), (int) event.y(), button(event.button()));
        if (dogear.wantsClose()) onClose();
        return true;
    }

    /** В 26.3 кнопки мыши по SDL3 (левая 1, правая 3). Ядро ждёт старые номера: 0 левая, 1 правая, 2 средняя. */
    private static int button(int sdl) {
        if (sdl == InputConstants.MOUSE_BUTTON_LEFT) return 0;
        if (sdl == InputConstants.MOUSE_BUTTON_RIGHT) return 1;
        if (sdl == InputConstants.MOUSE_BUTTON_MIDDLE) return 2;
        return sdl;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        dogear.drag((int) event.x(), (int) event.y());
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        dogear.release();
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        dogear.scroll((int) x, (int) y, dy, minecraft.hasControlDown());
        return true;
    }

    @Override public boolean charTyped(CharacterEvent event) {
        return dogear.type((char) event.codepoint());
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE && dogear.closeMenu()) return true;
        if (event.key() == InputConstants.KEY_F && event.hasControlDown() && !dogear.isQuick()) {
            dogear.openSearch();
            return true;
        }
        if (dogear.typing()) {
            dogear.key(map(event), event.hasShiftDown());
            if (dogear.wantsClose()) onClose();
            return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE || Common.OPEN.matches(event)) {
            onClose();
            return true;
        }
        return false;
    }

    private static Key map(KeyEvent event) {
        if (event.isPaste()) return Key.PASTE;
        if (event.isCopy()) return Key.COPY;
        return switch (event.key()) {
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> Key.ENTER;
            case InputConstants.KEY_BACKSPACE -> Key.BACKSPACE;
            case InputConstants.KEY_DELETE -> Key.DELETE;
            case InputConstants.KEY_LEFT -> Key.LEFT;
            case InputConstants.KEY_RIGHT -> Key.RIGHT;
            case InputConstants.KEY_UP -> Key.UP;
            case InputConstants.KEY_DOWN -> Key.DOWN;
            case InputConstants.KEY_HOME -> Key.HOME;
            case InputConstants.KEY_END -> Key.END;
            case InputConstants.KEY_TAB -> Key.TAB;
            case InputConstants.KEY_ESCAPE -> Key.ESCAPE;
            default -> Key.OTHER;
        };
    }

    @Override public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override public void removed() {
        if (textInput) Minecraft.getInstance().onTextInputFocusChange(this, false);
        textInput = false;
        dogear.close();
    }
}

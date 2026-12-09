package dogear.core;

/** Всё, что ядру нужно знать об игре. */
public interface Host {
    String tr(String key);
    /** Строка с текущими координатами или null, если игрока нет. */
    String position();
    String clipboard();
    void clipboard(String s);
    /** Название клавиши, назначенной на действие: open, hide, mark, quick, check. */
    String key(String action);
    /** Звук интерфейса: flip, open, tick, done. Громкость 0..1. */
    void sound(String name, float volume);
    /** Сколько предметов с таким id в инвентаре игрока; -1, если игрока нет или id неизвестен. */
    int count(String itemId);
    /** Название предмета на языке игры или null, если такого предмета нет. */
    String itemName(String itemId);
    /** id предмета в основной руке или null. */
    String heldItem();
    /** "iron_ingot" или "minecraft:iron_ingot" в полный id; null, если такого предмета нет. */
    String resolveItem(String text);
    /** Короткое сообщение над панелью предметов. */
    void message(String text);
    /** Новые структуры рядом с игроком: {уникальный ключ, название, «XYZ x y z (мир)»}. Пусто, если узнать нельзя (например, на сервере). */
    default java.util.List<String[]> discoveries() { return java.util.Collections.emptyList(); }
}

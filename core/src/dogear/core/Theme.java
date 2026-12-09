package dogear.core;

/** Палитры. Поля - не final: apply() переключает всю тему разом. Первая тема (кожаная) берёт цвет обложки из COVERS. */
public final class Theme {
    private Theme() {}

    public static final int COUNT = 8;
    /** Ключи названий в языковом файле: dogear.theme_<имя>. */
    public static final String[] NAMES = {"leather", "notes", "graphite", "blueprint", "parchment", "terminal", "pastel", "obsidian"};
    /** Плоские темы рисуются без обложки, шапки-кожи и закладки. */
    private static final boolean[] FLAT = {false, true, true, false, false, true, false, true};

    // порядок: бумага, край, линейка, кнопка, наведение, выбор, текст, блёклый, акцент, текст на акценте, опасность,
    //          золото, текст на золоте, обложка, светлая обложка, тёмная обложка, кремовый, чернила шапки, стежки, тень страниц
    private static final int[][] P = {
        {0xFFF6EBCF, 0xFFD9C79E, 0x30805A30, 0xFFE8D6AC, 0xFFD9BF88, 0xFFEAD7A8, 0xFF3A2818, 0xFF9A8461, 0xFF9C3B2E, 0xFFFFF0CF, 0xFFB3291E,
         0xFFE0B65C, 0, 0, 0, 0, 0xFFFFF0CF, 0xFFFFF0CF, 0x90E0B65C, 0x5A3818},
        // Заметки: светлый минимализм, жёлтый акцент
        {0xFFFFFDF5, 0xFFE3E0D6, 0x1E000000, 0xFFF0EEE6, 0xFFE6E3D8, 0xFFF5F2E6, 0xFF1C1C1E, 0xFF8E8E93, 0xFFE5A800, 0xFF1C1C1E, 0xFFD93025,
         0xFFC98A00, 0xFF1C1C1E, 0xFFF7F3E3, 0xFFF0E6B8, 0xFF3A3A3C, 0xFFF2F2F7, 0xFF1C1C1E, 0, 0x000000},
        // Графит: тёмный минимализм
        {0xFF1F1F21, 0xFF38383B, 0x22FFFFFF, 0xFF343437, 0xFF444448, 0xFF2B2B2E, 0xFFE6E6E8, 0xFF8A8A90, 0xFF9AA5FF, 0xFF16161A, 0xFFFF6B60,
         0xFFFFD27A, 0xFF1F1F21, 0xFF2A2A2D, 0xFF343437, 0xFF0E0E10, 0xFFF2F2F5, 0xFFE6E6E8, 0, 0x000000},
        // Чертёж: синяя бумага, белые линии
        {0xFF1D4E89, 0xFF133A6B, 0x40FFFFFF, 0xFF2A62A3, 0xFF3A74B8, 0xFF2569AC, 0xFFEAF3FF, 0xFF9CC0E8, 0xFFFFFFFF, 0xFF123A6E, 0xFFFF8A80,
         0xFFBFE0FF, 0xFF123A6E, 0xFF15427A, 0xFF2A62A3, 0xFF0B2548, 0xFFEAF3FF, 0xFFEAF3FF, 0xA0FFFFFF, 0x000000},
        // Пергамент: старая бумага
        {0xFFEFD9A3, 0xFFB88A4A, 0x40704010, 0xFFD9BC7C, 0xFFC9A55F, 0xFFE0C98A, 0xFF3B2410, 0xFF8A6B3A, 0xFF7A3E0E, 0xFFFFF0CF, 0xFF9E2A1A,
         0xFFE8B84A, 0xFF3B2410, 0xFF5E3B14, 0xFF7A5222, 0xFF33200A, 0xFFFFE9B8, 0xFFFFE9B8, 0x90F0C860, 0x5A3818},
        // Терминал: чёрное и зелёное, янтарь
        {0xFF0A0F0A, 0xFF1F5A28, 0x2233FF55, 0xFF12301A, 0xFF1B4A28, 0xFF0F2415, 0xFF39FF6A, 0xFF2E9E4F, 0xFF39FF6A, 0xFF021004, 0xFFFF5040,
         0xFFFFB000, 0xFF0A0F0A, 0xFF0F1A10, 0xFF123018, 0xFF000000, 0xFF7CFF9A, 0xFF39FF6A, 0, 0x000000},
        // Пастель: мята и розовый
        {0xFFF4FBF6, 0xFFBFE3D0, 0x30508070, 0xFFDDF0E6, 0xFFC8E6D6, 0xFFE6F5EC, 0xFF3A4A44, 0xFF8AA399, 0xFFE98AA8, 0xFFFFFFFF, 0xFFD9534F,
         0xFFFFF2C2, 0xFF6B3A4A, 0xFFF3A9BF, 0xFFF7BFD0, 0xFF8C4A5E, 0xFFFFF4F8, 0xFFFFFFFF, 0x90FFFFFF, 0x5A3818},
        // Обсидиан: фиолетовый с неоном
        {0xFF15101F, 0xFF3A2A66, 0x25B388FF, 0xFF2A2145, 0xFF3B2E63, 0xFF201935, 0xFFE9E0FF, 0xFF8F7FC0, 0xFFC77DFF, 0xFF12081F, 0xFFFF5C8A,
         0xFF5CF2FF, 0xFF0A0614, 0xFF1E1633, 0xFF2A2145, 0xFF07040E, 0xFFEFE6FF, 0xFFEFE6FF, 0, 0x000000},
    };

    /** Цвета обложки кожаной темы: основной, тёмный, светлый. */
    public static final int[][] COVERS = {
            {0xFF7A4A2B, 0xFF4A2A17, 0xFF8E5A36}, {0xFF3F5F8F, 0xFF22364F, 0xFF5075A8},
            {0xFF3F7A4A, 0xFF234A2B, 0xFF55935F}, {0xFF8A3A3A, 0xFF551F1F, 0xFFA84E4E},
            {0xFF5A4A7A, 0xFF352A4D, 0xFF73619A}, {0xFF3A3A3F, 0xFF1E1E22, 0xFF55555C}};

    public static int theme, cover;
    public static boolean flat;
    public static int PAPER, PAPER_EDGE, RULE, BUTTON, HOVER, SELECT, TEXT, FADED, ACCENT, ON_ACCENT, DANGER,
            GOLD, ON_GOLD, CREAM, HEAD, STITCH, SHADE;
    private static int lea, lig, dar;

    static { apply(0, 0); }

    public static void apply(int t, int c) {
        theme = Math.floorMod(t, COUNT);
        cover = Math.floorMod(c, COVERS.length);
        int[] p = P[theme];
        PAPER = p[0]; PAPER_EDGE = p[1]; RULE = p[2]; BUTTON = p[3]; HOVER = p[4]; SELECT = p[5];
        TEXT = p[6]; FADED = p[7]; ACCENT = p[8]; ON_ACCENT = p[9]; DANGER = p[10];
        GOLD = p[11]; CREAM = p[16]; HEAD = p[17]; STITCH = p[18]; SHADE = p[19];
        if (theme == 0) { lea = COVERS[cover][0]; dar = COVERS[cover][1]; lig = COVERS[cover][2]; ON_GOLD = dar; }
        else { lea = p[13]; lig = p[14]; dar = p[15]; ON_GOLD = p[12]; }
        flat = FLAT[theme];
    }

    public static int leather() { return lea; }
    public static int dark() { return dar; }
    public static int light() { return lig; }
    /** Рамка вокруг всплывающих окон: у плоских тем тонкий край вместо кожи. */
    public static int frame() { return flat ? PAPER_EDGE : lea; }

    public static final int[] TABS = {0xFFB8433A, 0xFF35719E, 0xFF4C8548, 0xFFC08A22, 0xFF78508F};
    public static final int[] PRIORITY = {0x00000000, 0xFF4C9A48, 0xFFE09A18, 0xFFC9362B};
}

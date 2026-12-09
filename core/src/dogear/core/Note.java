package dogear.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Note {
    public String title = "";
    public int color;
    public boolean quick;   // блокнот быстрых заметок
    public boolean auto;    // журнал мира: места и смерти пишутся сами
    public List<String> seen = new ArrayList<>();   // уже записанные места журнала
    public boolean bookmark, draft, numbered, pinned, collapsed;
    public int x = 8, y = 40, w = 110, h = 70;
    public float scale = 0.75f;
    public int alpha = 2;
    public List<Line> lines = new ArrayList<>();

    /** Сортировка по приоритету: пункт переезжает вместе с подпунктами, выполненные вниз. */
    public void sort() {
        List<List<Line>> blocks = new ArrayList<>();
        for (Line l : lines) {
            if (l.indent == 0 || blocks.isEmpty()) blocks.add(new ArrayList<>());
            blocks.get(blocks.size() - 1).add(l);
        }
        blocks.sort(Comparator.<List<Line>>comparingInt(b -> b.get(0).done ? 1 : 0)
                .thenComparingInt(b -> -b.get(0).priority));
        lines.clear();
        blocks.forEach(lines::addAll);
    }

    public String number(int index) {
        int[] n = new int[3];
        for (int i = 0; i <= index; i++) {
            int d = lines.get(i).indent;
            n[d]++;
            for (int j = d + 1; j < 3; j++) n[j] = 0;
        }
        StringBuilder s = new StringBuilder();
        for (int j = 0; j <= lines.get(index).indent; j++) s.append(Math.max(1, n[j])).append('.');
        return s.toString();
    }

    public int doneCount() {
        int c = 0;
        for (Line l : lines) if (l.done) c++;
        return c;
    }

    /** Весь блокнот текстом: чтобы отправить другу или вставить в чат. */
    public String toText() {
        StringBuilder sb = new StringBuilder(title).append('\n');
        for (Line l : lines) {
            for (int i = 0; i < l.indent; i++) sb.append("  ");
            sb.append(l.done ? "[x] " : "[ ] ").append(l.text).append('\n');
        }
        return sb.toString();
    }

    void fix() {
        if (seen == null) seen = new ArrayList<>();
        if (title == null) title = "";
        if (lines == null) lines = new ArrayList<>();
        lines.removeIf(l -> l == null);
        for (Line l : lines) {
            if (l.text == null) l.text = "";
            l.indent = Math.max(0, Math.min(2, l.indent));
            l.priority = Math.max(0, Math.min(3, l.priority));
            if (l.item != null && (l.item.isEmpty() || l.goal <= 0)) { l.item = null; l.goal = 0; }
            l.goal = Math.min(l.goal, 99999);
            l.have = -1;
        }
        w = Math.max(60, w);
        h = Math.max(30, h);
        scale = Math.max(0.5f, Math.min(1.5f, scale));
        alpha = Math.floorMod(alpha, 4);
        color = Math.floorMod(color, Theme.TABS.length);
    }
}

package dogear.core;

public class Line {
    public String text = "";
    public boolean done;
    public int priority;   // 0 нет, 1 низкий, 2 средний, 3 высокий
    public int indent;     // 0..2
    public String item;    // id предмета, если это цель по предметам
    public int goal;       // сколько нужно собрать
    public transient int have = -1;   // сколько есть сейчас (считается в игре, не сохраняется)

    public Line() {}
    public Line(String text) { this.text = text; }
}

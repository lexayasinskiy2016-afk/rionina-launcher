package dev.lumen.core;

/** Функция-кнопка: нажатие или клавиша выполняет действие, включённой она не остаётся. */
public abstract class Action extends Module {
    protected Action(String n, Category c, String d) { super(n, c, d); }
    protected abstract void run();
    @Override public void toggle() { run(); }
    @Override public void set(boolean v) {}
}

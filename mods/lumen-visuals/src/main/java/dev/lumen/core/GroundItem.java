package dev.lumen.core;

/** Дополнительные данные состояния рендера предмета (реализует миксин). */
public interface GroundItem {
    void lumen$ground(boolean v);
    boolean lumen$ground();
}

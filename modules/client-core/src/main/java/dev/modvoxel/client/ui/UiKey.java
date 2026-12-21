package dev.modvoxel.client.ui;

/** 通过 UI 控件和焦点遍历理解的与平台无关的逻辑键。 */
public enum UiKey {
    TAB,
    ESCAPE,
    ENTER,
    SPACE,
    UP,
    DOWN,
    LEFT,
    RIGHT,
    BACKSPACE,
    DELETE,
    HOME,
    END,
    PAGE_UP,
    PAGE_DOWN,
    /** 任何没有专用 UI 语义的键（字母、功能键、键绑定捕获）。 */
    OTHER
}

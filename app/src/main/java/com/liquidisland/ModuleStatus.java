package com.liquidisland;

/** Hooked to return true when the module is loaded by LSPosed. */
public class ModuleStatus {
    public static boolean isActive() { return false; }
}

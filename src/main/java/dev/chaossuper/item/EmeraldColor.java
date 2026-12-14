package dev.chaossuper.item;

import net.minecraft.util.Formatting;

/** The seven Chaos Emeralds. */
public enum EmeraldColor {
    GREEN("green", 0x2EE85A, Formatting.GREEN),
    RED("red", 0xF0313C, Formatting.RED),
    BLUE("blue", 0x2F6BFF, Formatting.BLUE),
    YELLOW("yellow", 0xFFE02E, Formatting.YELLOW),
    CYAN("cyan", 0x38F2F2, Formatting.AQUA),
    PURPLE("purple", 0xB045F5, Formatting.LIGHT_PURPLE),
    WHITE("white", 0xE8EEF4, Formatting.WHITE);

    public final String name;
    public final int rgb;
    public final Formatting formatting;

    EmeraldColor(String name, int rgb, Formatting formatting) {
        this.name = name;
        this.rgb = rgb;
        this.formatting = formatting;
    }

    public float r() { return ((rgb >> 16) & 0xFF) / 255f; }
    public float g() { return ((rgb >> 8) & 0xFF) / 255f; }
    public float b() { return (rgb & 0xFF) / 255f; }
}

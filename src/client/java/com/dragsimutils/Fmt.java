package com.dragsimutils;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.TextColor;

public final class Fmt {
    private static final String CODES = "0123456789abcdefklmnor";

    private Fmt() {
    }

    public static boolean isColor(ChatFormatting f) {
        return f != null && f.ordinal() < 16;
    }

    public static Integer getColor(ChatFormatting f) {
        if (!isColor(f)) return null;
        TextColor c = TextColor.fromLegacyFormat(f);
        return c == null ? null : c.getValue();
    }

    public static char getChar(ChatFormatting f) {
        return CODES.charAt(f.ordinal());
    }
}

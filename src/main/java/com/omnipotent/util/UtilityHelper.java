package com.omnipotent.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

public final class UtilityHelper {

    // 16 rainbow colors cycling infinitely
    private static final ChatFormatting[] RAINBOW = {
            ChatFormatting.DARK_RED,    ChatFormatting.RED,
            ChatFormatting.GOLD,        ChatFormatting.YELLOW,
            ChatFormatting.DARK_GREEN,  ChatFormatting.GREEN,
            ChatFormatting.AQUA,        ChatFormatting.DARK_AQUA,
            ChatFormatting.DARK_BLUE,   ChatFormatting.BLUE,
            ChatFormatting.LIGHT_PURPLE,ChatFormatting.DARK_PURPLE,
            ChatFormatting.WHITE,       ChatFormatting.GRAY,
            ChatFormatting.DARK_GRAY,   ChatFormatting.BLACK
    };

    private UtilityHelper() {}

    public static boolean isPlayer(@Nullable Entity entity) {
        return entity instanceof Player;
    }

    public static boolean injectMixinIsCallerMinecraftOrForgeClass() {
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        if (stack.length > 4)
            return isMinecraftOrOmnipotentClass(stack[4].getClassName());
        return true;
    }

    private static boolean isMinecraftOrOmnipotentClass(String className) {
        return className.startsWith("net.minecraft")
                || className.startsWith("net.minecraftforge")
                || className.startsWith("com.omnipotent");
    }

    /**
     * Rainbow color cycling — each character shifts through the rainbow over time.
     */
    public static Component coloringRainbow(String text, double delay) {
        var result = net.minecraft.network.chat.Component.empty();
        int offset = (int) Math.floor((System.currentTimeMillis() & 16383L) / Math.max(delay, 0.001)) % RAINBOW.length;
        for (int i = 0; i < text.length(); i++) {
            int colorIdx = (i + RAINBOW.length - offset) % RAINBOW.length;
            result.append(Component.literal(String.valueOf(text.charAt(i)))
                    .withStyle(RAINBOW[colorIdx]));
        }
        return result;
    }
}

package com.omnipotent.client.event;

import com.omnipotent.common.item.Kaia;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

import static com.omnipotent.util.KaiaConstantsNbt.ownerName;

/**
 * Client-side tooltip handler for Kaia — ported exactly from 1.12.2 KaiaToolTip.
 * Intercepts placeholder strings and replaces them with styled, animated content.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(value = Dist.CLIENT, modid = com.omnipotent.Omnipotent.MODID)
public class KaiaToolTip {

    private static int tick = 0;
    private static int curColor = 0;
    private static int tickForNameItemKaia = 3;
    private static int currentColorForNameItemKaia = 0;

    private static final ChatFormatting[] COLORS = {
            ChatFormatting.YELLOW, ChatFormatting.GOLD, ChatFormatting.AQUA,
            ChatFormatting.BLUE, ChatFormatting.RED, ChatFormatting.GREEN,
            ChatFormatting.LIGHT_PURPLE
    };
    private static final ChatFormatting[] COLORS2 = {
            ChatFormatting.WHITE, ChatFormatting.WHITE, ChatFormatting.WHITE,
            ChatFormatting.GOLD, ChatFormatting.GOLD, ChatFormatting.GOLD,
            ChatFormatting.GOLD
    };

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof Kaia)) return;

        Player player = event.getEntity();
        List<Component> tooltip = event.getToolTip();
        String lang = Minecraft.getInstance().getLanguageManager().getSelected();

        // Resolved localized attribute names for matching tooltip lines
        String attackDamageName = Component.translatable("attribute.name.generic.attack_damage").getString();
        String attackSpeedName = Component.translatable("attribute.name.generic.attack_speed").getString();

        for (int i = 0; i < tooltip.size(); i++) {
            Component comp = tooltip.get(i);
            String text = comp.getString();

            if (text.endsWith("donoverdadeiro")) {
                tooltip.set(i, buildTrueOwnerLine(lang));
            } else if (text.endsWith("dono") && stack.getTag() != null) {
                tooltip.set(i, buildCurrentOwnerLine(stack, player, lang));
            } else if (text.contains(attackDamageName) || text.contains("Attack Damage")) {
                tooltip.set(i, buildUnintelligible("kaia.damage"));
            } else if (text.contains(attackSpeedName) || text.contains("Attack Speed")) {
                tooltip.set(i, buildUnintelligible("kaia.speed"));
            } else if (i == 0) {
                // First line = item name; replace with styled version
                tooltip.set(i, buildNameLine(stack, player));
            }
        }
    }

    private static Component buildTrueOwnerLine(String lang) {
        String label = lang.startsWith("pt_") ? "Verdadeiro Dono: " : "True Owner: ";
        return buildColored(label + "gamerYToffi", COLORS, curColor);
    }

    private static Component buildCurrentOwnerLine(ItemStack stack, Player player, String lang) {
        String name = stack.getTag() != null ? stack.getTag().getString(ownerName) : "???";
        if (player != null && player.getName().getString().equals("gamerYToffi")) {
            if (name.equals("gamerYToffi")) {
                return Component.empty(); // hide for true owner
            }
        }
        String label = lang.startsWith("pt_") ? "Dono Atual: " : "Current Owner: ";
        return buildColored(label + name, COLORS2, curColor);
    }

    private static Component buildUnintelligible(String key) {
        String word = Component.translatable(key).getString();
        return buildColored(word, COLORS, curColor);
    }

    private static Component buildNameLine(ItemStack stack, Player player) {
        String name = stack.getTag() != null ? stack.getTag().getString(ownerName) : "";
        boolean isTrueForm = player != null && name.equals("gamerYToffi");

        if (isTrueForm) {
            String lang = Minecraft.getInstance().getLanguageManager().getSelected();
            return buildTrueFormName(lang);
        } else {
            // 1.12.2 used i*50 multiplier so adjacent chars have very different colors
            MutableComponent result = Component.empty();
            String str = "Kaia";
            for (int i = 0; i < str.length(); i++) {
                int idx = (currentColorForNameItemKaia + (i * 50)) % COLORS.length;
                result.append(Component.literal(String.valueOf(str.charAt(i))).withStyle(COLORS[idx]));
            }
            return result;
        }
    }

    private static Component buildTrueFormName(String lang) {
        MutableComponent result = Component.empty();
        String prefix = "Kaia ";
        for (int i = 0; i < prefix.length(); i++) {
            int idx = (currentColorForNameItemKaia + (i * 50)) % COLORS.length;
            result.append(Component.literal(String.valueOf(prefix.charAt(i))).withStyle(COLORS[idx]));
        }
        // Original: EN = "THE TRUE FORM", pt_br/pt_pt = "THE VERDADEIRA FORMA"
        boolean ptLocale = lang.startsWith("pt_");
        String suffix = ptLocale ? "THE VERDADEIRA FORMA" : "THE TRUE FORM";
        int baseIdx = currentColorForNameItemKaia % COLORS.length;
        for (int i = 0; i < suffix.length(); i++) {
            result.append(Component.literal(String.valueOf(suffix.charAt(i))).withStyle(COLORS[baseIdx]));
        }
        return result;
    }

    private static Component buildColored(String text, ChatFormatting[] palette, int offset) {
        MutableComponent result = Component.empty();
        for (int i = 0; i < text.length(); i++) {
            int idx = (offset + i) % palette.length;
            result.append(Component.literal(String.valueOf(text.charAt(i))).withStyle(palette[idx]));
        }
        return result;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;

        if (++tick >= 3) {
            tick = 0;
            if (--curColor < 0) curColor = COLORS.length - 1;
        }
        if (++tickForNameItemKaia > 1) {
            tickForNameItemKaia = 0;
            if (--currentColorForNameItemKaia < 0) currentColorForNameItemKaia = COLORS.length - 5;
        }
    }
}

package com.omnipotent.client.event;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtNumberValues;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.awt.Color;

/**
 * Port of 1.12.2 MixinGuiUtils.drawHoveringText @Overwrite.
 *
 * Changes tooltip border/background colors based on context:
 *   - Kaia item with optionOfColor=1: semi-transparent rainbow background + rainbow border
 *   - Kaia item with optionOfColor=2: dark standard background + rainbow border
 *   - Kaia item with optionOfColor=3: solid rainbow background + rainbow border
 *   - Kaia item with optionOfColor=0 or player holding Kaia: gray→magenta border, blue bg
 *   - Other items, no Kaia: vanilla colors (unchanged)
 *
 * Rainbow cycles through 42 colors (7 each: yellow, cyan, blue, red, green, magenta),
 * advancing the index each time a Kaia tooltip renders.
 */
@OnlyIn(Dist.CLIENT)
public class KaiaTooltipEvent {

    private static final int[] COLORS = {
        Color.YELLOW.getRGB(),  Color.YELLOW.getRGB(),  Color.YELLOW.getRGB(),
        Color.YELLOW.getRGB(),  Color.YELLOW.getRGB(),  Color.YELLOW.getRGB(),  Color.YELLOW.getRGB(),
        Color.CYAN.getRGB(),    Color.CYAN.getRGB(),    Color.CYAN.getRGB(),
        Color.CYAN.getRGB(),    Color.CYAN.getRGB(),    Color.CYAN.getRGB(),    Color.CYAN.getRGB(),
        Color.BLUE.getRGB(),    Color.BLUE.getRGB(),    Color.BLUE.getRGB(),
        Color.BLUE.getRGB(),    Color.BLUE.getRGB(),    Color.BLUE.getRGB(),    Color.BLUE.getRGB(),
        Color.RED.getRGB(),     Color.RED.getRGB(),     Color.RED.getRGB(),
        Color.RED.getRGB(),     Color.RED.getRGB(),     Color.RED.getRGB(),     Color.RED.getRGB(),
        Color.GREEN.getRGB(),   Color.GREEN.getRGB(),   Color.GREEN.getRGB(),
        Color.GREEN.getRGB(),   Color.GREEN.getRGB(),   Color.GREEN.getRGB(),   Color.GREEN.getRGB(),
        Color.MAGENTA.getRGB(), Color.MAGENTA.getRGB(), Color.MAGENTA.getRGB(),
        Color.MAGENTA.getRGB(), Color.MAGENTA.getRGB(), Color.MAGENTA.getRGB(), Color.MAGENTA.getRGB(),
    };
    private static int curColorIndex = 0;

    @SubscribeEvent
    public void onTooltipColor(RenderTooltipEvent.Color event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        ItemStack stack = event.getItemStack();

        if (stack.getItem() instanceof Kaia) {
            int option = stack.hasTag() ? stack.getTag().getInt(NbtNumberValues.optionOfColor.getValue()) : 0;
            int curColor = COLORS[curColorIndex];
            int nextColor = COLORS[(curColorIndex + 1) % COLORS.length];
            curColorIndex = (curColorIndex + 1) % COLORS.length;

            switch (option) {
                case 1 -> {
                    // Semi-transparent background tinted with current rainbow color
                    event.setBackground((curColor & 0xFFFFFF) | 0x20000000);
                    event.setBorderStart(curColor);
                    event.setBorderEnd(nextColor);
                }
                case 2 -> {
                    // Standard dark background, rainbow border
                    event.setBorderStart(curColor);
                    event.setBorderEnd(nextColor);
                }
                case 3 -> {
                    // Solid rainbow background + rainbow border
                    event.setBackground(nextColor);
                    event.setBorderStart(curColor);
                    event.setBorderEnd(nextColor);
                }
                default -> applyHoldingKaiaColors(event, mc);
            }
        } else if (KaiaUtil.withKaiaMainHand(mc.player) && mc.screen == null) {
            applyHoldingKaiaColors(event, mc);
        }
    }

    private static void applyHoldingKaiaColors(RenderTooltipEvent.Color event, Minecraft mc) {
        if (KaiaUtil.withKaiaMainHand(mc.player) && mc.screen == null) {
            event.setBackground(0x200020FF);
            event.setBorderStart(Color.GRAY.getRGB());
            event.setBorderEnd(Color.MAGENTA.getRGB());
        }
    }
}

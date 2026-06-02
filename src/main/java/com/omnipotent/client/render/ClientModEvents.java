package com.omnipotent.client.render;

import com.omnipotent.Omnipotent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Omnipotent.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientModEvents {

    @SubscribeEvent
    public static void onRegisterItemDecorations(RegisterItemDecorationsEvent event) {
        event.register(Omnipotent.KAIA.get(), KaiaItemDecorator.INSTANCE);
    }

    @SubscribeEvent
    public static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Omnipotent.CUSTOM_LIGHTNING.get(), RainbowLightningRenderer::new);
        event.registerEntityRenderer(Omnipotent.KAIA_ENTITY.get(), RenderKaia::new);
    }
}

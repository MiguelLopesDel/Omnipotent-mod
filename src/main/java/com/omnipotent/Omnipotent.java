package com.omnipotent;

import com.mojang.logging.LogUtils;
import com.omnipotent.common.container.ModMenuTypes;
import com.omnipotent.common.entity.KaiaEntity;
import com.omnipotent.common.event.EntityEvent;
import com.omnipotent.common.event.SealedDimensionEvents;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

@Mod(Omnipotent.MODID)
public class Omnipotent {
    public static final String MODID = "omnipotent";
    public static final String OMNIPOTENT_NAME = "Omnipotent Mod";
    public static final Logger LOGGER = LogUtils.getLogger();

    // === Dimension key ===

    public static final ResourceKey<Level> SEALED_LEVEL =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(MODID, "sealed"));

    // === Registries ===

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // === Items ===

    public static final RegistryObject<Item> KAIA =
            ITEMS.register("kaia", Kaia::new);

    // === Entities ===

    public static final RegistryObject<EntityType<KaiaEntity>> KAIA_ENTITY =
            ENTITY_TYPES.register("kaia",
                    () -> EntityType.Builder.<KaiaEntity>of(KaiaEntity::new, MobCategory.MISC)
                            .sized(0.6f, 0.8f)
                            .clientTrackingRange(16)  // 1.12.2: tracker(256 blocks) → 256÷16 = 16 chunks
                            .updateInterval(1)         // 1.12.2: updateFrequency=1
                            .build("kaia"));

    public static final RegistryObject<EntityType<com.omnipotent.common.entity.CustomLightningBolt>> CUSTOM_LIGHTNING =
            ENTITY_TYPES.register("custom_lightning",
                    () -> EntityType.Builder
                            .<com.omnipotent.common.entity.CustomLightningBolt>of(
                                    com.omnipotent.common.entity.CustomLightningBolt::new, MobCategory.MISC)
                            .sized(0f, 0f)
                            .clientTrackingRange(4)   // 1.12.2: tracker(64 blocks) → 64÷16 = 4 chunks
                            .updateInterval(1)         // 1.12.2: updateFrequency=1
                            .build("custom_lightning"));

    // === Creative Tab ===

    public static final RegistryObject<CreativeModeTab> KAIA_TAB =
            CREATIVE_TABS.register("omnipotent", () -> CreativeModeTab.builder()
                    .title(Component.literal(OMNIPOTENT_NAME))
                    .icon(() -> new ItemStack(KAIA.get()))
                    .displayItems((params, output) -> output.accept(KAIA.get()))
                    .build());

    // === Constructor ===

    public Omnipotent() {
        LOGGER.info("Omnipotent mod loading...");
        com.omnipotent.util.OmniLog.dev("OmniLog active — debug logging enabled");

        IEventBus modEventBus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();

        ITEMS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        ModMenuTypes.MENU_TYPES.register(modEventBus);

        // Network channel
        NetworkRegister.register();

        // Client setup event (register screens after DeferredRegister resolves)
        modEventBus.addListener(this::clientSetup);

        // Event handlers
        MinecraftForge.EVENT_BUS.register(new EntityEvent());
        MinecraftForge.EVENT_BUS.register(new com.omnipotent.util.player.PlayerData());
        MinecraftForge.EVENT_BUS.register(new com.omnipotent.common.event.MiningEvent());
        MinecraftForge.EVENT_BUS.register(new com.omnipotent.util.TickScheduler());
        MinecraftForge.EVENT_BUS.register(new SealedDimensionEvents());
        MinecraftForge.EVENT_BUS.register(new com.omnipotent.common.event.SpawnControlEvent());
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            MinecraftForge.EVENT_BUS.register(new com.omnipotent.client.event.ClientEvent());
            MinecraftForge.EVENT_BUS.register(new com.omnipotent.client.event.EventPlayerNameFormat());
            MinecraftForge.EVENT_BUS.register(new com.omnipotent.client.event.KaiaTooltipEvent());
        });

        LOGGER.info("Omnipotent mod loaded.");
    }

    private void clientSetup(FMLClientSetupEvent event) {
        net.minecraft.client.gui.screens.MenuScreens.register(
                ModMenuTypes.KAIA_CONTAINER.get(),
                com.omnipotent.client.gui.KaiaBackpackScreen::new);
    }
}

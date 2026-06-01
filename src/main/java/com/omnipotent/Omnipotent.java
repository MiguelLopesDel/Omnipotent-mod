package com.omnipotent;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.omnipotent.common.container.ModMenuTypes;
import com.omnipotent.common.dimension.SealedChunkGenerator;
import com.omnipotent.common.entity.KaiaEntity;
import com.omnipotent.common.event.EntityEvent;
import com.omnipotent.common.event.SealedDimensionEvents;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.common.network.NetworkRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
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
    public static final String NAME = "Omnipotent Mod";
    public static final Logger LOGGER = LogUtils.getLogger();

    // === Dimension key ===

    public static final ResourceKey<Level> SEALED_LEVEL =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(MODID, "sealed"));

    // === Registries ===

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    public static final DeferredRegister<Codec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(BuiltInRegistries.CHUNK_GENERATOR.key(), MODID);

    // === Items ===

    public static final RegistryObject<Item> KAIA =
            ITEMS.register("kaia", Kaia::new);

    // === Entities ===

    public static final RegistryObject<EntityType<KaiaEntity>> KAIA_ENTITY =
            ENTITY_TYPES.register("kaia",
                    () -> EntityType.Builder.<KaiaEntity>of(KaiaEntity::new, MobCategory.MISC)
                            .sized(0.6f, 0.8f)
                            .clientTrackingRange(4)
                            .updateInterval(1)
                            .build("kaia"));

    // === Chunk generators ===

    public static final RegistryObject<Codec<? extends ChunkGenerator>> SEALED_GENERATOR_CODEC =
            CHUNK_GENERATORS.register("sealed", () -> SealedChunkGenerator.CODEC);

    // === Constructor ===

    public Omnipotent() {
        LOGGER.info("Omnipotent mod loading...");

        IEventBus modEventBus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();

        ITEMS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        CHUNK_GENERATORS.register(modEventBus);
        ModMenuTypes.MENU_TYPES.register(modEventBus);

        // Network channel
        NetworkRegister.register();

        // Add items to creative tabs
        modEventBus.addListener(this::addCreative);

        // Client setup event (register screens after DeferredRegister resolves)
        modEventBus.addListener(this::clientSetup);

        // Event handlers
        MinecraftForge.EVENT_BUS.register(new EntityEvent());
        MinecraftForge.EVENT_BUS.register(new com.omnipotent.common.event.MiningEvent());
        MinecraftForge.EVENT_BUS.register(new SealedDimensionEvents());
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> MinecraftForge.EVENT_BUS.register(new com.omnipotent.client.event.ClientEvent()));

        LOGGER.info("Omnipotent mod loaded.");
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(KAIA.get());
        }
    }

    private void clientSetup(FMLClientSetupEvent event) {
        net.minecraft.client.gui.screens.MenuScreens.register(
                ModMenuTypes.KAIA_CONTAINER.get(),
                com.omnipotent.client.gui.KaiaBackpackScreen::new);
    }
}

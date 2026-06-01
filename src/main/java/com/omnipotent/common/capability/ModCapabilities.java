package com.omnipotent.common.capability;

import com.omnipotent.Omnipotent;
import com.omnipotent.common.capability.kaiacap.IKaiaBrand;
import com.omnipotent.common.capability.kaiacap.KaiaBrandItems;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = Omnipotent.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModCapabilities {

    // ---- Capability tokens ----

    public static final Capability<IKaiaBrand>      KAIA_BRAND       = CapabilityManager.get(new CapabilityToken<>() {});
    public static final Capability<IBlockMode>      BLOCK_MODE       = CapabilityManager.get(new CapabilityToken<>() {});
    public static final Capability<IAntiEntitySpawn> ANTI_SPAWN      = CapabilityManager.get(new CapabilityToken<>() {});
    public static final Capability<IUnbanEntities>  UNBAN_ENTITIES   = CapabilityManager.get(new CapabilityToken<>() {});

    // ---- ResourceLocation keys for attachment ----

    public static final ResourceLocation KEY_KAIA_BRAND   = new ResourceLocation(Omnipotent.MODID, "kaia_brand");
    public static final ResourceLocation KEY_BLOCK_MODE   = new ResourceLocation(Omnipotent.MODID, "block_mode");
    public static final ResourceLocation KEY_ANTI_SPAWN   = new ResourceLocation(Omnipotent.MODID, "anti_spawn");
    public static final ResourceLocation KEY_UNBAN        = new ResourceLocation(Omnipotent.MODID, "unban_entities");

    // ---- Registration ----

    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.register(IKaiaBrand.class);
        event.register(IBlockMode.class);
        event.register(IAntiEntitySpawn.class);
        event.register(IUnbanEntities.class);
    }

    // ---- Attachment ----

    @Mod.EventBusSubscriber(modid = Omnipotent.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static class Attachments {

        /** Attach KAIA_BRAND and BLOCK_MODE to every Player entity. */
        @SubscribeEvent
        public static void onAttachEntity(AttachCapabilitiesEvent<Entity> event) {
            if (!(event.getObject() instanceof Player)) return;
            event.addCapability(KEY_KAIA_BRAND, new KaiaBrandProvider()); // serializable — persists through death
            event.addCapability(KEY_BLOCK_MODE,  new SimpleProvider<>(BLOCK_MODE,  new BlockModePlayer()));
        }

        /** Attach ANTI_SPAWN and UNBAN_ENTITIES to every server Level. */
        @SubscribeEvent
        public static void onAttachLevel(AttachCapabilitiesEvent<Level> event) {
            if (event.getObject().isClientSide()) return;
            event.addCapability(KEY_ANTI_SPAWN, new SimpleProvider<>(ANTI_SPAWN, new AntiEntitySpawn()));
            event.addCapability(KEY_UNBAN,      new SimpleProvider<>(UNBAN_ENTITIES, new UnbanEntities()));
        }
    }

    // ---- Generic simple provider (no serialization needed for in-memory caps) ----

    public static class SimpleProvider<T> implements ICapabilityProvider {
        private final Capability<T> cap;
        private final T instance;
        private final LazyOptional<T> opt;

        public SimpleProvider(Capability<T> cap, T instance) {
            this.cap      = cap;
            this.instance = instance;
            this.opt      = LazyOptional.of(() -> instance);
        }

        @Nonnull @Override
        public <C> LazyOptional<C> getCapability(@Nonnull Capability<C> query, @Nullable Direction side) {
            return cap.orEmpty(query, opt);
        }
    }

    // ---- Serializable provider for KaiaBrand (persists across respawn/death) ----

    public static class KaiaBrandProvider implements ICapabilityProvider, ICapabilitySerializable<CompoundTag> {
        private final KaiaBrandItems impl = new KaiaBrandItems();
        private final LazyOptional<IKaiaBrand> opt = LazyOptional.of(() -> impl);

        @Nonnull @Override
        public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> query, @Nullable Direction side) {
            return KAIA_BRAND.orEmpty(query, opt);
        }

        @Override public CompoundTag serializeNBT()               { return impl.serializeNBT(); }
        @Override public void        deserializeNBT(CompoundTag t){ impl.deserializeNBT(t); }
    }
}

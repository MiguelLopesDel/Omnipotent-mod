# Plano de Port 1.12.2 → 1.20.1

Cada item é um arquivo da 1.12.2. Marcamos `[x]` quando concluímos a análise/decisão/port daquele arquivo.

**Legenda de status:**
- `✅ portado` — existe equivalente funcional na 1.20.1
- `🔄 parcial` — existe mas faltam partes
- `❌ faltando` — não portado, precisa de ação
- `🗑️ descartado` — não necessário na 1.20.1 (API removida, substituída por datapack, etc.)
- `🔀 fundido` — lógica absorvida em outro arquivo existente

---

## Core / Entry Point

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `Config.java` | ✅ portado | `ServerConfig.java` | Portado como JSON via Gson. Mantida persistência server-level + getHealth/getMaxHealth=0 para banidos. |
| `ConfigEarlyMixins.java` | 🗑️ descartado | `omnipotent.mixins.json` | IEarlyMixinLoader — substituído pelo arquivo JSON de mixin config |
| `ConfigModsMixins.java` | 🗑️ descartado | `omnipotent.mixins.json` | ILateMixinLoader — mesmo caso |
| `IMixinPluginMod.java` | ❌ faltando | — | Lógica: se HammerCore presente → usar MixinRenderItemHammerLib em vez de MixinRenderItem. HammerCore TEM versão 1.20.1, mas não foi avaliado se o conflito com MixinRenderItem ainda existe. Avaliar depois de integrar HammerCore como dependência. |
| `Omnipotent.java` | ✅ portado | `Omnipotent.java` | — |
| `OmnipotentTab.java` | 🔀 fundido | `Omnipotent.java` | `CreativeModeTab` via `DeferredRegister` em vez de classe separada |

---

## Accessors / Interfaces Injetadas

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `acessor/IEntity.java` | ✅ portado | `acessor/IEntity.java` | — |
| `acessor/IEntityLightningBoltAcessor.java` | 🗑️ descartado | — | Substituído por CustomLightningBolt entity + RainbowLightningRenderer em 1.20.1; accessor de lightningState/boltLivingTime/effectOnly não é mais necessário |
| `acessor/IEntityLivingBase.java` | 🔄 parcial | `acessor/IEntityLivingBase.java` | Falta: `isLoliDead`, `loliDeathTime`, `loliCool` (integração CrazyMonsters) |
| `acessor/IEntityLivingBaseAcessor.java` | ✅ portado | `acessor/IEntityLivingBaseAcessor.java` | `setlastDamageSource` + `setlastDamageStamp`; `setRecentlyHit` substituído por `creditKillToPlayer` |
| `acessor/IEntityPlayer.java` | ✅ portado | `acessor/IEntityPlayer.java` | — |
| `acessor/IGuiTextFieldAcessor.java` | 🗑️ descartado | — | `EditBox.setTextColor()` é público em 1.20.1; accessor desnecessário |
| `acessor/IMinecraftAcessor.java` | 🗑️ descartado | — | `Minecraft.getInstance().getModelManager()` é público em 1.20.1 |

---

## Client — Proxy / Render

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `client/ClientProxy.java` | 🔀 fundido | `client/render/ClientModEvents.java` | @SidedProxy removido; lógica em eventos `@Mod.EventBusSubscriber(Dist.CLIENT)` |
| `client/render/RenderCustomLightningBolt.java` | ✅ portado | `client/render/RainbowLightningRenderer.java` | Rainbow HSV (intencional); spawn count corrigido (~38 bolts); modo solid/fade via NBT `lightningBoltSolid` |
| `client/render/RenderKaia.java` | ✅ portado | `client/render/RenderKaia.java` | Registrado em `ClientModEvents`; rotação via quaternion para attack target; `setAttackTarget(null)` que existia no renderer da 1.12.2 era intencional (disparava volta ao modo orbital) — em 1.20.1 isso é feito server-side no `KaiaEntity.tick()` via `setAttackTargetId(-121212)` |
| `client/render/RenderTextures.java` | 🗑️ descartado | — | Bind de texturas manual; substituído por `ResourceLocation` e atlas automático |

---

## Client — Events

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `client/event/EventClient.java` | ✅ portado | `client/event/ClientEvent.java` | `onLeftClickEmpty` vinha de `KaiaEvent` na 1.12.2; priority LOWEST e check null-screen corrigidos |
| `client/event/EventInitTextures.java` | 🗑️ descartado | — | Registro de texturas automático em 1.20.1 |
| `client/event/EventPlayerNameFormat.java` | ✅ portado | `client/event/EventPlayerNameFormat.java` | Rainbow name para holders de Kaia; player local via KaiaUtil, outros via IEntityPlayer.renderSpecialName() (necessita broadcast S2C ao login) |
| `client/event/KaiaToolTip.java` | ✅ portado | `client/event/KaiaToolTip.java` | — |

---

## Client — GUI / Screens

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `client/gui/KaiaGui.java` | ✅ portado | `client/gui/KaiaConfigScreen.java` | Reimplementado com tabs de navegação, sealed ConfigEntry, detail panel; exclusões de flags internas preservadas |
| `client/gui/KaiaGuiAntiEntities.java` | ✅ portado | `client/gui/KaiaEntityBlacklistScreen.java` | 1.12.2 usava UUID de instâncias (feature nunca concluída, case comentado no packet); 1.20.1 usa entity type IDs — design intencional, mais funcional |
| `client/gui/KaiaGuiDimension.java` | ✅ portado | `client/gui/KaiaDimensionScreen.java` | — |
| `client/gui/KaiaGuiEnchantment.java` | ✅ portado | `client/gui/KaiaEnchantmentScreen.java` | — |
| `client/gui/KaiaPlayerGui.java` | ✅ portado | `client/gui/KaiaPlayerManagerScreen.java` | — |
| `client/gui/elementsmod/GuiButtonMod.java` | 🗑️ descartado | — | Vanilla `Button.builder()` cobre o caso |
| `client/gui/elementsmod/GuiScrollable.java` | 🔀 fundido | `client/gui/KaiaListScreen.java` | Base scrollable fundida em `KaiaListScreen`; `buildRows`/`renderEntries`/`mouseScrolled` substituem `addElements`/`renderElements`/`updateScrollOffset` |
| `client/gui/elementsmod/GuiTextFieldMod.java` | 🗑️ descartado | — | Substituído por `EditBox` vanilla com `setResponder()` |
| `client/gui/elementsmod/IScrollableGui.java` | 🔀 fundido | `client/gui/KaiaListScreen.java` | Interface fundida em `KaiaListScreen`; todos os métodos têm equivalente na base class |
| `client/gui/potion/KaiaGuiBlockPotion.java` | ✅ portado | `client/gui/KaiaBlockEffectsScreen.java` | — |
| `client/gui/potion/KaiaGuiPotionAddedAndRemove.java` | ✅ portado | `client/gui/KaiaPotionApplyScreen.java` | — |

---

## Client — Keys

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `client/key/GuiScreenKeyboardInputEvent.java` | ✅ portado | `client/key/KeyEventHandler.onScreenKeyPressed` | `ScreenEvent.KeyPressed.Pre` — G, Numpad2, J, F, Ctrl+H, Ctrl+P funcionam dentro de GUIs |
| `client/key/KeyEvent.java` | ✅ portado | `client/key/KeyEventHandler.java` | Ctrl+H (`moveAndBanItems`) e Ctrl+P (`banGuis`) implementados |
| `client/key/KeyInit.java` | ✅ portado | `client/key/ModKeybindings.java` | Keybinds de abrir GUI (L/O/K) removidos — essas GUIs são acessíveis via tela de Settings da Kaia |
| `client/key/KeyMod.java` | 🔀 fundido | `client/key/ModKeybindings.java` | Constantes de keybind fundidas |

---

## Common — Capabilities

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/capability/AntiEntityProvider.java` | 🔀 fundido | `ModCapabilities.SimpleProvider` | Provider/Storage unificados em 1.20.1 |
| `common/capability/AntiEntitySpawn.java` | 🔀 fundido | `common/capability/SpawnControl.java` | Fundido em ISpawnControl (deny list) |
| `common/capability/AntiEntityStorage.java` | 🗑️ descartado | — | `IStorage` removido em 1.20.1 |
| `common/capability/BlockModePlayer.java` | ✅ portado | `common/capability/BlockModePlayer.java` | — |
| `common/capability/BlockModeProvider.java` | 🔀 fundido | `ModCapabilities.SimpleProvider` | — |
| `common/capability/BlockModeStorage.java` | 🗑️ descartado | — | — |
| `common/capability/IAntiEntitySpawn.java` | 🔀 fundido | `common/capability/ISpawnControl.java` | Fundido em ISpawnControl com IUnbanEntities |
| `common/capability/IBlockMode.java` | ✅ portado | `common/capability/IBlockMode.java` | — |
| `common/capability/IUnbanEntities.java` | 🔀 fundido | `common/capability/ISpawnControl.java` | Fundido em ISpawnControl (protect list) |
| `common/capability/UnbanEntities.java` | 🔀 fundido | `common/capability/SpawnControl.java` | Fundido em SpawnControl (protect list) |
| `common/capability/UnbanEntitiesProvider.java` | 🔀 fundido | `ModCapabilities.SimpleProvider` | — |
| `common/capability/UnbanEntitiesStorage.java` | 🗑️ descartado | — | — |
| `common/capability/kaiacap/IKaiaBrand.java` | ✅ portado | `common/capability/kaiacap/IKaiaBrand.java` | — |
| `common/capability/kaiacap/KaiaBrandItems.java` | ✅ portado | `common/capability/kaiacap/KaiaBrandItems.java` | — |
| `common/capability/kaiacap/KaiaProvider.java` | 🔀 fundido | `ModCapabilities.SimpleProvider` | — |

---

## Common — Commands

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/command/CommandOmni.java` | ✅ portado | `common/command/CommandOmni.java` | — |

---

## Common — Damage

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/damage/AbsoluteOfCreatorDamage.java` | ✅ portado | `common/damage/AbsoluteOfCreatorDamage.java` | — |

---

## Common — Dimension

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/dimension/BiomeProviderCustom.java` | 🔀 fundido | `data/omnipotent/dimension/sealed.json` | Biome via datapack |
| `common/dimension/ChunkProviderModded.java` | 🔄 parcial | `common/dimension/SealedChunkGenerator.java` | Verificar se geração de terreno está equivalente |
| `common/dimension/GenLayerBiomesCustom.java` | 🗑️ descartado | — | GenLayer removido em 1.18+; substituído por datapack |
| `common/dimension/WorldProviderMod.java` | 🔀 fundido | `data/dimension_type/sealed.json` + `SealedDimensionEvents.java` | — |

---

## Common — Entity

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/entity/CustomLightningBolt.java` | ✅ portado | `common/entity/CustomLightningBolt.java` | — |
| `common/entity/KaiaEntity.java` | ✅ portado | `common/entity/KaiaEntity.java` | moveToTarget corrigido para absoluteAttackEntityFrom+onAbsoluteDeath direto (port fiel 1.12.2, sem killChoice) |

---

## Common — Events

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/event/AttachCapabilitiesEventWorldListener.java` | 🔀 fundido | `ModCapabilities.Attachments` | — |
| `common/event/EntityEvent.java` | 🔄 parcial | `common/event/EntityEvent.java` | Core events portados; verificar cada handler |
| `common/event/EntityStruckByLightningEventListener.java` | ❌ faltando | — | Handler de entidade atingida por raio; não portado |
| `common/event/EventInitItems.java` | 🔀 fundido | `Omnipotent.java` | `DeferredRegister` no Omnipotent |
| `common/event/KaiaEvent.java` | ❌ faltando | — | Eventos específicos da Kaia (right-click block/item); verificar o que foi absorvido |
| `common/event/LivingSpawnEventCheckSpawnListener.java` | ✅ portado | `common/event/SpawnControlEvent.java` | — |
| `common/event/LivingSpawnEventSpecialSpawnListener.java` | ✅ portado | `common/event/SpawnControlEvent.java` | — |
| `common/event/PlayerLoggedInEventHandler.java` | 🗑️ descartado | — | `syncWithServer` enviava `PlayerSyncPacket`; em 1.20.1 `KAIA_BRAND` é server-side only, nenhum código cliente lê essa capability — sync desnecessário |
| `common/event/onPlayerRightClickBlockEventListener.java` | 🗑️ descartado | — | Arquivo inteiramente comentado na 1.12.2 — nunca implementado; não existe equivalente |

---

## Common — GUI / Container

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/gui/GuiHandler.java` | 🗑️ descartado | `common/container/ModMenuTypes.java` | `IGuiHandler` removido; substituído por `MenuProvider` + `MenuType` |
| `common/integration/OmniJei.java` | ✅ portado | `integration/OmniJei.java` | — |

---

## Common — Mixins (Server/Common)

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `mixin/MixinCommandBanIp.java` | ✅ portado | `MixinBanIpCommands.java` | — |
| `mixin/MixinCommandBanPlayer.java` | ✅ portado | `MixinBanPlayerCommands.java` | — |
| `mixin/MixinCommandGive.java` | ✅ portado | `MixinGiveCommand.java` | — |
| `mixin/MixinContainer.java` | 🗑️ descartado | — | Arquivo inteiramente comentado na 1.12.2 — nunca implementado; atualizaria coordenadas de chunk no NBT ao clicar na Kaia |
| `mixin/MixinEntity.java` | ✅ portado | `MixinEntity.java` | setAbsoluteDead, kill(), fire, interactLiquid via pick(); setUUID e teleportTo comentados com TODO (possíveis bugs em 1.20.1); walkOnFluid removido (era inject errado) |
| `mixin/MixinEntityItem.java` | ✅ portado | `MixinItemEntity.java` | makeFakeItem — GiveCommand dropa EntityItem falso para animação de pickup após dar item com sucesso; sem o mixin, onEntityJoinLevel via de uma Kaia no mundo e duplicava (bug original commit 82f33fc); corrigido para ci.cancel() após discard() |
| `mixin/MixinEntityLivingBase.java` | ✅ portado | `MixinLivingEntity.java` | getHealth/getMaxHealth/setHealth (defense-in-depth Kaia=20, banido=0); setAbsoluteHealth (DataParameter direto, bypassa injects); absoluteAttackEntityFrom (simplificado — MixinForgeHooks + damage type tag cobrem o que era manual na 1.12.2); onAbsoluteDeath (replica corpo de LivingEntity.die() para bypass de overrides de subclasse); obliteration portado em KaiaUtil (discard() imediato); captureDropsAbsolute substituído por omnipotentForceDrops + @Redirect em dropAllDeathLoot; addEffect ✅; prevCameraPitch TODO (campo inexiste em LivingEntity 1.20.1, era mal implementado na 1.12.2) |
| `mixin/MixinEntityPlayer.java` | ✅ portado | `MixinPlayer.java` | die ✅; hurt/counter-attack ✅; attack ✅; drop protection ampliada (bloqueia qualquer item de Kaia holder por código externo, não só Kaia) ✅; getDisplayName — displayname=null quando renderSpecialName=true para rainbow ✅; prevCameraYaw TODO (campo inexiste em Player 1.20.1, era proteção+cosmético); setDead substituído por preventKill em MixinEntity ✅; onDeath @Overwrite substituído por preventPlayerDeath inject + MixinServerPlayer ✅ |
| `mixin/MixinEntityPlayerMp.java` | ✅ portado | `MixinServerPlayer.java` | die (imortalidade + rescueBeforeDeath) ✅; awardStat(Stats.DEATHS) safety net adicionado ✅ |
| `mixin/MixinEntityPlayerSP.java` | ✅ portado | `MixinPlayer.java` | Era idêntico ao dropItem(boolean) do MixinEntityPlayer mas para o EntityPlayerSP (client-side). Em 1.20.1 LocalPlayer e ServerPlayer ambos estendem Player — MixinPlayer cobre os dois lados, mixin separado desnecessário |
| `mixin/MixinEntityRenderer.java` | ✅ portado | `MixinGameRenderer.java` | 1.12.2: limitava cameraYaw/cameraPitch a 5.0F/frame em applyBobbing (proteção de câmera); 1.20.1: cancela bobView + bobHurt inteiros para Kaia holders (simplificação válida — efeito "câmera divina"); resetRainbowGlint é adição 1.20.1; proteção de rotação brusca de câmera está como TODO prevCameraYaw nos outros mixins |
| `mixin/MixinEventBus.java` | 🗑️ descartado | — | Decidido: não implementar |
| `mixin/MixinForgeHooks.java` | ✅ portado | `MixinForgeHooks.java` | Suprime LivingDeathEvent e LivingAttackEvent para AbsoluteOfCreatorDamage ✅; 1.12.2 tinha dois comportamentos extras (bypass LivingAttackEvent para todos os players + deathTime tracking) — provavelmente erros que passaram desapercebidos, não portados intencionalmente |
| `mixin/MixinGameSettings.java` | 🗑️ nunca implementado | — | Inteiramente comentado na 1.12.2 — tentava impedir Kaia holders de reatribuir keyBindDrop, nunca foi ativo |
| `mixin/MixinGuiContainerCreative.java` | ✅ portado | `MixinCreativeModeInventoryScreen.java` | Rainbow tab title |
| `mixin/MixinGuiControls.java` | 🗑️ nunca implementado | — | Inteiramente comentado na 1.12.2 — tentava bloquear Kaia holders de mudar atalhos na tela de controles, nunca foi ativo |
| `mixin/MixinGuiIngameForge.java` | ✅ portado | `MixinGuiOverlay.java` | HUD overlay com flags NbtBooleanValues da Kaia; 1.12.2 usava GuiUtils.drawHoveringText (tooltip popup), 1.20.1 usa GuiGraphics direto |
| `mixin/MixinGuiTextField.java` | 🗑️ descartado | — | Era @Accessor de enabledColor de GuiTextField via IGuiTextFieldAcessor; accessor desnecessário pois EditBox.setTextColor() é público em 1.20.1 |
| `mixin/MixinGuiUtils.java` | ✅ portado | `client/event/KaiaTooltipEvent.java` | @Overwrite de drawHoveringText → subscriber de RenderTooltipEvent.Color; 3 opções de cor rainbow (optionOfColor 1-3) + cor especial ao segurar Kaia; 42 cores ciclando (7×yellow/cyan/blue/red/green/magenta) |
| `mixin/MixinIEntityLightningBolt.java` | 🗑️ descartado | — | Era @Accessor de lightningState/boltLivingTime/effectOnly de EntityLightningBolt; 1.20.1 usa CustomLightningBolt entity própria com RainbowLightningRenderer, tornando o accessor obsoleto |
| `mixin/MixinInventoryPlayer.java` | ✅ portado | `MixinInventory.java` | clearContent/dropAll/add/setItem/removeItem/clearOrCountMatchingItems portados; buildBeyondCommandsMsg usa Component.translatable() (cada player vê na sua língua); clearContent() inject adicionado para bloquear mods que chamam direto |
| `mixin/MixinKeyBinding.java` | 🗑️ nunca implementado | — | Inteiramente comentado na 1.12.2 — tentava bloquear rebind da tecla Q (drop) para Kaia holders via setKeyModifierAndCode; mesmo propósito do MixinGameSettings/MixinGuiControls, nunca ativo |
| `mixin/MixinKillCommand.java` | ✅ portado | `MixinKillCommand.java` | /kill bloqueado para Kaia holders e ItemEntities Kaia; bug corrigido (findEntities retorna .toList() imutável — removeIf causava UnsupportedOperationException); kaiaKillCommandMessage portado como broadcastSystemMessage translatable; replica lógica do kill para entidades não-protegidas |
| `mixin/MixinListenerList.java` | 🗑️ descartado | — | Decidido: não implementar |
| `mixin/MixinMinecraft.java` | 🗑️ descartado | — | Era só @Accessor de ModelManager via IMinecraftAcessor; método público em 1.20.1, accessor desnecessário |
| `mixin/MixinMouseHelper.java` | ✅ portado | `MixinMouseHandler.java` | grabMouse() bloqueado para Kaia holders quando caller não é Minecraft.setScreen() (equivalente de setIngameFocus na 1.12.2); inclui bloqueio do path interno do MouseHandler ao clicar, fiel à 1.12.2 |
| `mixin/MixinRenderItem.java` | ✅ portado | `MixinItemRenderer.java` + `MixinGuiGraphics.java` | Rainbow glint em MixinItemRenderer; abreviação de count (K/M/G) em MixinGuiGraphics (método moveu de RenderItem para GuiGraphics em 1.20.1) |
| `mixin/MixinRenderItemHammerLib.java` | ❌ faltando | — | HammerCore TEM versão 1.20.1. Avaliar se o conflito com MixinRenderItem persiste antes de portar. Dependente da avaliação do IMixinPluginMod. |
| `mixin/MixinSPacketSetSlot.java` | ✅ portado | `MixinClientboundContainerSetSlotPacket.java` | @Redirect em writeItem/readItem do packet específico (não no FriendlyByteBuf global — quebraria outros mods); LargeItemStackIO: boolean flag para count > 127 → int ao invés de byte |
| `mixin/MixinSPacketWindowItems.java` | ✅ portado | `MixinClientboundContainerSetContentPacket.java` | @Redirect em writeCollection/readCollection (items list) e writeItem/readItem (carriedItem); mesma lógica de LargeItemStackIO |
| `mixin/MixinSlot.java` | ✅ portado | `MixinSlot.java` | putStack→set; quando Kaia é colocada em slot externo (não inventário do player nem backpack), registra no IKaiaBrand para recuperação; check de server-side portado corretamente |
| `mixin/MixinWorld.java` | 🔄 parcial | `MixinLevel.java` + `KaiaContainerRecovery.java` | **removeEntityDangerously**: TODO. **updateEntityWithOptionalForce**: TODO. **removeTileEntity @Overwrite** → ✅ portado: @Inject em Level.removeBlockEntity() (cobre destroyBlock/setBlock/removeBlock; chunk unload usa caminho diferente); dono online: KaiaBrand + lightning + mensagem; dono offline: kaia_recovery/<uuid>.nbt no world save (sem tocar .dat do player); recuperação no login via onPlayerLogin. **removeEntity**: coberto por MixinEntity.preventKill() |

---

## Common — Mixins (Mods / Integração)

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `mixin/mods/IMixinDEEventHandler.java` | 🗑️ descartado | — | Era @Invoker de DEEventHandler.getDropChanceFromItem() mas nunca foi chamado — dead code na 1.12.2; integração real era KaiaUtil.setReaperEnchant() usando DEConfig.soulDropChance + DEFeatures.mobSoul.getSoulFromEntity(); em 1.20.1 equivalente: DEContent.MOB_SOUL.get() + DEConfig.soulDropChance (mesmos campos) + DEContent.ENCHANTMENT_REAPER.get(); sem necessidade de mixin |
| `mixin/mods/MixinCmdGive.java` | 🗑️ descartado | — | Alvo: CmdGive da FantasticLib (com.fantasticsource.fantasticlib) — mesmo propósito do MixinGiveCommand mas para o /give da FantasticLib; FantasticLib não tem versão 1.20.1; proteção já coberta pelo MixinGiveCommand vanilla |
| `mixin/mods/MixinEnemyUpdate.java` | 🗑️ descartado | — | Alvo: EnemyUpdate do CrazyMonsters (net.crazymonsters.entity) — era erroneamente listado como DE; protegia Kaia holders do anti-cheat do CrazyMonsters; CrazyMonsters não tem versão 1.20.1 |
| `mixin/mods/MixinEntityJzahar.java` | ❌ faltando | — | CrazyMonsters; verificar se tem versão 1.20.1 |
| `mixin/mods/MixinEntityLoli.java` | ❌ faltando | — | CrazyMonsters |
| `mixin/mods/MixinEntityNotch.java` | ❌ faltando | — | CrazyMonsters |
| `mixin/mods/MixinEventCrazyMonsters.java` | ❌ faltando | — | CrazyMonsters |
| `mixin/mods/MixinLoliPickaxeUtil.java` | ❌ faltando | — | CrazyMonsters |
| `mixin/mods/MixinProcedureDEATHANDDESTROY.java` | ❌ faltando | — | CrazyMonsters |

---

## Common — Network / Packets

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/network/KillPacket.java` | ✅ portado | `packets/KillPacket.java` | C2S — dispara killArea() no servidor ao clicar no ar com Kaia |
| `common/network/MoveAndBanItemsPacket.java` | ✅ portado | `packets/MoveAndBanItemsPacket.java` | C2S — 4 passagens de sweep do inventário + ban de itens suspeitos |
| `common/network/NetworkRegister.java` | ✅ portado | `common/network/NetworkRegister.java` | SimpleNetworkWrapper → SimpleChannel; todos os packets registrados |
| `common/network/PlayerSyncPacket.java` | 🗑️ descartado | — | S2C — sincronizava KaiaBrandItems (capability) do servidor para o cliente; em 1.20.1 IKaiaBrand é server-side only; ChangedValuePacket cobre a sync necessária (hasKaia + renderSpecialName) |
| `common/network/ReturnKaiaPacket.java` | ✅ portado | `packets/ReturnKaiaPacket.java` | C2S — pressionar G para recuperar Kaias do IKaiaBrand; ⚠️ tem LOG.warn/LOG.info de debug para remover |
| `common/network/ValidationPacket.java` | ✅ portado | `packets/ValidationChallengePacket.java` (S2C) + `packets/ValidationResponsePacket.java` (C2S) | 1.12.2 era um packet único; 1.20.1 dividido corretamente em challenge (servidor→cliente) + response (cliente→servidor) para handshake P-521 |
| `common/network/nbtpackets/ChangedValuePacket.java` | ✅ portado | `packets/ChangedValuePacket.java` | S2C — sincroniza hasKaia + renderSpecialName para clientes próximos (substitui PlayerSyncPacket para fins de renderização) |
| `common/network/nbtpackets/KaiaNbtPacket.java` | ✅ portado | `packets/KaiaNbtPacket.java` | C2S — packet geral de mutação NBT da Kaia (booleans, ints, strings, encantamentos, efeitos, dimensões) |

---

## Common — Container (specialgui)

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/specialgui/ContainerKaia.java` | ✅ portado | `common/container/KaiaContainerMenu.java` | Expandido: adicionou crafting 3×3 + furnace; slot IDs: 0=craft result, 1-9=craft matrix, 10-90=backpack, 91-117=player inv, 118-126=hotbar, 127=furnace fuel, 128=input, 129=output |
| `common/specialgui/CraftInventory.java` | 🗑️ descartado | — | `TransientCraftingContainer` vanilla cobre o caso |
| `common/specialgui/GUIContainerKaia.java` | ✅ portado | `client/gui/KaiaBackpackScreen.java` | — |
| `common/specialgui/IContainer.java` | 🗑️ descartado | — | Interface hasInventory/getInventory absorvida no construtor do KaiaContainerMenu; Kaia 1.20.1 constrói InventoryKaia diretamente sem essa abstração |
| `common/specialgui/InventoryKaia.java` | ✅ portado | `common/backpack/InventoryKaia.java` | — |
| `common/specialgui/InventoryKaiaCraft.java` | 🗑️ descartado | — | `TransientCraftingContainer` vanilla cobre o caso |
| `common/specialgui/SlotCraftKaia.java` | 🗑️ descartado | — | `ResultSlot` vanilla cobre o caso |
| `common/specialgui/SlotFurnaceKaia.java` | ✅ portado | `KaiaContainerMenu.trySmelt()` | Sem slot especial — lógica de instant smelt portada em trySmelt(): ao colocar item no FURNACE_INPUT (slot 128), resultado vai para FURNACE_OUTPUT (slot 129) imediatamente sem fuel nem tempo; fuel slot (127) existe no GUI mas não é consumido |
| `common/specialgui/net/KaiaContainerOpenPackte.java` | ✅ portado | `packets/OpenBackpackPacket.java` | C2S — abre container; 1.20.1 usa NetworkHooks.openScreen() + passa NBT do servidor via extraData para evitar estado stale no cliente |
| `common/specialgui/net/KaiaContainerPacket.java` | ✅ portado | `packets/KaiaPagePacket.java` | C2S — navegação de páginas; 1.12.2: só prev/next; 1.20.1: dir=0/1 prev/next + dir=2 sort + dir=3 jump-to-page |
| `common/specialgui/net/KaiaSlotChangePacket.java` | ✅ portado | `MixinClientboundContainerSetSlotPacket` + `MixinClientboundContainerSetContentPacket` | S2C — sync customizado de slots com large stack support; na 1.20.1 o mesmo fix (int em vez de byte para count) é aplicado via @Redirect nos dois packets vanilla, sem packet customizado |

---

## Common — Tools / Items

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `common/tool/DevTool.java` | ❌ faltando | — | Ferramenta de desenvolvimento; avaliar se necessário |
| `common/tool/Kaia.java` | ✅ portado | `common/item/Kaia.java` | — |

---

## Constants

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `constant/NbtBooleanValues.java` | ✅ portado | `constant/NbtBooleanValues.java` | — |
| `constant/NbtNumberValues.java` | ✅ portado | `constant/NbtNumberValues.java` | — |
| `constant/NbtStringValues.java` | ✅ portado | `constant/NbtStringValues.java` | — |

---

## Utilities

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `util/DataPos.java` | 🗑️ descartado | — | Record (X,Y,Z) com @Desugar (Jabel); usado como offset de posição em kaiaSummonSwords (new DataPos(0.5, 13, 0.5)); em 1.20.1 spawnKaiaEntity() usa lógica interna sem precisar de DataPos |
| `util/KaiaConstantsNbt.java` | ✅ portado | `util/KaiaConstantsNbt.java` | — |
| `util/KaiaInventory.java` | 🗑️ descartado | — | InventoryBasic(9) simples; dead code no estado final 1.12.2 — sem referências fora da própria classe; funcionalidade coberta por InventoryKaia |
| `util/KaiaUtil.java` | ✅ portado | `util/KaiaUtil.java` | 945→745 linhas; métodos consolidados (checkIfKaiaCanKill absorve entityFriend*/entityPlayer*/wolf checks); killChoice unifica killMobs+killPlayer+verifyFire+lightBolts+dennySpawn; verifyAndManagerAutoBackEntities substituído por omnipotentForceDrops+LivingDropsEvent; setReaperEnchant→DragonicIntegration; returnKaiaOfOwner→ReturnKaiaPacket; kaiaSummonSwords→summonKaiaEntities; 2 bugs corrigidos: entityFriendCanKilledByKaia respeitava directAttack (left-click mata friendly mesmo com flag=false); PartEntity (Ender Dragon) redirecionava kill para pai |
| `util/KaiaWrapper.java` | ✅ portado | `util/KaiaWrapper.java` | — |
| `util/MethodRequirement.java` | 🗑️ descartado | — | Helper exclusivo de MixinEventBus (que já foi descartado); wrappava Method e gerava descriptor bytecode para análise ASM de anti-cheat — sem outro caller |
| `util/ModLogger.java` | 🗑️ descartado | — | `LogUtils.getLogger()` substitui |
| `util/NbtListUtil.java` | 🗑️ descartado | — | Existia porque NBTTagList da 1.12.2 não tinha getString(i) e toString() retornava strings com aspas — toda a camada de strip de aspas é obsoleta; divisionUUIDAndName → KaiaConstantsNbt.PLAYER_SEPARATOR; getValueOfElementsOfNbtList → SpawnControl usa ListTag.getString(i) direto; ops de lista → absorvidas em KaiaWrapper |
| `util/OptionalMod.java` | 🗑️ descartado | — | Backport de Optional para Java 8; Java 17 já tem Optional nativo |
| `util/Teleporte.java` | 🗑️ descartado | — | Implementava ITeleporter.placeEntity() para posicionar entidade ao cruzar dimensão; em 1.20.1 Entity.changeDimension(ServerLevel) preserva coords e ServerPlayer.teleportTo() aceita coords explícitas — wrapper desnecessário |
| `util/TickScheduler.java` | ✅ portado | `util/TickScheduler.java` | — |
| `util/UtilityHelper.java` | ✅ portado | `util/UtilityHelper.java` | Manteve: isPlayer, injectMixinIsCallerMinecraftOrForgeClass, coloringRainbow/Spacial (agora retornam Component); descartados: sendMessageToPlayer → player.sendSystemMessage(), getEquivalentValue/Height/Width → inline nos callers portados, compactListItemStacks → KaiaUtil.compactDrops(), setBlockStateFast (hack reflecção 1.12.2), rayTraceClient (mc.hitResult direto), getKaiaCap (capability direto), generateAndSendChallenge, getPlayerDataFileOfPlayer → KaiaContainerRecovery, demais dead code |
| `util/concurrent/BreakBlocksTask.java` | 🔀 fundido | `util/TickScheduler.java` | Lógica de break em batch absorvida no TickScheduler |
| `util/player/PlayerData.java` | ✅ portado | `util/player/PlayerData.java` | Simplificado: Map<UUID,PlayerData> → Map<UUID,String> (só challenge); addPlayer+addChallenge → storeChallenge(); usado por ValidationResponsePacket, MixinGiveCommand, CommandOmni |

---

## Vanilla Stubs / ASM (1.12.2 only)

| Arquivo 1.12.2 | Status | Notas |
|---|---|---|
| `net/minecraft/entity/Entity.java` | 🗑️ descartado | Stub de referência para mixins — não porta |
| `net/minecraft/entity/EntityLivingBase.java` | 🗑️ descartado | Idem |
| `net/minecraft/entity/player/EntityPlayer.java` | 🗑️ descartado | Idem |
| `net/minecraftforge/fml/CustomClassVisitor.java` | 🗑️ descartado | ASM bytecode visitor para patch do FML — não necessário em 1.20.1 |
| `net/minecraftforge/fml/CustomMethodVisitor.java` | 🗑️ descartado | Idem |
| `net/minecraftforge/fml/CustomMethodVisitor2.java` | 🗑️ descartado | Idem |

---

## Resources

| Arquivo 1.12.2 | Status | Equivalente 1.20.1 | Notas |
|---|---|---|---|
| `lang/en_us.lang` | 🔀 fundido | `lang/en_us.json` | Formato mudou de `.lang` para `.json` |
| `lang/pt_br.lang` | 🔀 fundido | `lang/pt_br.json` | Idem |
| `mixins.omnipotent.json` | ✅ portado | `omnipotent.mixins.json` | — |
| `mixins.modsomnipotent.json` | ❌ faltando | — | Mixins de mods (DE, CrazyMonsters) — depende de mods terem 1.20.1 |
| `mixin.abyssalcraft.json` | ❌ faltando | — | Verificar se AbyssalCraft tem 1.20.1 |
| `mixins.crazymobs.json` | ❌ faltando | — | CrazyMonsters |
| `mixins.players_weapon.json` | ❌ faltando | — | Player weapons mixin set |
| `pack.mcmeta` | ✅ portado | `pack.mcmeta` | — |

---

## Resumo de Contadores

| Categoria | Total 1.12.2 | ✅ Portado | 🔄 Parcial | ❌ Faltando | 🗑️ Descartado | 🔀 Fundido |
|---|---|---|---|---|---|---|
| Core | 6 | 1 | 0 | 1 | 3 | 1 |
| Accessors | 7 | 3 | 1 | 1 | 2 | 0 |
| Client Render | 4 | 2 | 0 | 0 | 2 | 0 |
| Client Events | 4 | 3 | 0 | 0 | 1 | 0 |
| Client GUI | 11 | 5 | 0 | 0 | 3 | 3 |
| Client Keys | 4 | 3 | 0 | 0 | 0 | 1 |
| Capabilities | 15 | 6 | 0 | 0 | 3 | 6 |
| Commands | 1 | 1 | 0 | 0 | 0 | 0 |
| Damage | 1 | 1 | 0 | 0 | 0 | 0 |
| Dimension | 4 | 0 | 1 | 0 | 1 | 2 |
| Entity | 2 | 1 | 1 | 0 | 0 | 0 |
| Events | 9 | 3 | 1 | 2 | 0 | 3 |
| GUI Handler | 2 | 1 | 0 | 0 | 1 | 0 |
| Mixins Comum | 29 | 11 | 4 | 11 | 3 | 0 |
| Mixins Mods | 9 | 0 | 0 | 9 | 0 | 0 |
| Network | 8 | 6 | 0 | 2 | 0 | 0 |
| Container (specialgui) | 10 | 4 | 1 | 3 | 3 | 0 |
| Tools/Items | 2 | 1 | 0 | 1 | 0 | 0 |
| Constants | 3 | 3 | 0 | 0 | 0 | 0 |
| Utils | 13 | 4 | 0 | 6 | 2 | 1 |
| Vanilla Stubs | 6 | 0 | 0 | 0 | 6 | 0 |
| Resources | 8 | 3 | 0 | 4 | 0 | 1 |
| **Total** | **162** | **58** | **10** | **47** | **28** | **16** |

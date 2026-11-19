# 26.1.2 API 备忘

对照反编译源码确认过的类和用法，供实现时查阅。版本：Minecraft 26.1.2，NeoForge 26.1.2.126。

源码位置：

- Minecraft（含 NeoForge 补丁）：`build/moddev/artifacts/minecraft-patched-26.1.2.126-sources.jar`
- NeoForge：`~/.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge/26.1.2.126/**/neoforge-26.1.2.126-sources.jar`

下文路径相对于各自 jar 的根；行号为该版本源码中的行号。

## 1. 数据附件

- 类：`net.neoforged.neoforge.attachment.AttachmentType`（`net/neoforged/neoforge/attachment/AttachmentType.java:59`）
- 注册表：`NeoForgeRegistries.Keys.ATTACHMENT_TYPES`（`net/neoforged/neoforge/registries/NeoForgeRegistries.java:58`），用 `DeferredRegister.create(...)` 注册。
- 构建：`AttachmentType.builder(Supplier<T>)`（:109），再链式调用：
  - `serialize(MapCodec<T>)`（:198）持久化；
  - `copyOnDeath()`（:237）死亡复制，必须先有 serializer；
  - `sync(BiPredicate<IAttachmentHolder, ServerPlayer>, StreamCodec)`（:286）同步，谓词决定发给谁。
- 读写：`IAttachmentHolder#getData`（`IAttachmentHolder.java:39`）、`setData`（:87）。实体、玩家都是 holder。
- 同步时机：`AttachmentHolder#setData` 内部会调用 `syncData`（`AttachmentHolder.java:97-103`），所以**每次 `setData` 自动同步**；登录、重生、跨维度由 `AttachmentSync.syncInitialPlayerAttachments` 处理（调用点 `net/minecraft/server/players/PlayerList.java:226`、`:444`，`net/minecraft/server/level/ServerPlayer.java:1190`）。
- 死亡复制由 `AttachmentInternals.onPlayerClone` 处理（`AttachmentInternals.java:57`），不需要自己监听。
- 结论：数据用不可变 record，每次修改后 `setData` 整体替换；同步谓词用 `holder == to`，只发给本人。

## 2. 自定义注册表

- 键：`ResourceKey.createRegistryKey(Identifier)`。
- 创建：`new RegistryBuilder<>(key).sync(true).create()`（`net/neoforged/neoforge/registries/RegistryBuilder.java:33`、`:92`、`:115`）。
- 登记：在 mod 总线的 `NewRegistryEvent` 中调用 `event.register(registry)`（`NewRegistryEvent.java:54`）。
- 注册条目：`DeferredRegister.create(ResourceKey, namespace)`（`DeferredRegister.java:116`）。
- 命名空间 ID 类在 26.1 叫 `net.minecraft.resources.Identifier`（不再是 `ResourceLocation`），构造用 `Identifier.fromNamespaceAndPath`。

## 3. 网络载荷

- 载荷实现 `net.minecraft.network.protocol.common.custom.CustomPacketPayload`，提供 `Type` 和 `StreamCodec`。
- 注册：mod 总线的 `RegisterPayloadHandlersEvent#registrar(version)`（`net/neoforged/neoforge/network/event/RegisterPayloadHandlersEvent.java:40`），得到 `PayloadRegistrar`（`network/registration/PayloadRegistrar.java`）：
  - `playToServer(type, codec, handler)`（:60）；
  - `playToClient(type, codec)`（:52）只在通用侧登记类型，客户端处理器在 `RegisterClientPayloadHandlersEvent#register`（`client/network/event/RegisterClientPayloadHandlersEvent.java:32`）里另行注册，避免通用代码引用客户端类。
- 处理器签名 `IPayloadHandler<T>`，上下文 `IPayloadContext#player()`（`network/handling/IPayloadContext.java:52`）。处理器默认在主线程执行。
- 发送：服务端用 `PacketDistributor.sendToPlayer` 等（`network/PacketDistributor.java:36`）；客户端用 `ClientPacketDistributor.sendToServer`（`client/network/ClientPacketDistributor.java:22`）。

## 4. 数据组件

- 注册：`DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, modid)`（`DeferredRegister.java:172`），再 `registerComponentType(name, builder -> ...)`（:788）。
- 构建器 `DataComponentType.Builder`（`net/minecraft/core/component/DataComponentType.java`）：`persistent(Codec)`（:55）、`networkSynchronized(StreamCodec)`（:60）、`ignoreSwapAnimation()`（:78）。
- `ignoreSwapAnimation()` 是原版自带的开关：该组件变化时不触发手持物品的"重新举起"动画。魔杖点亮组件要用它。
- 使用物品时的减速由 `DataComponents.USE_EFFECTS` 控制（`net/minecraft/world/item/component/UseEffects.java:9`，默认 `speedMultiplier` 0.2、`canSprint` false）。

## 5. 游戏内测试

26.1 的测试是数据驱动的注册表条目，不再用 `@GameTest` 注解。

- 测试函数：注册表 `Registries.TEST_FUNCTION`，条目类型 `Consumer<GameTestHelper>`。
- 测试实例：`FunctionGameTestInstance(ResourceKey<Consumer<GameTestHelper>>, TestData)`（`net/minecraft/gametest/framework/FunctionGameTestInstance.java`）。
- 测试参数：`TestData`（`TestData.java`），含环境、结构、最大刻数、`padding` 等。原版自带空结构 `minecraft:empty`。
- 注册入口：mod 总线的 `RegisterGameTestsEvent`（`net/neoforged/neoforge/event/RegisterGameTestsEvent.java`）的 `registerEnvironment` 和 `registerTest`。
- 启用条件：`GameTestHooks.isGametestEnabled()`（`net/neoforged/neoforge/gametest/GameTestHooks.java`），开发环境下 `gameTestServer` 运行类型自动满足。
- 环境：`TestEnvironmentDefinition.SetGameRules` 可在一批测试前后设置并还原游戏规则（`TestEnvironmentDefinition.java:170`）。会改全局状态的测试（例如 PvP 开关）必须放进独立环境，因为同一批测试并发执行。
- 布局：同批测试按网格摆放，列间距 5、行间距 6（`StructureGridSpawner.java:12-13`）。需要空间的测试用 `TestData` 的 `padding` 拉开。
- 模拟玩家：`GameTestHelper#makeMockServerPlayerInLevel`（`GameTestHelper.java:365`）已标记待移除，且固定为创造模式；本项目在 `src/gametest` 里按同样做法自建。模拟玩家不在连接列表里，**不会被服务端自动 tick**，需要测试自己驱动。
- 实体 tick 范围：框架只强制加载并等待结构本身所在的区块（`TestInstanceBlockEntity#forceLoadChunks`、`GameTestInfo.java:96`），`padding` 留白区的区块里实体不 tick，飞进去的投射物会静止，导致 "没有命中" 类断言假通过。本项目在每个测试开始前强制加载整个留白区并等到 `ServerLevel#areEntitiesActuallyLoadedAndTicking` 为真（`TcMagicGameTests#tickEntitiesInWholeArea`）。测试服务端的 tick 之间不休眠，所以等待用 `MinecraftServer#managedBlock` 而不是按刻数计。
- 屏障：框架给结构套一层屏障方块，1×1×1 的空结构会把施法者关住，测试开始时用 `TestInstanceBlockEntity#removeBarriers()` 去掉。
- `GameTestHelper#assertValueEqual(actual, expected, name)` 的报错文案把实际值和期望值印反了，读日志时注意。

## 6. 物品模型定义

物品外观由 `assets/<命名空间>/items/<物品>.json` 决定（`net/minecraft/client/renderer/item/ClientItem.java`），类型在 `ItemModels#bootstrap` 里登记。本项目用到的几种：

- `minecraft:select` 配 `"property": "minecraft:component"`：按任意数据组件的**值**分支（`properties/select/ComponentContents.java`）。分支的 `when` 用该组件自己的编解码器解析，所以组件必须是持久化的；堆上没有这个组件时走 `fallback`。
- `minecraft:condition` 配 `"property": "minecraft:has_component"`：按有没有某个组件分支。
- `minecraft:model` 的 `tints`：一个颜色来源列表，第 n 项给模型里 `tintindex` 为 n 的面着色（`CuboidItemModelWrapper.java:86`）。`minecraft:constant` 是固定颜色（`client/color/item/Constant.java`），值是十进制 RGB 整数。着色是相乘，所以要着色的贴图区域画成灰度。
- `minecraft:composite`：把几个模型叠在一起画（原版 `bundle.json` 在用）。
- 这些类型在 `ClientBootstrap.bootstrap()` 里注册，单元测试调它之后就能用 `ClientItem.CODEC` 解析定义文件（`ItemModelDefinitionTest`）。

配方产物可以带组件：`ShapedRecipe` 和 `ShapelessRecipe` 的 `result` 是 `ItemStackTemplate`（`net/minecraft/world/item/ItemStackTemplate.java:21`），写成 `{"id": ..., "components": {...}}`。

## 7. 物品、效果、指令

- 物品提示：`Item#appendHoverText(ItemStack, TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)`（`Item.java:342`）。
- 物品每刻回调：`Item#inventoryTick(ItemStack, ServerLevel, Entity, @Nullable EquipmentSlot)`（`Item.java:307`）只在服务端调用。背包格由 `Inventory#tick` 调，选中的那格 `slot` 是 `MAINHAND`、其余是 `null`；副手和盔甲由 `EntityEquipment#tick` 调。掉落物用 NeoForge 的 `IItemExtension#onEntityItemUpdate`。
- 状态效果：`MobEffect` 的构造函数是受保护的，要自己写一个子类；`addAttributeModifier(属性, 标识, 数值, 运算)` 让效果自带属性修饰符（`MobEffect.java:145`）。图标放 `textures/mob_effect/<名称>.png`，名称键是 `effect.<命名空间>.<名称>`。
- 取消近战伤害：`LivingIncomingDamageEvent`（可取消），用 `DamageSource#isDirect()` 区分近战和飞行物。
- 阻止生物选目标：`LivingChangeTargetEvent#setNewAboutToBeSetTarget(null)`，`Mob#setTarget` 和大脑记忆两条路都会触发它。
- 飞行物命中：`ProjectileImpactEvent` 取消后，箭和三叉戟不结算命中但继续飞，要自己改它的速度，否则下一刻会再撞上来；`ProjectileDeflection.REVERSE` 是原版的反弹写法。
- 指令：在游戏总线的 `RegisterCommandsEvent` 里注册。权限用 `.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))`（`Commands.java:165`、`:557`），26.1 不再用数字等级。
- 掉落物每刻的顺序是先加重力（0.04）、再移动、再乘阻力（0.98）（`ItemEntity#tick`）。掉落物的速度每秒才同步一次，改完速度要把 `hurtMarked` 设为 true 立即同步。
- 玩家在客户端报告"加载完成"之前不受任何伤害（`ServerPlayer#isInvulnerableTo` 读 `connection.hasClientLoaded()`）。没有客户端的测试玩家要先调 `connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket())` 才能挨打。
## 其他已确认的细节

- PvP 是游戏规则：`ServerLevel#isPvpAllowed()`（`net/minecraft/server/level/ServerLevel.java:1899`）读取 `GameRules.PVP`。
- 游戏刻时间：`LevelAccessor#getGameTime()`（`net/minecraft/world/level/LevelAccessor.java:41`），各维度共用主世界的值。
- 给玩家的快捷栏上方提示：`ServerPlayer#sendOverlayMessage(Component)`（`ServerPlayer.java:1905`）。
- 投射物命中要先过 `EventHooks.onProjectileImpact(projectile, hitResult)`（`net/neoforged/neoforge/event/EventHooks.java:705`），返回 true 表示被取消；原版写法见 `LlamaSpit#tick`。原版的 `ProjectileUtil.getHitResultOnMoveVector` 不适合每刻移动距离大于目标厚度的投射物：命中余量随实体年龄从 0 涨到 0.3（`ProjectileUtil.java:139`），且起点已在目标碰撞箱内时 `AABB#clip` 返回空，投射物会穿过目标。`SpellBolt#findHit` 因此自己做检测（固定余量、起点在箱内算命中）。
- 没有模型的实体用 `net.minecraft.client.renderer.entity.NoopRenderer`，在 `EntityRenderersEvent.RegisterRenderers#registerEntityRenderer` 注册。不注册渲染器客户端会崩。
- 玩家 tick 事件：`PlayerTickEvent.Pre` / `Post`（`net/neoforged/neoforge/event/tick/PlayerTickEvent.java`），由 `Player#tick()` 触发。
- 服务端配置：`ModConfigSpec`，`ModContainer#registerConfig(ModConfig.Type.SERVER, spec)`。配置未加载时 `ConfigValue#get()` 会抛异常。`IConfigSpec.ILoadedConfig` 是密封接口，测试无法自己实现；单元测试改为用 `ConfigTracker.INSTANCE.registerConfig(ModConfig.Type.STARTUP, spec, mod, fileName)` 注册，`STARTUP` 类型会当场从配置目录加载，再用 `ModConfig#getLoadedConfig().config()` 改值并调 `spec.afterReload()`。
- 界面绘制类为 `GuiGraphicsExtractor`（26.1 由 `GuiGraphics` 改名）。

## 8. 客户端界面、按键与 S2C 通道守卫

- 按键分类与绑定：`RegisterKeyMappingsEvent#registerCategory(KeyMapping.Category)`（`net/neoforged/neoforge/client/event/RegisterKeyMappingsEvent.java:49`），`KeyMapping.Category(Identifier)`（`net/minecraft/client/KeyMapping.java:301`）的翻译键为 `key.category.<namespace>.<path>`。相同按键上的多个 `KeyMapping` 会由 `KeyMappingLookup#getAll` 一并触发；若要条件拦截原版快捷键（如绑定后的 `F` 与 `keySwapOffhand`），可在 `ClientTickEvent.Pre` 消费并排空目标按键。
- 左键绑定拦截：在 `ClientTickEvent.Pre` 消费 `mc.options.keyAttack`（`mc.getOverlay()` 判断是否被遮罩层挡住，`Minecraft.java:2884`），同时监听 `InputEvent.InteractionKeyMappingTriggered`（`InputEvent.java:321`）取消后续持续挖掘/攻击。
- HUD 图层与绘制：`RegisterGuiLayersEvent#registerAbove(VanillaGuiLayers.HOTBAR, id, layer)`（`RegisterGuiLayersEvent.java:71`），绘制类为 `GuiGraphicsExtractor`（`GuiGraphicsExtractor.java:91`）；贴图绘制用 `blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, w, h, texW, texH)`（`:315`）。
- 屏幕事件签名：`Screen` 鼠标与键盘事件分别使用 `GuiEventListener#mouseClicked(MouseButtonEvent, boolean)`（`GuiEventListener.java:21`）和 `Screen#keyPressed(KeyEvent)`（`Screen.java:127`）。
- S2C 发包通道检查：对 GameTest 模拟玩家直接调用 `PacketDistributor.sendToPlayer` 会因未完成自定义通道协商而抛异常，发送前需先检查 `player.connection != null && player.connection.isAcceptingMessages() && player.connection.hasChannel(type)`（`ICommonPacketListener.java:65`）。

## 9. 自定义 2D 扇区、3D 世界几何、挥杖姿态与枚举扩展

- 自定义 2D GUI 几何：实现 `net.minecraft.client.renderer.state.gui.GuiElementRenderState`（`RenderPipelines.GUI`、`TextureSetup.noTexture()`）并通过 `GuiGraphicsExtractor#submitGuiElementRenderState`（`GuiGraphicsExtractor.java:1242`）提交（注意 26.1 GUI 按 `ScreenRectangle` bounds 拓扑分层，绘制中心圆与文本前可调 `graphics.nextStratum()`）。
- 3D 世界光束与护盾渲染：在 `ExtractLevelRenderStateEvent`（`net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent`）用 `ContextKey` 将快照存入 `LevelRenderState`，在 `SubmitCustomGeometryEvent`（`net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent`）通过 `SubmitNodeCollector#submitCustomGeometry(..., RenderTypes.debugQuads(), ...)` 绘制。
- 去除魔杖近战挥砍与自定义姿态：物品属性加 `DataComponents.SWING_ANIMATION` 设为 `SwingAnimation(SwingAnimationType.NONE, 6)`（`DataComponents.java:214`、`SwingAnimationType.java`）；第一人称动作覆写 `IClientItemExtensions#applyForgeHandTransform`，第三人称在 `META-INF/neoforge.mods.toml` 配 `enumExtensions="META-INF/enumextensions.json"` 结合 `EnumProxy<HumanoidModel.ArmPose>` 与 `IArmPoseTransformer` 扩展。

## 10. 实体属性扩展与服务端数据包重载监听

- 新增玩家属性：注册 `DeferredRegister<Attribute>`（`Registries.ATTRIBUTE`），使用 `RangedAttribute(descriptionId, defaultValue, min, max).setSyncable(true)` 以便服务端数值自动同步至客户端；在 mod 总线监听 `EntityAttributeModificationEvent` 将属性附加至 `EntityType.PLAYER`。
- 数据包重载加载：`SimpleJsonResourceReloadListener` 配合 `FileToIdConverter.json(...)` 在 `AddServerReloadListenersEvent`（NeoForge 事件总线）注册服务端重载监听器，并在 `OnDatapackSyncEvent` 面向登录玩家或 `/reload` 全员下发同步载荷。

## 11. 伤害类型、方块保护事件与虚拟工具掉落

- 伤害类型数据文件：数据结构定义在 `net/minecraft/world/damagesource/DamageType.java`（字段 `message_id`、`scaling`、`exhaustion`、可选 `effects` 与 `death_message_type`），放在 `data/<命名空间>/damage_type/<名称>.json`。代码侧用 `net/minecraft/resources/ResourceKey#create(Registries.DAMAGE_TYPE, id)` 构造键，通过 `net/minecraft/world/damagesource/DamageSources#source(ResourceKey, Entity, Entity)` 生成 `DamageSource`。标签 `net/minecraft/tags/DamageTypeTags#IS_FIRE` 与 `BYPASSES_ARMOR` 控制火焰免疫与是否穿甲；不进 `BYPASSES_ARMOR` 即受护甲减免（`net/minecraft/world/entity/Entity#isInvulnerableToBase` 检查 `IS_FIRE`）。
- 方块破坏事件：`net/neoforged/neoforge/event/level/block/BreakBlockEvent`（`new BreakBlockEvent(level, pos, state, player)`）在 `NeoForge.EVENT_BUS` 触发并可取消。注意 `net/neoforged/neoforge/common/CommonHooks#fireBlockBreak` 会根据玩家主手物品的 `canDestroyBlock` 预取消，法杖施法破坏改用 `player.gameMode().isBlockPlacingRestricted()` / `player.mayBuild()` / `player.mayInteract(level, pos)` 校验后直接发布 `BreakBlockEvent`（其中 `ServerLevel#mayInteract` 检查 `MinecraftServer#isUnderSpawnProtection` 与世界边界）。
- 方块放置事件：`net/neoforged/neoforge/event/level/BlockEvent$EntityPlaceEvent`（由 `net/neoforged/neoforge/event/EventHooks#onBlockPlace(entity, snapshot, direction)` 触发）。对于 `Player`，事件里 `getPlacedBlock()` 读的是 `BlockSnapshot#getCurrentState()`（见 `BlockEvent.java` 与 `net/neoforged/neoforge/common/util/BlockSnapshot.java`），所以须先开启 `level.captureBlockSnapshots = true`、调用 `level.setBlock` 写入目标方块并捕获快照，再发事件；若被取消则 `snapshot.restore(...)` 回滚，否则补调 `placed.onPlace(...)` 与 `level.markAndNotifyBlock(...)`（参照 `CommonHooks#onPlaceItemIntoWorld`）。
- `Block.dropResources` 虚拟工具：`net/minecraft/world/level/block/Block#dropResources(BlockState, Level, BlockPos, BlockEntity, Entity, ItemStack)` 会将传入的 `ItemStack` 作为 `LootContextParams.TOOL` 交给方块战利品表（如精准采集与时运附魔，通过 `ItemStack#enchant` 附加 `net/minecraft/world/item/enchantment/Enchantments#FORTUNE` 或 `SILK_TOUCH`）。由于战利品表本身不一定校验工具挖掘等级，调用前须先用 `state.requiresCorrectToolForDrops()` 与 `net/minecraft/world/item/ItemStack#isCorrectToolForDrops(BlockState)` 判定是否允许产出掉落，再配合 `player.preventsBlockDrops()`（创造模式）与 `state.onDestroyedByPlayer(...)` 移去方块后掉落。

## 12. 配置版本重置、挖掘裂纹、剪毛与跨越高度

- 配置重置与写回：在 `net/neoforged/neoforge/common/ModConfigSpec.java` 中调用 `ModConfigSpec.ConfigValue#set` 修改值后调用 `ModConfigSpec#save()`（:186、`ConfigValue#save`:1263）写回 TOML；在 `net/neoforged/fml/event/config/ModConfigEvent.java` 的 `Loading` 监听事件里判断 `spec.isLoaded()` 后比对根键 `defaults_revision`，低于当前修订号则逐项恢复 `getDefault()`、写入新修订号并保存。
- `Level#destroyBlockProgress` 破坏者编号规则：`net/minecraft/world/level/Level.java:981` 声明接口，服务端实现 `net/minecraft/server/level/ServerLevel.java:1047` 会跳过 `player.getId() == id` 的玩家而不发送 `net/minecraft/network/protocol/game/ClientboundBlockDestructionPacket.java:9`，因此施法挖掘若用施法者实体编号会导致本人看不到裂纹；须改用 `-(caster.getId()) - 1` 映射成互不冲突的负数编号，客户端在 `net/minecraft/client/renderer/LevelRenderer.java:1492` 按 `id` 维护 `0..9` 级裂纹并在传入 `-1` 或 `>= 10` 时移除。
- 剪毛接口：`net/minecraft/world/entity/Shearable.java:11` 保留 `shear(ServerLevel, SoundSource, ItemStack)` 与 `readyForShearing()`（均标记为 `@Deprecated`，推荐改用 `net/neoforged/neoforge/common/IShearable.java:38` 的 `isShearable` 与 `onSheared`）。
- 跨越高度属性：`net/minecraft/world/entity/ai/attributes/Attributes.java:86` 定义 `Attributes.STEP_HEIGHT`（`RangedAttribute("attribute.name.step_height", 0.6, 0.0, 10.0).setSyncable(true)`），可通过玩家属性临时添加 `AttributeModifier` 并在效果结束时移除。

## 13. 实体注册、渲染状态、同步数据、刷怪蛋与 Blockbench 动画模型适配

- 实体类型注册：`DeferredRegister.createEntities(modid)` 配 `registerEntityType(name, factory, category, builder -> ...)`；26.1.2 中 `MobCategory.MONSTER` 不会自动在和平难度消失，`Mob#checkDespawn`（`net/minecraft/world/entity/Mob.java:685`）与 `SpawnEggItem`（`SpawnEggItem.java:88`）统一检查 `EntityType#isAllowedInPeaceful()`（`EntityType.java:1646`），因此敌对魔法生物与首领必须在构建器链上调用 `.notInPeaceful()`（`EntityType.java:1809`）。
- 属性注册：在 mod 总线监听 `EntityAttributeCreationEvent`（`net/neoforged/neoforge/event/entity/EntityAttributeCreationEvent.java:23`），通过 `event.put(entityType, attributeSupplier)`（:30）为每个 `LivingEntity` 注册默认属性。
- 渲染状态与同步数据：实体动作枚举用 `SynchedEntityData.defineId(EntityClass.class, EntityDataSerializers.BYTE)`（`SynchedEntityData.java:30`）从服务端同步给客户端；客户端实体在 `tick()` 里依据同步值驱动各自的 `AnimationState#animateWhen(boolean, int)`，渲染器继承 `MobRenderer<Entity, State, Model>`（`MobRenderer.java:12`），在 `createRenderState()` 返回自定义 `LivingEntityRenderState`（`LivingEntityRenderState.java:13`）子类，并在 `extractRenderState` 里把实体的 `AnimationState` 与定制标志（如是否持棒、护盾元素）拷入渲染状态。
- 刷怪蛋：`SpawnEggItem` 构造器只接收 `Item.Properties`（`SpawnEggItem.java:38`），目标实体类型通过 `properties.spawnEgg(entityType)`（`Item.java:575`）绑定；`BuiltInRegistries.ENTITY_TYPE` 初始化顺序早于 `ITEM`，在物品注册回调 `properties -> ...` 中调用 `.get()` 不会触发空引用。
- Blockbench 导出物到 26.1.2 `EntityModel` + `KeyframeAnimation` 的适配步骤：
  1. 只从 Blockbench 导出的代码提取两段：`*Geometry.createBodyLayer()`（部件树与 UV）与 `*Animation` 中的 `AnimationDefinition` 常量，保持部件命名与 `ModelPart` 树一致。
  2. 模型类继承 `EntityModel<CustomState>`（`EntityModel.java:13`），若需半透明翅膀等自定义渲染类型，构造函数改调 `super(root, RenderTypes::entityTranslucent)`（:20）。
  3. 对照原版 `FrogModel`（`net/minecraft/client/model/animal/frog/FrogModel.java:40-45`），在构造函数内对每个 `AnimationDefinition` 调用 `.bake(root)`（`KeyframeAnimation.java:24`）得到 `KeyframeAnimation` 字段，并暴露静态 `createBodyLayer()` 供 `EntityRenderersEvent.RegisterLayerDefinitions`（`EntityRenderersEvent.java:66`）注册。
  4. 在 `setupAnim(CustomState state)`（`FrogModel.java:104`）中先 `super.setupAnim(state)`，再用 `walkAnimation.applyWalk(state.walkAnimationPos, state.walkAnimationSpeed, ...)` 与 `keyframeAnim.apply(state.animState, state.ageInTicks)` 驱动骨骼姿态；渲染器在 `EntityRenderersEvent.RegisterRenderers`（`EntityRenderersEvent.java:93`）注册。

## 14. 自然生成、世界地物与全局战利品修饰

- 自然生成规则注册：在 mod 总线监听 `net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent`（`net/neoforged/neoforge/event/entity/RegisterSpawnPlacementsEvent.java:70`），调用 `event.register(entityType, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, predicate, RegisterSpawnPlacementsEvent.Operation.REPLACE)` 绑定 `Monster::checkMonsterSpawnRules` 或 `Animal::checkAnimalSpawnRules`。
- 群系修饰与地物：`net.neoforged.neoforge.common.world.BiomeModifiers`（`net/neoforged/neoforge/common/world/BiomeModifiers.java`）内置 `AddSpawnsBiomeModifier`（:148，JSON `"type": "neoforge:add_spawns"`，字段 `"biomes"`、`"spawners"` 含 `"type"`/`"weight"`/`"minCount"`/`"maxCount"`）与 `AddFeaturesBiomeModifier`（:47，JSON `"type": "neoforge:add_features"`，字段 `"biomes"`、`"features"`、`"step": "vegetal_decoration"`），放在 `data/<命名空间>/neoforge/biome_modifier/*.json`；动态注册表键为 `NeoForgeRegistries.Keys.BIOME_MODIFIERS`（`NeoForgeRegistries.java:61`）。
- 全局战利品修饰自动扫描（26.1.2 重要变化）：`net.neoforged.neoforge.common.loot.LootModifierManager`（`net/neoforged/neoforge/common/loot/LootModifierManager.java:24-33`）继承 `SimpleJsonResourceReloadListener<IGlobalLootModifier>`，通过 `FileToIdConverter.registry(...)` 直接扫描所有 `data/<命名空间>/loot_modifiers/*.json` 并按 `"priority"` 排序执行；**不再**使用旧版 `data/neoforge/loot_modifiers/global_loot_modifiers.json` 清单文件（放在 `loot_modifiers/` 下会因缺少 `"type"` 字段触发 JSON 解析错误）。追加战利品表使用 `AddTableLootModifier`（`AddTableLootModifier.java:25-33`，`"type": "neoforge:add_table"`），配合 `LootTableIdCondition`（`LootTableIdCondition.java`，`"condition": "neoforge:loot_table_id"`）。

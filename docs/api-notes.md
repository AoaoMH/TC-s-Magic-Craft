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

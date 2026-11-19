# platform-compatibility Specification

## Purpose

定义本 mod 对运行环境的兼容要求：目标游戏版本和加载器、专用服务端、依赖范围，以及在目标实例的性能 mod 组合下必须保持正常的加载、渲染和表现。

## Requirements

### Requirement: 目标版本与加载器
本 mod SHALL 作为 NeoForge 原生 mod 运行于 Minecraft 26.1.2，且除 Minecraft 和 NeoForge 外 MUST NOT 要求安装任何其他 mod。

#### Scenario: 最小环境启动
- **WHEN** 在只安装了 NeoForge 26.1.2 和本 mod 的客户端启动游戏并进入世界
- **THEN** 游戏正常加载，本 mod 的物品出现在创造模式物品栏中

### Requirement: 专用服务端可用
本 mod SHALL 能在专用服务端上加载并运行全部服务端逻辑，且 MUST NOT 因引用仅客户端存在的内容而导致服务端启动失败。

#### Scenario: 专用服务端启动
- **WHEN** 在只安装了 NeoForge 26.1.2 和本 mod 的专用服务端启动
- **THEN** 服务端完成启动且日志中没有本 mod 引起的加载错误

#### Scenario: 客户端连接专用服务端施法
- **WHEN** 安装了本 mod 的客户端连接该专用服务端并施放已学咒语
- **THEN** 咒语效果正常生效

### Requirement: 与目标实例的 mod 组合共存
本 mod SHALL 能在目标实例现有的 mod 组合下加载并进入世界，该组合包含 Sodium、Lithium、FerriteCore、EntityCulling、Carbon、JEI、MouseTweaks 以及 Sinytra Connector 及其配套库。加载过程 MUST NOT 出现由本 mod 引起的崩溃或 mixin 冲突。

#### Scenario: 在目标实例中启动
- **WHEN** 把本 mod 放入目标实例并启动游戏、进入世界
- **THEN** 游戏不崩溃，日志中没有涉及本 mod 的错误

### Requirement: 魔杖在物品渲染优化下显示正确
在安装了 Carbon 的目标实例中，魔杖 SHALL 在以下所有位置显示正确的模型和贴图：第一人称手持、第三人称手持、物品栏图标、掉落在地上、物品展示框。点亮状态的切换 MUST 在这些位置同样正确显示。

#### Scenario: 各显示位置
- **WHEN** 在目标实例中分别以手持、物品栏、掉落和物品展示框的方式查看每根魔杖
- **THEN** 每个位置显示的模型和贴图都与设计一致，没有缺失、错位或变成紫黑方块

#### Scenario: 点亮状态切换
- **WHEN** 在目标实例中开关荧光闪烁
- **THEN** 手持魔杖的杖尖外观随之在发光和未发光之间切换

### Requirement: 咒语表现不被剔除优化吞掉
在安装了 Sodium 和 EntityCulling 的目标实例中，处于玩家视线内的咒语飞行物和咒语可见效果 MUST 正常显示。

#### Scenario: 视线内的飞行物
- **WHEN** 在目标实例中向空旷处施放投射形态咒语
- **THEN** 飞行物在整个飞行过程中可见

#### Scenario: 旁观他人的咒语
- **WHEN** 在目标实例中观看 20 格外另一名玩家施放投射形态咒语
- **THEN** 能看到飞行物及其命中效果

### Requirement: 合成配方可在 JEI 中查询
安装了 JEI 时，魔杖的合成、升级和更换杖芯配方，杖胚、魔法道具和蚀月祭坛的合成配方，以及咒语书的合成配方 SHALL 能在 JEI 中查到。

#### Scenario: 查询魔杖配方
- **WHEN** 玩家在 JEI 中查看新手魔杖的配方
- **THEN** JEI 显示其工作台合成配方，材料按魔杖的形状摆放

#### Scenario: 查询升级配方
- **WHEN** 玩家在 JEI 中查看符文法杖的配方
- **THEN** JEI 显示由学徒法杖和符文杖胚在锻造台升级的配方

#### Scenario: 查询杖胚配方
- **WHEN** 玩家在 JEI 中查看幽邃杖胚的配方
- **THEN** JEI 显示其工作台合成配方，其中包含巨怪獠牙

#### Scenario: 查询材料的用途
- **WHEN** 玩家在 JEI 中查看月长石的用途
- **THEN** JEI 列出使用月长石的全部配方

### Requirement: 魔法生物和植物在渲染优化下显示正确
在安装了 Sodium、EntityCulling 和 Carbon 的目标实例中，处于玩家视线内的魔法生物 MUST 正常显示模型、贴图和动作，魔法植物和蚀月祭坛 MUST 在每个生长阶段和状态下显示正确的模型，其中会发光的部分 MUST 照常发光。首领的血条 MUST 正常显示。

#### Scenario: 生物可见
- **WHEN** 在目标实例中用刷怪蛋依次生成五种魔法生物并从 20 格外观察
- **THEN** 每种生物都完整可见、有动作，没有消失、闪烁或变成紫黑方块

#### Scenario: 被遮挡后重新出现
- **WHEN** 在目标实例中一只摄魂怪从墙后飘到玩家视线内
- **THEN** 它在进入视线时立即显示

#### Scenario: 植物各阶段
- **WHEN** 在目标实例中查看四种魔法植物的每一个生长阶段
- **THEN** 每个阶段都显示各自的模型，开放的月露花在黑暗中可见发光

### Requirement: 魔法生物在专用服务端上正常运行
魔法生物的生成、行为、召唤和掉落 SHALL 全部由服务端裁定，并 MUST 能在专用服务端上运行，不因引用仅客户端存在的模型或动画而导致服务端启动失败或崩溃。

#### Scenario: 专用服务端上召唤首领
- **WHEN** 客户端连接只安装了 NeoForge 和本 mod 的专用服务端，使用巨怪诱饵并击败巨怪
- **THEN** 巨怪正常出现、作战和掉落，服务端日志中没有本 mod 引起的错误

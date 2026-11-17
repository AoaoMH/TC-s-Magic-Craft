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
安装了 JEI 时，魔杖和咒语书的合成配方 SHALL 能在 JEI 中查到。

#### Scenario: 查询魔杖配方
- **WHEN** 玩家在 JEI 中查看冬青木魔杖的配方
- **THEN** JEI 显示其合成配方

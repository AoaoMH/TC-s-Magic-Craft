# TC's Magic Craft

面向 Minecraft 26.1.2（NeoForge）的魔法模组：以“核心系统 + 主题内容包”组织架构，现已实装**巫师世界**（18 个咒语、魔杖体系、生物与魔法植物）与**奥术**（8 个实用及战斗咒语）两大内容包，包含完整的施法、天赋加点、首领战斗、世界生成与自研界面系统。

- **运行环境**：Minecraft `26.1.2`，NeoForge `26.1.2.126`，Mod ID `tcmagic`
- **前置依赖**：除 NeoForge 外无任何第三方前置模组（全部 UI 与渲染均为原生自研实现）
- **当前版本**：`0.0.1`（首版发布前维持 `0.0.1`）
- **OpenSpec 归档**：
  - 第一阶段基础架构与巫师体系：`openspec/changes/archive/2026-11-18-add-magic-mod-phase-1/`
  - 第二阶段法杖进阶与流派词条：`openspec/changes/archive/2026-11-19-add-staff-tiers-spell-builds/`
  - 第三阶段咒语重做与世界生态：`openspec/changes/archive/2026-11-20-refine-spells-add-world-content/`

## 核心特性

### 魔杖阶级、杖芯与词条法杖

- **五阶进阶法杖**：新手魔杖 → 学徒法杖 → 符文法杖 → 幽邃法杖 → 大法师法杖。除新手魔杖外，各阶均需按法杖造型合成对应**杖胚**，并在锻造台留空模板位进行升级（自动保留原杖芯）；主手持握提供最高 **+120% 咒语强度**与 **+15% 冷却缩减**。
- **六种独立杖芯**：凤凰羽毛（火）、独角兽毛（冰）、龙心弦（奥术）、夜骐尾毛（暗影）、雷鸟尾羽（雷）、巨怪须（土）。杖芯以 `tcmagic:wand_core` 数据组件存在，可在锻造台自由换芯，同时决定**魔杖攻击**的手感、伤害、特效、元素属性及额外加成。
- **六根词条法杖**：勘探者法杖、余烬法杖、霜语法杖、巨怪骨杖、蚀月法杖与老魔杖。仅能通过指定结构宝箱或首领战掉落获取，无法合成，主手持握时附带专属乘法词条（如“采集”标记冷却缩减与距离加成、“火”标记威力提升等）。

### 咒语、天赋与元素体系

- **26 个独立咒语**：巫师世界 18 个（荧光闪烁、漂浮咒、除你武器、昏昏倒地、盔甲护身、飞来咒、火焰熊熊、冰冻咒、霹雳爆炸、四分五裂、击退咒、愈合如初、减震止速、幻影移形、掘进咒、清水如泉、生长咒、修复如初）与奥术 8 个（连锁闪电、奥术飞弹、生命汲取、疾行咒、石肤咒、矿脉感知、熔炼咒、塑石术），覆盖开关、射线、投射、持续引导与自身五种施法形态。
- **17 个功能与元素标记**：分为 8 个功能标记与 9 个元素标记，用于驱动法杖词条过滤、天赋追加标记及生物弱点/抗性结算。
- **10 级线性天赋树**：每个咒语拥有数据包驱动的 10 级天赋（第 2、5、8 级为改变机制的关键行为节点，其余各级为双选分支），支持 `/reload` 热重载。
- **成长与属性**：施法熟练度驱动 1–40 级魔法成长（每级 +1 天赋点），可使用宝箱或首领掉落的**奥术启示**额外获取最多 10 点永久天赋点；内置**咒语强度、冷却缩减、施法距离、效果持续、作用范围、暴击几率** 6 项同步魔法属性。

### 生态生物、魔法植物与世界生成

- **普通魔法生物**：会偷袭施加漂浮的**康沃尔郡小精灵**、爱好闪亮物品且可用金粒驱动挖宝的**嗅嗅**、畏惧荧光闪烁并吸取生命与经验的**摄魂怪**。
- **两位多阶段首领**：使用**巨怪诱饵**召唤、可被漂浮咒/除你武器打断蓄力反制的**巨怪**；夜间在**蚀月祭坛**献祭召唤、周期性切换元素护盾并需对应元素破盾的**幽影大法师**。
- **四种魔法植物**：**曼德拉草**（采收尖叫伤害）、**白鲜**（可反复采叶）、**毒触手**（自动啃咬周围敌对怪物）、**月露花**（仅夜间露天开放发光）；连同 10 种魔法材料、5 种功能/召唤道具与 11 张原版结构宝箱战利品修饰表完整融入探索循环。

### 自研界面与操作说明

- **魔法快捷栏 HUD**：主手持杖时在屏幕底部显示鼠标左右键与 5 个快捷槽位的绑定状态、实时冷却遮罩与引导高亮。
- **圆形咒语轮盘**：默认内置**攻击**（`tcmagic:basic_attack`）与全部已学咒语，支持鼠标悬停与快捷按键绑定到左键、右键或快捷槽。
- **自适应魔典主面板**：随窗口缩放自适应 `360×220` 至 `520×300` 尺寸，提供**咒语书**、**天赋树**与**属性**三个分页。

所有按键均可在原版“按键设置 → 魔法”分类下重新绑定（左键未绑自定义咒语时默认触发魔杖攻击）：

| 默认按键 | 功能 |
| --- | --- |
| 鼠标左键 | 触发魔杖攻击，或施放绑定到左键的咒语 |
| 鼠标右键 | 施放绑定到右键的咒语 |
| `R` / `F` / `Z` / `X` / `C` | 快捷施法槽 1–5（持续引导类咒语支持按住引导、松开结束） |
| `V` | 打开咒语轮盘（支持按住选定松开即关，或短按切换常驻） |
| `K` | 打开魔法主面板（咒语书 / 天赋树 / 属性） |

管理员调试命令（需游戏管理员权限）：`/tcmagic spell <learn|forget>`、`/tcmagic progress setlevel`、`/tcmagic talent <reset|bonus>`。

## 开发环境

只需要本机有任意一个能运行 Gradle 的 JDK（17 及以上）。编译和运行游戏所需的 JDK 25 由 Gradle 首次构建时自动下载到 `~/.gradle/jdks`，不需要手动安装。

首次构建会下载并反编译 Minecraft，约需 4 分钟。

## 命令

在项目根目录执行（Windows 用 `./gradlew.bat`）：

| 命令 | 作用 |
| --- | --- |
| `./gradlew build` | 编译、跑单元测试并在 `build/libs` 产出 jar |
| `./gradlew test` | 只跑单元测试（JUnit，含架构约束与数据包校验测试） |
| `./gradlew runGameTestServer` | 启动无界面测试服务端跑全部游戏内测试，跑完自动退出；有失败则构建失败 |
| `./gradlew runServer` | 启动开发用专用服务端，工作目录为 `run/`，在控制台输入 `stop` 退出 |
| `./gradlew runClient` | 启动开发客户端 |

`runServer` 首次启动前需要在 `run/eula.txt` 中写入 `eula=true`。

## 目录

```
src/main/java/tc/magiccraft/
  TcMagic.java            通用入口
  core/                   与主题无关的魔法核心
  content/wizarding/      巫师世界内容包
  content/arcana/         奥术内容包
  client/                 仅客户端代码（入口 TcMagicClient）
src/main/resources/       资源和数据
src/main/templates/       mod 元数据模板，构建时填入 gradle.properties 的值
src/test/                 单元测试（含 ArchitectureTest 与数据一致性校验）
src/gametest/             游戏内测试，是独立的开发用 mod，不会打进发布的 jar
art/                      Blockbench 源文件，以及生成贴图和物品模型定义的脚本
docs/                     说明文档和验证记录
openspec/                 规划文档
```

## 美术资源

模型在 Blockbench 里做，源文件位于 `art/` 下，贴图、模型导出、配方、世界数据与按数据组件选颜色的物品模型定义由脚本生成（需要 Python 3.10 以上和 Pillow；运行 `art/blockbench/build.py` 需同时打开安装有 MCP 插件 `1.10.1` 的 Blockbench `5.2.2` 且无打开工程）：

- **Blockbench 源文件**：
  - 常规魔杖与法杖（`art/*.bbmodel`）：`novice_wand.bbmodel`、`apprentice_staff.bbmodel`、`runed_staff.bbmodel`、`umbral_staff.bbmodel`、`archmage_staff.bbmodel`
  - 词条法杖与老魔杖（`art/*.bbmodel`）：`prospector_staff.bbmodel`、`ember_staff.bbmodel`、`frostwhisper_staff.bbmodel`、`trollbone_staff.bbmodel`、`eclipse_staff.bbmodel`、`elder_wand.bbmodel`
  - 魔法生物（`art/entity/*.bbmodel`）：`cornish_pixie.bbmodel`、`niffler.bbmodel`、`dementor.bbmodel`、`troll.bbmodel`、`umbral_archmage.bbmodel`
  - 魔法植物与祭坛（`art/block/*.bbmodel`）：`mandrake.bbmodel`、`dittany.bbmodel`、`venomous_tentacula.bbmodel`、`moondew.bbmodel`、`eclipse_altar.bbmodel`
  - 设计参考与四角度预览图：`art/reference/staff-stages.png`、`art/preview/<名称>/`

| 命令 | 产出 |
| --- | --- |
| `python art/blockbench/build.py <名称...|creatures|blocks|staffs|all>` | 通过 Blockbench MCP 生成/导出 `.bbmodel`、方块与词条法杖 JSON 模型、生物 `Geometry`/`Animation` Java 代码、贴图与 `art/preview/` 四视角预览 |
| `python art/wand_textures.py all [预览拼图.png]` | 五阶魔杖与法杖的全部贴图（也可用 `<名称> <输出.png> [预览.png]` 单独生成） |
| `python art/flat_textures.py [预览.png]` | 咒语书贴图和状态效果图标 |
| `python art/ui_textures.py [预览.png]` | 27 个咒语及攻击图标、6 项属性图标与 38 个天赋/标记图标（优先导入 `art/ui-source/`，缺失时画像素版） |
| `python art/ui_panel_textures.py` | 主面板 5 组底板/控件贴图、7 组九宫格精灵图与 `.mcmeta`，并联动生成上述 UI 图标 |
| `python art/item_model_definitions.py` | `assets/tcmagic/items/` 下全部 11 根法杖、4 个杖胚、咒语书和普通物品的物品模型定义 |
| `python art/recipes.py` | 新手魔杖、杖胚、锻造升级、66 种换芯、道具、祭坛与咒语书配方（共 110 个） |
| `python art/world_data.py` | `data/tcmagic/` 下方块/玩法/生物战利品表、4 种野生植物配置与放置特征、7 个生物群系修饰、11 张宝箱注入表与 `neoforge:add_table` 全局战利品修饰（共 47 个） |

生物模型导出后的 Java 适配方式：只从 `art/blockbench/build.py` 导出的 `*Geometry.java`（部件树与 UV）与 `*Animation.java`（`AnimationDefinition` 常量）提取结构，手写继承 `EntityModel<CustomRenderState>` 的 `*Model.java`（在构造中调用 `.bake(root)` 并按原版 `FrogModel` 方式在 `setupAnim` 播放关键帧与步态动画），再由 `*Renderer.java` 在 `EntityRenderersEvent.RegisterRenderers` 注册。

模型元素预算说明：开放态月露花（`moondew_stage1`）实际元素数为 `10`（超出简报预算 `8`），因 5 片花瓣按 72° 各自独立建模（5 个）加上花茎、双叶、花萼与发光花心（5 个）。

法杖的外观是"阶级（物品）× 杖芯（组件）"的组合：五阶与词条法杖物品各自决定模型；杖芯是物品堆上的 `tcmagic:wand_core` 组件，决定饰环、晶体、符文和杖尖光的颜色。新增一种杖芯要改四处：`WandCores`、`art/item_model_definitions.py` 里的颜色表、两个语言文件、`art/recipes.py` 里的换芯配方。

## 玩法文档

- `docs/spells.md`：全部 26 个咒语的效果、默认数值、配置项和获得方式。
- `docs/spell-talents.md`：咒语天赋数据包格式、校验规则与示例。
- `docs/wands.md`：五阶与词条法杖加成、杖胚与升级材料及六种杖芯的攻击和属性说明。
- `docs/items.md`：十种魔法材料的来源用途、消耗与召唤道具、蚀月祭坛、`tcmagic:niffler_loved` 标签与宝箱注入表。
- `docs/plants.md`：四种魔法植物的种植、采集、特殊效果与野生分布。
- `docs/creatures.md`：普通魔法生物与两位首领（巨怪、幽影大法师）的属性、招式、掉落、元素亲和、与咒语的互动及配置项。
- `docs/api-notes.md`：Minecraft `26.1.2` / NeoForge `26.1.2.126` API 源码对照备忘。
- `docs/verification.md`：依赖外部环境的验证记录与自动化验收结果。

## 分层约束

由 `ArchitectureTest` 在每次 `test` 时检查：

- `core` 不得引用 `content`
- `client` 以外的代码不得引用 `client`
- 各 `content` 内容包（如 `wizarding` 与 `arcana`）之间不得相互引用

## 写游戏内测试

在 `src/gametest/java` 下新建一个类，在其 `register()` 中调用 `TcMagicGameTests.test("分组/名称", helper -> { ... })`，并在 `TcMagicGameTests` 的构造函数里调用这个 `register()`。测试在一个空结构中运行，`helper` 的坐标相对于该结构原点。

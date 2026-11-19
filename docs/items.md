# 魔法材料与道具

本页记录魔法材料、消耗道具及召唤道具的来源、用途与配方。

## 魔法材料

| 材料 | 标识 | 来源 | 用途 |
|---|---|---|---|
| 月露 | `tcmagic:moondew_drop` | 月露花 | 学徒杖胚、白鲜香精、蚀月祭品 |
| 白鲜叶 | `tcmagic:dittany_leaf` | 白鲜 | 白鲜香精 |
| 曼德拉草根 | `tcmagic:mandrake_root` | 曼德拉草 | 尖叫曼德拉草、巨怪诱饵 |
| 毒触手叶 | `tcmagic:tentacula_leaf` | 毒触手 | 幽邃杖胚 |
| 小精灵之翼 | `tcmagic:pixie_wing` | 康沃尔郡小精灵 | 符文杖胚、蚀月祭品 |
| 月长石 | `tcmagic:moonstone` | 嗅嗅挖宝、宝箱 | 符文杖胚、大法师杖胚、蚀月祭坛 |
| 幽影织布 | `tcmagic:dementor_shroud` | 摄魂怪、幽影大法师 | 幽邃杖胚、蚀月祭坛、蚀月祭品 |
| 巨怪獠牙 | `tcmagic:troll_tusk` | 巨怪 | 幽邃杖胚、蚀月祭坛 |
| 巨怪须 | `tcmagic:troll_whisker` | 巨怪 | 第六种杖芯的材料 |
| 蚀月之核 | `tcmagic:eclipse_core` | 幽影大法师 | 大法师杖胚 |

## 道具

### 白鲜香精（`tcmagic:essence_of_dittany`）

- **堆叠上限**：16
- **效果**：饮用 1.6 秒后立即回复 8 点生命，移除中毒和凋零效果，并返还一个玻璃瓶。
- **冷却**：饮用后冷却 10 秒。
- **合成配方**（工作台，无序）：白鲜叶 ×2、月露 ×1、玻璃瓶 ×1。

### 奥术启示（`tcmagic:arcane_insight`）

- **堆叠上限**：16
- **效果**：使用后永久获得 1 个额外天赋点，每名玩家上限 10 个（由服务端配置 `talents.max_bonus_points` 控制）；达到上限时不消耗并提示。
- **获取途径**：结构宝箱与首领掉落（不可合成）。

### 尖叫曼德拉草（`tcmagic:screaming_mandrake`）

- **堆叠上限**：16
- **效果**：可投掷道具。落地或命中生物时发出尖叫，使落点 6 格内除投掷者外的生物昏迷 4 秒；免疫控制的生物不受影响，对其他玩家是否生效遵循服务端 PvP 设置。
- **冷却**：投掷后冷却 1 秒。
- **合成配方**（工作台，无序）：曼德拉草根 ×1、花盆 ×1。

### 巨怪诱饵（`tcmagic:troll_bait`）

- **堆叠上限**：16
- **效果**：在主世界对地面使用后，若当前不为和平难度且周围 6–10 格内存在可站立的空旷位置，则消耗 1 个诱饵并触发冷却（3 秒），伴随咆哮声与烟雾粒子在 3 秒（60 刻）后召唤巨怪。非主世界、和平难度或空间不足时不消耗物品并给出提示。
- **合成配方**（工作台，无序）：腐肉 ×3、骨头 ×1、曼德拉草根 ×1、南瓜 ×1。

### 蚀月祭品（`tcmagic:eclipse_offering`）

- **堆叠上限**：16
- **效果**：夜间对上方 3 格无实心方块遮挡且 48 格内没有存活幽影大法师的**蚀月祭坛**使用后，消耗 1 个祭品并触发冷却（3 秒），在 3 秒（60 刻）后于祭坛上方召唤幽影大法师，祭坛保留。白天、和平难度、祭坛上方受阻或附近已有幽影大法师时不消耗物品并给出提示。
- **合成配方**（工作台，无序）：月露 ×2、幽影织布 ×1、小精灵之翼 ×1、紫水晶碎片 ×1。

### 蚀月祭坛（`tcmagic:eclipse_altar`）

- **方块属性**：需要镐采集，硬度 `4.0`、爆炸抗性 `12.0`，持续发出亮度 `5` 的光芒，可被破坏并掉落自身。
- **合成配方**（工作台，有序）：上行 `幽影织布 / 月长石 / 幽影织布`，中行 `黑曜石 / 巨怪獠牙 / 黑曜石`，下行 `黑曜石 ×3`。

## 生物偏好物品标签

### `tcmagic:niffler_loved`

定义在 `data/tcmagic/tags/item/niffler_loved.json`，决定嗅嗅主动跟随并拾入口袋的闪亮物品（可由数据包增减），默认包含：

- `minecraft:gold_nugget`、`minecraft:gold_ingot`、`minecraft:raw_gold`
- `minecraft:emerald`、`minecraft:diamond`、`minecraft:amethyst_shard`
- `tcmagic:moonstone`

## 宝箱注入表

通过 `data/tcmagic/loot_modifiers/*.json` 的 `neoforge:add_table` 修饰器向 11 张原版宝箱战利品表追加独立抽取，不改动原有战利品池。宝箱中生成的词条法杖已写入对应出厂杖芯（勘探者法杖无杖芯）：

| 原版战利品表 | 追加物品与几率 |
|---|---|
| `minecraft:chests/abandoned_mineshaft` | 勘探者法杖（无杖芯）5%；月长石 1–2 个 20%；曼德拉草幼苗 1–3 个 20% |
| `minecraft:chests/simple_dungeon` | 月长石 1–2 个 25%；奥术启示 3% |
| `minecraft:chests/nether_bridge` | 余烬法杖（凤凰羽毛杖芯）6% |
| `minecraft:chests/bastion_treasure` | 余烬法杖（凤凰羽毛杖芯）15%；奥术启示 8% |
| `minecraft:chests/igloo_chest` | 霜语法杖（独角兽毛杖芯）25% |
| `minecraft:chests/ancient_city` | 霜语法杖（独角兽毛杖芯）8%；奥术启示 8% |
| `minecraft:chests/jungle_temple` | 毒触手种子 1–3 个 50% |
| `minecraft:chests/stronghold_library` | 奥术启示 10% |
| `minecraft:chests/end_city_treasure` | 老魔杖（夜骐尾毛杖芯）3%；奥术启示 10% |
| `minecraft:chests/village/village_plains_house` | 白鲜 1–2 个 20%；月露花 1–2 个 20% |
| `minecraft:chests/village/village_taiga_house` | 白鲜 1–2 个 20%；月露花 1–2 个 20% |

## 种植物品与植株产物

| 物品 | 标识 | 对应植物 | 说明 |
|---|---|---|---|
| 曼德拉草幼苗 | `tcmagic:mandrake_seedling` | 曼德拉草 | 种在耕地上；成熟收获曼德拉草根与幼苗 |
| 白鲜 | `tcmagic:dittany` | 白鲜 | 种在草方块、泥土或苔藓上；成熟右键采摘白鲜叶 |
| 毒触手种子 | `tcmagic:tentacula_seeds` | 毒触手 | 种在草方块、泥土、苔藓或灰化土上；成熟用剪刀或四分五裂采集毒触手叶 |
| 月露花 | `tcmagic:moondew` | 月露花 | 同原版花种植；夜间露天开放，右键采集月露 |

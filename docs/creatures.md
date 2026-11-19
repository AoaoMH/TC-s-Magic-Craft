# 魔法生物

本 mod 为主世界加入多种魔法生物与首领。下方数值均为服务端配置文件 `tcmagic-server.toml` 中 `[creatures.*]` 节的默认值；掉落表、自然生成和元素亲和均由数据包定义，可被数据包覆盖。

## 普通魔法生物

### 生物总览

| 生物 | 标识 | 立场 | 最大生命 | 护甲 | 体型（宽×高） | 经验 | 和平难度 |
|---|---|---|---|---|---|---|---|
| 康沃尔郡小精灵 | `tcmagic:cornish_pixie` | 敌对 | 8.0 | 0.0 | 0.5×0.6 | 3 | 消失 |
| 嗅嗅 | `tcmagic:niffler` | 友好 | 10.0 | 0.0 | 0.6×0.5 | 1–3 | 保留 |
| 摄魂怪 | `tcmagic:dementor` | 敌对 | 40.0 | 4.0 | 0.7×2.4 | 10 | 消失 |

### 康沃尔郡小精灵（`tcmagic:cornish_pixie`）

- **行为**：会飞行的敌对生物，成群在森林夜色中活动。会绕着目标不规则飞行并近战攻击，每次造成 2.0 点近战伤害；命中玩家时有 25% 几率施加 1 秒（20 刻）漂浮效果；受击后会短暂飞离再回来。
- **元素亲和**：弱点冰（`tcmagic:weak_to/ice`，受到 1.5 倍冰属性伤害）。
- **掉落**：`tcmagic:entities/cornish_pixie` —— 小精灵之翼（`tcmagic:pixie_wing`）0–1 个，抢夺每级上限 +1。
- **服务端配置（`[creatures.cornish_pixie]`）**：
  - `max_health` = `8.0`
  - `attack_damage` = `2.0`
  - `levitation_chance` = `0.25`
  - `levitation_ticks` = `20`

### 嗅嗅（`tcmagic:niffler`）

- **行为**：友好生物，不可繁殖。会闲逛并跟随手持“嗅嗅喜欢的物品”（标签 `tcmagic:niffler_loved`，默认含金粒、金锭、粗金、绿宝石、钻石、紫水晶碎片、月长石）的玩家，将 6.0 格内地上对应的掉落物拾入随实体存档的 9 格口袋；死亡时口袋物品全部掉出。
- **挖宝**：对非挖宝且非休息状态的嗅嗅右键使用金粒，会消耗 1 个金粒并在原地挖掘 3 秒（60 刻），完成后吐出一份 `tcmagic:gameplay/niffler_dig` 战利品（含铁粒、金粒、粗铜、月长石、青金石、紫水晶碎片、绿宝石、曼德拉草幼苗、钻石），随后休息 2 分钟（2400 刻）。
- **与咒语互动**：对嗅嗅施放**漂浮咒**时，嗅嗅会抖出口袋里的全部物品并照常被举起。
- **服务端配置（`[creatures.niffler]`）**：
  - `max_health` = `10.0`
  - `pickup_range` = `6.0`
  - `dig_ticks` = `60`
  - `rest_ticks` = `2400`

### 摄魂怪（`tcmagic:dementor`）

- **行为**：离地漂浮的敌对生物。
  - **寒意**：每 20 刻给 8.0 格内未受荧光闪烁保护的玩家施加持续的黑暗与缓慢 I。
  - **摄魂**：贴近目标 2.0 格内开始引导 2 秒（40 刻），完成时造成 6.0 点魔法伤害、吸取 1 级玩家经验并为自身回复 6.0 点生命。引导期间目标拉开超过 3.0 格，或摄魂怪单次受到 6.0 点及以上实际伤害时引导中断。
- **与咒语互动**：玩家的**荧光闪烁**生效期间，摄魂怪不会进入该玩家周围等于荧光闪烁作用范围（基础 8.0 格，可由天赋与法杖放大）的区域，已在圈内的会被逼退，且该玩家免疫寒意效果。
- **元素亲和**：弱点光（`tcmagic:weak_to/light`）；抗性暗影（`tcmagic:resists/shadow`）、冰（`tcmagic:resists/ice`）。
- **掉落**：`tcmagic:entities/dementor` —— 幽影织布（`tcmagic:dementor_shroud`）1–2 个，抢夺每级上限 +1。
- **服务端配置（`[creatures.dementor]`）**：
  - `max_health` = `40.0`
  - `armor` = `4.0`
  - `chill_radius` = `8.0`
  - `drain_range` = `2.0`
  - `drain_break_range` = `3.0`
  - `drain_channel_ticks` = `40`
  - `drain_damage` = `6.0`
  - `drain_heal` = `6.0`
  - `drain_interrupt_damage` = `6.0`

## 首领生物

### 首领总览与通用规则

| 首领 | 标识 | 最大生命 | 护甲 | 体型（宽×高） | 经验 | 召唤方式 | 和平难度 |
|---|---|---|---|---|---|---|---|
| 巨怪 | `tcmagic:troll` | 200.0 | 8.0 | 1.8×3.6 | 100 | 主世界地面使用巨怪诱饵 | 消失 / 不可召唤 |
| 幽影大法师 | `tcmagic:umbral_archmage` | 400.0 | 6.0 | 0.7×2.2 | 300 | 夜间对蚀月祭坛使用蚀月祭品 | 消失 / 不可召唤 |

- **通用规则（`BossController`）**：不自然生成，不因玩家远离而消失（`removeWhenFarAway = false`、`requiresCustomPersistence = true`），和平难度下自动移除。战斗时向附近玩家显示带名称的 `ServerBossEvent` 血条，加入 `tcmagic:control_immune` 标签免疫控制效果。连续超过 `20` 秒（`400` 刻）没有有效目标时回满生命并重置战斗状态。
- **共享配置（`[creatures.boss]`）**：
  - `reset_ticks` = `400`

### 巨怪（`tcmagic:troll`）

- **召唤**：在主世界对开阔地面使用**巨怪诱饵**（`tcmagic:troll_bait`），触发 roar 音效与烟雾预兆，3 秒（60 刻）后在周围 6–10 格可站立位置生成。
- **基础抗性**：免疫击退（击退抗性 `1.0`），跨越高度 `1.0`。
- **招式**：
  - **挥棒**：目标进入 `3.0` 格内（间隔 `30` 刻）挥棒近战，造成 `12.0` 点物理伤害；被缴械徒手时伤害减半（`6.0`）。
  - **砸地**：持有棒子且目标在 `8.0` 格内（基础间隔 `200` 刻）时停步举棒蓄力 `1.5` 秒（`30` 刻），随后猛击地面，对 `6.0` 格内**站在地面上**的目标造成 `10.0` 点物理伤害并向上抛起；跑出 6 格或起跳腾空可躲开。
  - **掷石**：目标位于 `8.0`–`20.0` 格且有视线（基础间隔 `120` 刻）时掷出石块投掷物（`BossProjectileEntity`，显示圆石），造成 `8.0` 点物理投掷伤害；可被**盔甲护身**弹反挡下。
  - **狂暴**：生命低于 `30%` 时移动速度提高 `30%`，砸地与掷石间隔缩短 `30%`。
- **与咒语互动（`SpellReactive`）**：
  - 砸地蓄力期间被**漂浮咒**指中：取消砸地，棒子脱手砸中自己受到 `30.0` 点魔法伤害并昏迷 `5` 秒（`100` 刻），昏迷期间受到的伤害提高 `50%`。
  - 砸地蓄力期间被**除你武器**命中：取消砸地并将棒子击飞 `12` 秒（`240` 刻），期间徒手作战（近战减半且不能砸地）。
  - 非砸地蓄力期间上述咒语不触发夺棒或缴械，按常规咒语结算。
- **元素亲和**：弱点火（`tcmagic:weak_to/fire`）；抗性土（`tcmagic:resists/earth`）。
- **掉落（`tcmagic:entities/troll`）**：巨怪獠牙（`tcmagic:troll_tusk`）2–3 个、巨怪须（`tcmagic:troll_whisker`）50% 几率 1 个、奥术启示（`tcmagic:arcane_insight`）1 个、巨怪骨杖（`tcmagic:trollbone_staff`，带 `tcmagic:troll_whisker` 出厂杖芯）20% 几率 1 根。
- **服务端配置（`[creatures.troll]`）**：
  - `max_health` = `200.0`
  - `armor` = `8.0`
  - `swing_damage` = `12.0`
  - `swing_range` = `3.0`
  - `swing_interval_ticks` = `30`
  - `slam_interval_ticks` = `200`
  - `slam_windup_ticks` = `30`
  - `slam_radius` = `6.0`
  - `slam_damage` = `10.0`
  - `throw_interval_ticks` = `120`
  - `throw_min_range` = `8.0`
  - `throw_max_range` = `20.0`
  - `throw_damage` = `8.0`
  - `enrage_health_fraction` = `0.30`
  - `enrage_speed_bonus` = `0.30`
  - `enrage_cooldown_reduction` = `0.30`
  - `levitate_punish_damage` = `30.0`
  - `stun_ticks` = `100`
  - `stun_vulnerability_bonus` = `0.50`
  - `disarm_ticks` = `240`

### 幽影大法师（`tcmagic:umbral_archmage`）

- **召唤**：夜间对上方 3 格无遮挡的**蚀月祭坛**使用**蚀月祭品**（`tcmagic:eclipse_offering`），48 格内不能已存在存活的幽影大法师；触发仪式音效与粒子后延迟 3 秒（60 刻）在祭坛上方生成。
- **元素护盾（`SpellReactive`）**：
  - 出场以及生命首次降到 `75%`、`50%`、`25%`（且当前无护盾）时各展开一层护盾，元素从**火、冰、雷、奥术**中随机选取且不与上一层重复；血条标题与颜色以及环绕碎片会同步显示当前元素。
  - 护盾存在期间免疫一切常规伤害；只有带有对应元素标记的咒语或对应元素杖芯的攻击命中可累积破盾次数（默认 `3` 次），破盾后昏迷 `6` 秒（`120` 刻），昏迷期间受到的伤害提高 `25%`。
  - 若 `25` 秒（`500` 刻）内未被击破，护盾自行消散且不触发昏迷。
- **招式**：
  - **暗影飞弹**：保持约 `8.0` 格悬停交战，定期（`60` 刻）连发 `3` 枚暗影飞弹（`BossProjectileEntity`，显示回响碎片），每枚造成 `6.0` 点魔法伤害；可被**盔甲护身**弹反挡下。
  - **幻影移形**：目标靠近到 `4.0` 格内且冷却（`120` 刻）就绪时瞬移至 `10.0`–`14.0` 格外的安全位置。
  - **生命汲取**：目标在 `10.0` 格内、有视线且未开启盔甲护身时（冷却 `240` 刻）引导 `3` 秒（`60` 刻），每秒造成 `4.0` 点魔法伤害并为自身回复等量生命；躲入实心方块后阻断视线或展开**盔甲护身**即可立即打断。
  - **召唤增援**：生命首次降到 `50%` 和 `25%` 时各在身旁召唤 `2` 只摄魂怪。
- **元素亲和**：抗性暗影（`tcmagic:resists/shadow`）。
- **掉落（`tcmagic:entities/umbral_archmage`）**：蚀月之核（`tcmagic:eclipse_core`）1 个、奥术启示（`tcmagic:arcane_insight`）2 个、幽影织布（`tcmagic:dementor_shroud`）4–6 个、蚀月法杖（`tcmagic:eclipse_staff`，带 `tcmagic:thestral_tail_hair` 出厂杖芯）25% 几率 1 根。
- **服务端配置（`[creatures.umbral_archmage]`）**：
  - `max_health` = `400.0`
  - `armor` = `6.0`
  - `bolt_interval_ticks` = `60`
  - `bolt_damage` = `6.0`
  - `bolt_burst_count` = `3`
  - `blink_trigger_range` = `4.0`
  - `blink_interval_ticks` = `120`
  - `blink_min_distance` = `10.0`
  - `blink_max_distance` = `14.0`
  - `drain_interval_ticks` = `240`
  - `drain_range` = `10.0`
  - `drain_channel_ticks` = `60`
  - `drain_damage_per_sec` = `4.0`
  - `shield_hits_required` = `3`
  - `shield_duration_ticks` = `500`
  - `stun_ticks` = `120`
  - `stun_vulnerability_bonus` = `0.25`
  - `summon_dementors_per_phase` = `2`

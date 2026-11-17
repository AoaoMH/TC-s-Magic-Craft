# 天赋树数据包格式说明

本 mod 的天赋树完全由服务端数据包定义，支持热重载（`/reload`）并自动同步至所有在线玩家。

## 文件路径与选取规则

- 放置路径：`data/<命名空间>/talent_trees/<名称>.json`
- 默认路径：`data/tcmagic/talent_trees/default.json`
- 若存在 `tcmagic:default`，服务端优先加载该文件；否则按命名空间字典序加载首个通过校验的文件。
- 校验失败的 JSON 会在服务端日志输出错误并被拒绝，不会导致服务器或客户端崩溃。

## 校验规则

1. `nodes` 列表不能为空；
2. 每个节点的 `id` 必须全局唯一；
3. 每个节点的 `cost` 必须大于等于 `1`；
4. `prerequisites` 中引用的所有节点 ID 必须存在于同一份天赋树中，且不能依赖自身，也不能形成任何环（确保每个节点均可从根节点到达）；
5. 每个修饰符引用的 `attribute` 必须是已注册的实体属性，且 `amount` 为有限浮点数。

## 四项内置魔法属性

| 属性 ID | 说明 | 基础值 |
|---|---|---|
| `tcmagic:spell_power` | 咒语强度（按倍率延长效果持续时间） | `1.0` |
| `tcmagic:cooldown_reduction` | 冷却缩减（按比例缩减冷却，实际生效上限 50%） | `0.0` |
| `tcmagic:cast_range` | 施法距离（按倍率扩大施法射程） | `1.0` |
| `tcmagic:proficiency_gain` | 熟练度加成（按倍率提升获得的熟练度） | `1.0` |

## 修饰符运算类型（`operation`）

- `add_value`（默认）：直接相加到基础值
- `add_multiplied_base`：按基础值百分比加成
- `add_multiplied_total`：按当前总值百分比乘算

## 示例 JSON

```json
{
  "nodes": [
    {
      "id": "example:root_spark",
      "name": "奥术启蒙",
      "description": "点亮初阶魔力回路，提升施法效率。",
      "x": 0,
      "y": 0,
      "cost": 1,
      "prerequisites": [],
      "modifiers": [
        {
          "attribute": "tcmagic:proficiency_gain",
          "amount": 0.1,
          "operation": "add_value"
        }
      ],
      "icon": "tcmagic:textures/gui/spell/lumos.png"
    },
    {
      "id": "example:swift_cast",
      "name": "疾风吟唱",
      "description": "缩短咒语冷却时间，并延伸施法距离。",
      "x": 72,
      "y": 0,
      "cost": 1,
      "prerequisites": ["example:root_spark"],
      "modifiers": [
        {
          "attribute": "tcmagic:cooldown_reduction",
          "amount": 0.08,
          "operation": "add_value"
        },
        {
          "attribute": "tcmagic:cast_range",
          "amount": 0.15,
          "operation": "add_value"
        }
      ],
      "icon": "tcmagic:textures/gui/spell/expelliarmus.png"
    }
  ]
}
```

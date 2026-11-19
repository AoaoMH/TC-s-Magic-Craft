# Spec Delta

## MODIFIED Requirements

### Requirement: 咒语书可在生存模式获得
本 mod 的每一个咒语的咒语书 SHALL 有一个只使用原版材料的合成配方，并 MUST 出现在创造模式物品栏的本 mod 分页中。不同咒语的配方材料 MUST 互不相同。

#### Scenario: 合成咒语书
- **WHEN** 生存模式玩家在工作台放入某咒语书配方所需的材料
- **THEN** 输出栏出现对应咒语的咒语书

#### Scenario: 全部咒语都有配方
- **WHEN** 检查本 mod 的 26 个咒语
- **THEN** 每个咒语都有咒语书配方，且没有两个配方使用相同的材料

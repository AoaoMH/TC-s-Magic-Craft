# 验证记录

需要肉眼确认或依赖外部环境的结果记在这里。每条写明日期、环境和结论。

## Blockbench MCP 连接诊断（任务 16.1）

- 日期：2026-11-19
- 环境：Blockbench 5.2.2，MCP 插件 1.10.1，端点 `http://127.0.0.1:3000/bb-mcp`
- 结论：已连接，可用。没有打开工程时列出 17 个工具，打开工程后列出 68 个工具。
- 做法：全部模型由 `art/blockbench/build.py` 通过 MCP 驱动真实的 Blockbench 生成，并用它自己的导出器导出（生物用 Modded Entity 导出器，方块和法杖用 Java Block/Item 导出器）。
- 已确认的限制：`risky_eval` 拒绝带注释或 `console.` 的脚本；新建的 Java Block/Item 工程默认目标版本是 26.3，脚本里改为 26.1；带旋转的方块在实体导出里会变成名为 `<方块名>_r1` 的子部件。

## `refine-spells-add-world-content` 整体验收与自动化测试记录

- 日期：2026-11-20
- 环境：Minecraft 26.1.2 + NeoForge 26.1.2.126；客户端实机验收环境为目标实例 `My26.1.2`（`tcmagic-0.0.1.jar`）
- 自动化测试：
  - `./gradlew.bat test --rerun-tasks --console=plain`：186 个 JUnit 单元测试全部通过（0 skipped、0 failures、0 errors）。
  - `./gradlew.bat build runGameTestServer --console=plain`：构建通过，316 个 GameTest 全部通过。
  - `openspec validate "refine-spells-add-world-content" --strict`：通过。
- 实机验收结论：用户于 2026-11-20 确认客户端与世界内容全部验收完毕。

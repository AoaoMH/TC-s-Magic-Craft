# TC's Magic Craft

魔法 mod。第一阶段内容为巫师世界（哈利波特）主题：魔杖、施法、自研界面和天赋加点。

- Minecraft 26.1.2，NeoForge 26.1.2.126，mod id `tcmagic`
- 除 NeoForge 外没有其他依赖
- 规划和进度见 `openspec/changes/add-magic-mod-phase-1/`

## 环境

只需要本机有任意一个能运行 Gradle 的 JDK（17 及以上）。编译和运行游戏所需的 JDK 25 由 Gradle 首次构建时自动下载到 `~/.gradle/jdks`，不需要手动安装。

首次构建会下载并反编译 Minecraft，约需 4 分钟。

## 命令

在项目根目录执行（Windows 用 `./gradlew.bat`）：

| 命令 | 作用 |
| --- | --- |
| `./gradlew build` | 编译、跑单元测试并在 `build/libs` 产出 jar |
| `./gradlew test` | 只跑单元测试（JUnit，含架构约束测试） |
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
  client/                 仅客户端代码（入口 TcMagicClient）
src/main/resources/       资源和数据
src/main/templates/       mod 元数据模板，构建时填入 gradle.properties 的值
src/test/                 单元测试
src/gametest/             游戏内测试，是独立的开发用 mod，不会打进发布的 jar
art/                      Blockbench 源文件，以及生成贴图和物品模型定义的脚本
docs/                     说明文档和验证记录
openspec/                 规划文档
```

## 美术资源

模型在 Blockbench 里做，源文件是 `art/*.bbmodel`。贴图和按数据组件选颜色的物品模型定义由脚本生成（需要 Python 3.10 以上和 Pillow），改了脚本后重新运行：

| 命令 | 产出 |
| --- | --- |
| `python art/wand_textures.py <holly\|vine\|hawthorn> <输出.png> <预览.png>` | 一种木材的魔杖贴图 |
| `python art/flat_textures.py <预览.png>` | 咒语书贴图和状态效果图标 |
| `python art/item_model_definitions.py` | `assets/tcmagic/items/` 下魔杖和咒语书的定义 |

魔杖的外观是"木材 × 杖芯"的组合：木材是物品，决定模型；杖芯是物品堆上的 `tcmagic:wand_core` 组件，决定饰环和杖尖光的颜色。新增一种杖芯要改三处：`WandCores`、`art/item_model_definitions.py` 里的颜色表、两个语言文件，另加配方。

## 玩法文档

- `docs/spells.md`：六个咒语的效果、默认数值、配置项和获得方式。
- `docs/talent-tree-format.md`：天赋树数据包格式、校验规则与示例。
## 分层约束

由 `ArchitectureTest` 在每次 `test` 时检查：

- `core` 不得引用 `content`
- `client` 以外的代码不得引用 `client`

## 写游戏内测试

在 `src/gametest/java` 下新建一个类，在其 `register()` 中调用 `TcMagicGameTests.test("分组/名称", helper -> { ... })`，并在 `TcMagicGameTests` 的构造函数里调用这个 `register()`。测试在一个空结构中运行，`helper` 的坐标相对于该结构原点。

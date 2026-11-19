# 主面板贴图：生成提示词

K 面板改成贴图界面后需要下面 8 组静态图。每组给了用途、游戏内尺寸和可以直接交给图片模型的提示词。

## 怎么用

1. 每组单独生成一张图。先生成第 1 组（底板），满意后把它作为风格参考图附在后面每一组的请求里，保证整套一致。
2. 生成结果原样存到 `art/ui-source/`，文件名用每组标题里的名字，例如 `art/ui-source/panel_frame.png`。不需要自己裁剪和缩小。
3. 实现阶段的脚本 `art/ui_panel_textures.py` 会按洋红色背景把每个元素抠出来，缩到游戏内尺寸并压到统一色板。所以**背景必须是纯洋红色 `#FF00FF`**，元素之间要留出空隙，元素本身不要用洋红色。
4. 贴图没到位时脚本会画一套占位图，界面功能不受影响，之后随时可以替换。

图片模型画不出严格对齐的像素格，所以提示词要求"看起来像放大的像素画"，真正的像素对齐由脚本缩小时完成。出图尺寸建议不小于游戏内尺寸的 4 倍。

第 7、8 组是 16×16 的小图标。这么小的图由模型生成后缩小，细节通常会糊，现有 6 个咒语图标是在 `art/ui_textures.py` 里逐像素画的。建议先用模型出图当参考，缩小后不清楚的再由脚本重画。

## 共用风格段

下面每条提示词开头都带这一段，已经写进各条里，不用另外拼接。

> Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Limited palette: deep midnight indigo (#141a2e) and dark navy (#0c1020) for surfaces, aged antique gold (#c9a24a, shadow #7a5a22, highlight #f2d98a) for trim, glowing cyan (#7ce8ff) for magical accents, a little muted violet (#6b4fa0). Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

## 1. `panel_frame` 主面板底板

- 用途：整个面板的背景，分页内容画在它的内框里。
- 游戏内尺寸：360×220。出图比例约 16:10。

```
Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Limited palette: deep midnight indigo (#141a2e) and dark navy (#0c1020) for surfaces, aged antique gold (#c9a24a, shadow #7a5a22, highlight #f2d98a) for trim, glowing cyan (#7ce8ff) for magical accents, a little muted violet (#6b4fa0). Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

One single wide rectangular window panel, aspect ratio 18:11, centered, filling about 90% of the image. It is the cover-plate of a wizard's spellbook used as a menu background. A thin ornate antique-gold border runs around the whole rectangle, about 3% of the panel height thick, with a small cut cyan crystal set into each of the four corners and a short gold filigree flourish beside each corner. Inside the border the surface is a plain dark midnight-indigo vellum, almost uniform, with only a very faint scattering of tiny dim star dots and one barely visible constellation line pattern, so that light-colored text placed on top stays easy to read. A slim vertical gold divider line with a tiny diamond in its middle splits the interior into a narrow left column (one third of the width) and a wide right area (two thirds). The top 12% of the interior is a slightly darker header band separated by a thin gold line. No icons, no buttons, no book pages, no ribbon, nothing else inside. The panel edges are perfectly straight and axis-aligned.
```

## 2. `panel_tabs` 分页标签

- 用途：咒语书、天赋、属性三个分页的标签，三种状态。
- 游戏内尺寸：每个 88×22，竖排三个。

```
Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Limited palette: deep midnight indigo (#141a2e) and dark navy (#0c1020) for surfaces, aged antique gold (#c9a24a, shadow #7a5a22, highlight #f2d98a) for trim, glowing cyan (#7ce8ff) for magical accents, a little muted violet (#6b4fa0). Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

Three menu tab buttons stacked vertically in one column with a clear magenta gap between them. All three have exactly the same shape and size: a wide flat tab, aspect ratio 4:1, with a flat bottom edge and the two top corners cut diagonally, like a bookmark tab sticking up from a book. Top tab, idle state: dark navy fill, thin dull gold outline. Middle tab, hovered state: slightly lighter indigo fill, brighter gold outline. Bottom tab, selected state: midnight-indigo fill, bright gold outline, a thin glowing cyan line along the top edge and a tiny cyan gem centered on the top edge. The inside of every tab is empty and plain so a label can be drawn on it later.
```

## 3. `list_rows` 列表行

- 用途：左栏咒语列表每一行的底框，三种状态。
- 游戏内尺寸：每个 118×22，竖排三个。

```
Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Limited palette: deep midnight indigo (#141a2e) and dark navy (#0c1020) for surfaces, aged antique gold (#c9a24a, shadow #7a5a22, highlight #f2d98a) for trim, glowing cyan (#7ce8ff) for magical accents, a little muted violet (#6b4fa0). Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

Three long horizontal list row plates stacked vertically in one column with a clear magenta gap between them. All three are the same size, aspect ratio about 5.4:1, plain rectangles with a one-pixel bevel. Top row, idle: dark navy fill with a very subtle darker outline, no gold. Middle row, hovered: indigo fill with a thin dull gold outline. Bottom row, selected: indigo fill, bright gold outline, a small gold arrowhead notch on the left edge pointing right, and a faint cyan glow line along the bottom edge. At the left end of every row there is a slightly recessed darker square the height of the row, reserved for an icon. The rest of each row is empty and plain.
```

## 4. `icon_frames` 咒语图标框

- 用途：咒语图标外框，三种状态：普通、选中、未学会。
- 游戏内尺寸：每个 22×22，横排三个，内部留 16×16 放图标。

```
Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Limited palette: deep midnight indigo (#141a2e) and dark navy (#0c1020) for surfaces, aged antique gold (#c9a24a, shadow #7a5a22, highlight #f2d98a) for trim, glowing cyan (#7ce8ff) for magical accents, a little muted violet (#6b4fa0). Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

Three square icon slot frames in one horizontal row with a clear magenta gap between them, all exactly the same size. Each is a square frame whose border is about one seventh of its width, with a flat dark navy empty center where an icon will be placed later. Left frame, normal: dull antique-gold border with slightly darker corners. Middle frame, selected: bright gold border with a small cyan gem at the middle of each of the four sides and a thin cyan inner outline. Right frame, locked: dark grey-blue iron border with no gold, and a small simple padlock shape in the bottom-right corner overlapping the border. Nothing inside the centers.
```

## 5. `talent_nodes` 天赋节点

- 用途：天赋轨道上的节点框，三种形状各三种状态。
- 游戏内尺寸：圆形 20×20、菱形 26×26、星形 30×30；3 行 3 列。

```
Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Limited palette: deep midnight indigo (#141a2e) and dark navy (#0c1020) for surfaces, aged antique gold (#c9a24a, shadow #7a5a22, highlight #f2d98a) for trim, glowing cyan (#7ce8ff) for magical accents, a little muted violet (#6b4fa0). Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

A 3 by 3 grid of skill-tree node frames with clear magenta gaps between all of them. Each frame is a ring-like border with an empty flat dark navy center. Rows are shapes: top row is three small round medallions; middle row is three larger diamond (square rotated 45 degrees) medallions; bottom row is three largest eight-pointed star medallions with a round center. Columns are states, identical across rows: left column locked, dark grey-blue iron border, dim, no glow; middle column available, antique-gold border with a soft pulsing-looking cyan outline around it; right column chosen, bright gold border, center filled with a faint cyan glow and four tiny gold studs on the border. Within a row the three frames are exactly the same shape and size.
```

## 6. `widgets` 按钮、进度条、标记底板和饰条

- 用途：通用小部件。
- 游戏内尺寸：按钮 64×16（三种状态）、进度条外框 200×9 和填充条 196×5、标记底板 28×11、标题饰条 200×9。

```
Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Limited palette: deep midnight indigo (#141a2e) and dark navy (#0c1020) for surfaces, aged antique gold (#c9a24a, shadow #7a5a22, highlight #f2d98a) for trim, glowing cyan (#7ce8ff) for magical accents, a little muted violet (#6b4fa0). Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

Seven separate UI pieces arranged top to bottom in one column, each on its own line with a clear magenta gap above and below, none touching. Line 1: a small rectangular button, aspect ratio 4:1, idle state, dark navy fill with dull gold outline, empty inside. Line 2: the same button, hovered state, lighter indigo fill with bright gold outline. Line 3: the same button, pressed state, darker fill, outline shifted one pixel down. Line 4: a very long thin empty progress bar frame, aspect ratio 22:1, gold outline with small pointed gold end caps, dark navy empty interior. Line 5: a very long thin solid bar of glowing cyan with a lighter stripe along its top, aspect ratio 39:1, no outline. Line 6: a small pill-shaped tag plate, aspect ratio 2.5:1, muted violet fill with a thin lighter outline, empty inside. Line 7: a long thin horizontal ornamental divider, aspect ratio 22:1, a gold line that thickens into a small diamond with a cyan gem in the exact center and tapers to points at both ends.
```

## 7. `attribute_icons` 属性图标

- 用途：属性分页 6 项属性的图标。
- 游戏内尺寸：每个 16×16，横排 6 个。顺序固定：咒语强度、冷却缩减、施法距离、效果持续、作用范围、暴击几率。

```
Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Limited palette: deep midnight indigo (#141a2e) and dark navy (#0c1020) for surfaces, aged antique gold (#c9a24a, shadow #7a5a22, highlight #f2d98a) for trim, glowing cyan (#7ce8ff) for magical accents, a little muted violet (#6b4fa0). Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

Six tiny square item icons in one horizontal row, evenly spaced with clear magenta gaps, each drawn as a 16 by 16 pixel sprite scaled up, each a single bold simple symbol with a one-pixel dark outline, readable at very small size, no frame around it. From left to right: (1) a bright orange-gold four-pointed burst star, meaning spell power; (2) a cyan hourglass with sand almost run out, meaning cooldown reduction; (3) a pale blue arrow flying to the upper right leaving a short dotted trail, meaning cast range; (4) a violet crescent moon wrapped by a circular arrow, meaning effect duration; (5) three green concentric rings like a ripple, meaning area of effect; (6) a red-pink sharp diamond shard with a white glint, meaning critical chance.
```

## 8. `spell_icons` 新咒语图标

- 用途：20 个新咒语在技能栏、轮盘和咒语书里的图标。
- 游戏内尺寸：每个 16×16，5 列 4 行，顺序见提示词。建议分两次生成（每次两行），一次 20 个容易漏画或画重。

```
Minecraft-style pixel art game UI asset, arcane grimoire theme. Looks like low-resolution pixel art scaled up: large crisp square pixels, hard edges, no anti-aliasing, no blur, no soft gradients. Flat straight-on front view, orthographic, no perspective, no camera tilt, no drop shadow outside the object. Even flat lighting. No text, no letters, no numbers, no runes that resemble real writing, no watermark. Solid pure magenta (#FF00FF) background filling everything outside the objects.

A grid of 20 tiny square spell icons, 5 columns by 4 rows, evenly spaced with clear magenta gaps between all of them. Each icon is drawn as a 16 by 16 pixel sprite scaled up: one bold simple symbol, 3 to 5 colors, a one-pixel dark outline, readable at very small size, no frame, no background plate. Every icon uses its own dominant color so they are easy to tell apart.
Row 1, left to right: (1) an orange-red flame; (2) a pale blue six-armed snowflake; (3) a round black bomb bursting into a yellow-orange explosion; (4) two crossed white slash marks on a steel-grey blade shape; (5) an open palm pushing with three white force lines.
Row 2: (6) a pink heart with a small white plus sign; (7) a white feather drifting downward with two curved air lines; (8) a violet spiral vortex with a tiny figure silhouette dissolving into dots; (9) a grey pickaxe striking a cracked stone block; (10) a blue water droplet with a small splash.
Row 3: (11) a bright green sprout with two leaves and small sparkle dots; (12) a brown hammer over a cracked tool being mended with a gold seam; (13) a yellow-white forked lightning bolt branching into three; (14) three magenta-violet darts flying in formation with short trails; (15) a dark crimson droplet with thin tendrils flowing toward a small heart.
Row 4: (16) a cyan winged boot; (17) a grey-brown stone fist or stone-plated shield; (18) a teal open eye over a small glittering ore chunk; (19) a glowing orange ingot above a small furnace flame; (20) three grey stone cubes rising in a stair step.
```

## 不需要图片模型的部分

- **法杖**：四个新法杖按 `reference/staff-stages.png` 在 Blockbench 里建模，贴图由 `art/wand_textures.py` 画，不走图片模型。
- **施法字符**：直接用游戏自带的附魔台字符贴图。
- **标记图标**：标记用文字加底板显示，不单独做图标。
- **轮盘和技能栏**：本次不改。

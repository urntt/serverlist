# serverlist

## English

English | [中文](#中文)

A client-side Fabric mod for Minecraft: Java Edition that makes the multiplayer server list more usable.

## Features

- **Drag to reorder.** Drag a saved server up or down in the server list. The new order is saved right away.
- **Edit and delete shortcuts.** Right-click a server to edit it, or select a server and press <kbd>Delete</kbd> to delete it. Both do exactly what the Edit and Delete buttons do, including the confirmation before deleting.
- **Search.** A search box above the buttons filters saved servers by name or address. Press <kbd>Ctrl</kbd>+<kbd>F</kbd> (<kbd>Cmd</kbd>+<kbd>F</kbd> on macOS) to jump to it. While a search is active, servers cannot be reordered, because the visible order is incomplete.
- **Server list in game.** The pause menu has a server list button at the end of its row of icon buttons, and a key (unbound by default) opens the server list while playing. "Back" returns to where you were. Joining a server from there first leaves your current world or server, the same way the Disconnect button does (a singleplayer world is saved), and then connects.
- **Faster, more informative pings.**
  - Vanilla pings at most five servers at a time, so a few slow or unreachable servers can keep the rest at "Pinging...". The mod pings up to 32 at a time; idle pinger threads stop after 30 seconds.
  - Servers entered as IP addresses no longer trigger a reverse DNS lookup when pinged or joined, which can take several seconds on some networks.
  - Each server shows its latency in milliseconds next to its player count, colored like the signal bars.
- **Room for other mods on the Add/Edit Server screen.** Done and Cancel sit side by side at the bottom of the Add Server and Edit Server Info screens, which leaves room for more options above them. Mods can add their own buttons there through the mod's API, and the mod also arranges buttons that other mods place there by hand, so they no longer overlap.

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api).
2. Download the jar from this repository's [Releases](https://github.com/urntt/serverlist/releases) page. Each release supports a single Minecraft version, shown after the `+` in its version number. For example, `1.0.0+26.3` is for Minecraft 26.3.
3. Put the jar into your `.minecraft/mods` folder.

Optional:

- [Mod Menu](https://modrinth.com/mod/modmenu) opens the settings screen from the mod list.
- [OneConfig](https://modrinth.com/mod/oneconfig) can manage the settings instead (see [Settings](#settings)).

## Usage

### Key bindings

The bindings are listed in **Options → Controls → Key Binds** under **Server List**:

| Binding | Default | What it does |
| --- | --- | --- |
| Edit Server | Right mouse button | Opens Edit Server Info for the server under the cursor (mouse) or the selected server (keyboard). |
| Delete Server | <kbd>Delete</kbd> | Asks to delete the selected server (keyboard) or the server under the cursor (mouse). |
| Open Server List | Unbound | Opens the server list while playing. |
| Open Server List Settings | Unbound | Opens the settings screen while playing. |

Edit Server and Delete Server only work inside the server list, so they never conflict with in-game bindings on the same key, such as the right mouse button for using items.

### Settings

Open the settings screen from Mod Menu, or bind **Open Server List Settings** in the Controls screen. The button at the top of the screen selects the mode:

| Mode | Effect |
| --- | --- |
| Disabled | Every feature is off: the server list, the pause menu and server pings work like vanilla, and the Edit Server, Delete Server and Open Server List bindings do nothing. Widgets that other mods add to the Add Server and Edit Server Info screens are still arranged, because those mods rely on it. |
| Custom | The settings on this screen apply. |
| OneConfig (default) | The settings registered with OneConfig apply, and are changed in OneConfig. This screen shows them greyed out and links to the mod's OneConfig page. Turning the mod off on its OneConfig card works like Disabled. Only offered when OneConfig is installed. |

OneConfig mode is the default, but it needs OneConfig: without OneConfig, the mode button shows Custom and the custom settings apply. Once OneConfig is installed, OneConfig mode applies, unless you have picked another mode.

In custom mode, every feature that changes vanilla behavior can be turned off. All of them are on by default. Settings are saved to `config/serverlist.json` as soon as you change them.

| Setting | Key in `serverlist.json` |
| --- | --- |
| Drag to Reorder | `dragToReorder` |
| Search Box | `searchBox` |
| Show Latency | `showPingMs` |
| Pause Menu Button | `pauseMenuButton` |
| Faster Pings | `fasterServerPings` |
| Skip Reverse DNS for IPs | `skipReverseDnsForIpAddresses` |

## Compatibility

- **Essential** has its own drag-and-drop for the server list, but it stops working after you return from the Edit, Delete, Add, or Direct Connection screen. While Essential's drag-and-drop works, it handles dragging; once it stops, this mod takes over. Essential's "Show to Friends" button on the Edit Server Info screen is placed in the shared area like any other mod's button.
- **Server Pinger Fixer**, **FastServerPings**, and **Fast IP Ping** overlap with the ping features. If you use one of them, you can turn off the matching setting.

## For mod developers

Mods can add widgets to the Add Server and Edit Server Info screens without positioning them. serverlist places them below vanilla's "Server Resource Packs" button and above Done and Cancel, which sit side by side at the bottom of the screen, and makes the area scroll when the screen is too small.

Implement `com.urntt.serverlist.api.ServerInfoScreenExtension`:

```java
public final class MyServerInfoExtension implements ServerInfoScreenExtension {
	@Override
	public void init(ServerInfoScreenContext context) {
		ServerData server = context.serverData();
		context.addRow(CycleButton.onOffBuilder(isEnabled(server))
				.create(Component.translatable("mymod.option"), (button, value) -> setEnabled(server, value)));
		context.onSave(() -> commit(server));
	}
}
```

Declare it under the `serverlist` entrypoint and suggest serverlist, so your mod also works without it:

```json
{
	"entrypoints": {
		"serverlist": ["com.example.MyServerInfoExtension"]
	},
	"suggests": {
		"serverlist": "*"
	}
}
```

- `init` runs every time the screen is shown or resized. Create new widgets on each call.
- `addRow(widget)` adds a full-width row; `addRow(left, right)` adds a row with two half-width widgets. Rows appear in the order of the providing mods' ids.
- `serverData()` is the server being edited. On the Edit Server Info screen it is vanilla's working copy: vanilla saves it when the player presses Done and discards it on Cancel.
- `onSave` actions run when the player presses Done, before the server list is saved.

The API lives in `com.urntt.serverlist.api` and follows the mod's Semantic Versioning. serverlist is only published on GitHub Releases, so download the jar and compile against it, for example with `compileOnly files("libs/serverlist-<version>.jar")`.

Widgets that a mod adds to the screen without the API are also arranged, as long as they sit in the screen's central column below the address field.

## Development

Building requires the JDK version set by `java_version` in `gradle.properties`.

Build the mod:

```bash
./gradlew build
```

The jar is written to `build/libs/`.

Run the client game tests, which start Minecraft and a local dedicated server and check every feature: dragging (also after returning from other screens), the key bindings and their rebinding, the search and its reorder lock, the pause menu button, switching servers from in game, the ping changes, the Add/Edit Server area and its API, and the settings and their modes:

```bash
./gradlew runClientGameTest
```

The game tests need a display. On a headless Linux machine, run them under Xvfb. Xvfb offers no sRGB-capable OpenGL visuals, so install Mesa's Vulkan driver (`mesa-vulkan-drivers` on Ubuntu) for the game's Vulkan backend. That driver renders on the CPU, and the game only accepts such devices when the system property `renderpearl.vulkan.allowcpudevice` is set, which `build.gradle` does for the test run only:

```bash
xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew runClientGameTest
```

Screenshots taken by the tests are saved to `build/run/clientGameTest/screenshots/`.

By default, the development client and the tests run without OneConfig. Add `-PoneConfigRuntime=true` to run them with OneConfig installed, which offers the OneConfig mode:

```bash
./gradlew runClientGameTest -PoneConfigRuntime=true
```

The mod icon is rendered from `art/icon.svg`.

## License

[MIT](LICENSE)

## 中文

[English](#english) | 中文

一个适用于 Minecraft: Java Edition 的客户端 Fabric 模组，让多人游戏服务器列表更好用。

## 功能

- **拖动排序**：在服务器列表中上下拖动已保存的服务器即可调整顺序，新的顺序会立即保存。
- **编辑和删除快捷操作**：右键单击服务器即可编辑它，选中服务器后按 <kbd>Delete</kbd> 即可删除它。两者的效果与“编辑”和“删除”按钮完全相同，包括删除前的确认。
- **搜索**：按钮上方的搜索框可以按名称或地址筛选已保存的服务器。按 <kbd>Ctrl</kbd>+<kbd>F</kbd>（macOS 上为 <kbd>Cmd</kbd>+<kbd>F</kbd>）可以跳转到搜索框。搜索时无法调整服务器顺序，因为显示出来的顺序并不完整。
- **游戏内服务器列表**：暂停菜单的图标按钮行末尾有一个服务器列表按钮，游戏中还可以用一个快捷键（默认未绑定）打开服务器列表。“返回”会回到你之前所在的地方。从这里加入服务器时，会先像“断开连接”按钮一样离开当前的世界或服务器（单人世界会被保存），然后再连接。
- **更快、信息更丰富的 Ping**：
  - 原版最多同时 Ping 五个服务器，所以少数慢速或无法连接的服务器就会让其余服务器一直停留在等待 Ping 的状态。该模组最多同时 Ping 32 个服务器；空闲的 Ping 线程会在 30 秒后停止。
  - 以 IP 地址形式输入的服务器在 Ping 或加入时不再触发反向 DNS 查询，这种查询在某些网络上可能需要几秒钟。
  - 每个服务器会在在线人数旁边显示以毫秒为单位的延迟，颜色与信号格一致。
- **在添加/编辑服务器界面上为其他模组留出空间**：“添加服务器”和“编辑服务器信息”界面底部的“完成”和“取消”按钮会并排放置，从而在它们上方为更多选项留出空间。其他模组可以通过该模组的 API 在这里添加自己的按钮，该模组也会排列其他模组手动放在这里的按钮，让它们不再重叠。

## 安装

1. 安装 [Fabric Loader](https://fabricmc.net/use/) 和 [Fabric API](https://modrinth.com/mod/fabric-api)。
2. 从仓库的[发布页](https://github.com/urntt/serverlist/releases)下载模组。每个模组版本都支持一个特定的 Minecraft 版本（模组版本号中加号后面那部分就对应这个版本的模组支持的 Minecraft 版本，比如模组版本 `1.0.0+26.3` 对应 Minecraft 26.3）。
3. 将下载的模组 jar 放进 `.minecraft/mods` 文件夹。

可选安装：

- [Mod Menu](https://modrinth.com/mod/modmenu)：可以从它的模组列表中打开设置界面。
- [OneConfig](https://modrinth.com/mod/oneconfig)：可以改由它管理设置（详见[设置](#设置)）。

## 使用

### 按键绑定

这些按键绑定位于**选项 → 按键控制 → 按键绑定**中的**服务器列表**分类下：

| 按键绑定 | 默认值 | 作用 |
| --- | --- | --- |
| 编辑服务器 | 鼠标右键 | 为光标下的服务器（鼠标）或选中的服务器（键盘）打开“编辑服务器信息”界面。 |
| 删除服务器 | <kbd>Delete</kbd> | 询问是否删除选中的服务器（键盘）或光标下的服务器（鼠标）。 |
| 打开服务器列表 | 未绑定 | 在游戏中打开服务器列表。 |
| 打开服务器列表设置 | 未绑定 | 在游戏中打开设置界面。 |

编辑服务器和删除服务器只在服务器列表中生效，因此它们不会与绑定在同一按键上的游戏内按键绑定冲突，例如用于使用物品的鼠标右键。

### 设置

可以从 Mod Menu 打开设置界面，也可以在按键控制界面中绑定**打开服务器列表设置**来打开。界面顶部的按钮用于选择模式：

| 模式 | 效果 |
| --- | --- |
| 未生效 | 所有功能都关闭：服务器列表、暂停菜单和服务器 Ping 都保持原版行为，编辑服务器、删除服务器和打开服务器列表这几个按键绑定也不起作用。其他模组添加到“添加服务器”和“编辑服务器信息”界面的组件仍会被排列，因为这些模组依赖于此。 |
| 自定义 | 使用此界面上的设置。 |
| OneConfig（默认） | 使用在 OneConfig 中注册的设置，并在 OneConfig 中修改。此界面会以灰色显示这些设置，并链接到该模组的 OneConfig 页面。在该模组的 OneConfig 卡片上关闭模组，效果与未生效模式相同。只有安装了 OneConfig 后才能选择此模式。 |

OneConfig 模式是默认模式，但它需要 OneConfig：未安装 OneConfig 时，模式按钮会显示自定义，并使用自定义设置。安装 OneConfig 后，除非你已经选择了其他模式，否则会使用 OneConfig 模式。

在自定义模式下，每个改变原版行为的功能都可以关闭，它们默认全部开启。每次修改设置时，设置都会立即保存到 `config/serverlist.json`。

| 设置 | `serverlist.json` 中的键 |
| --- | --- |
| 拖动排序 | `dragToReorder` |
| 搜索框 | `searchBox` |
| 显示延迟 | `showPingMs` |
| 暂停菜单按钮 | `pauseMenuButton` |
| 更快的 Ping | `fasterServerPings` |
| IP 地址跳过反向 DNS | `skipReverseDnsForIpAddresses` |

## 兼容性

- **Essential** 自带服务器列表的拖放功能，但从编辑、删除、添加服务器或直接连接界面返回后，它就会失效。在 Essential 的拖放功能正常工作时，由它处理拖动；一旦它失效，就由该模组接管。Essential 在“编辑服务器信息”界面上的“Show to Friends”按钮会像其他模组的按钮一样放在共用区域中。
- **Server Pinger Fixer**、**FastServerPings** 和 **Fast IP Ping** 与 Ping 相关的功能有重叠。如果你使用了其中之一，可以关闭对应的设置。

## 面向模组开发者

其他模组可以向“添加服务器”和“编辑服务器信息”界面添加组件，而无需自己确定位置。serverlist 会把它们放在原版的“服务器资源包”按钮下方、“完成”和“取消”按钮上方（这两个按钮并排位于界面底部），并在界面太小时让这个区域可以滚动。

实现 `com.urntt.serverlist.api.ServerInfoScreenExtension`：

```java
public final class MyServerInfoExtension implements ServerInfoScreenExtension {
	@Override
	public void init(ServerInfoScreenContext context) {
		ServerData server = context.serverData();
		context.addRow(CycleButton.onOffBuilder(isEnabled(server))
				.create(Component.translatable("mymod.option"), (button, value) -> setEnabled(server, value)));
		context.onSave(() -> commit(server));
	}
}
```

在 `serverlist` 入口点下声明它，并在 `suggests` 中建议安装 serverlist，这样你的模组在没有 serverlist 时也能正常工作：

```json
{
	"entrypoints": {
		"serverlist": ["com.example.MyServerInfoExtension"]
	},
	"suggests": {
		"serverlist": "*"
	}
}
```

- `init` 会在每次显示界面或调整界面大小时运行。每次调用时都要创建新的组件。
- `addRow(widget)` 添加一个全宽的行；`addRow(left, right)` 添加一个包含两个半宽组件的行。各行按提供它们的模组的 ID 排序。
- `serverData()` 是正在编辑的服务器。在“编辑服务器信息”界面上，它是原版的工作副本：玩家按下“完成”时原版会保存它，按下“取消”时则会丢弃它。
- `onSave` 操作会在玩家按下“完成”时、服务器列表保存之前运行。

API 位于 `com.urntt.serverlist.api`，遵循该模组的语义化版本。serverlist 只在 GitHub Releases 上发布，因此请下载 jar 并针对它进行编译，例如使用 `compileOnly files("libs/serverlist-<version>.jar")`。

其他模组不通过 API 添加到界面上的组件也会被排列，只要它们位于界面的中间一列、地址输入框下方。

## 开发

构建模组需要使用 `gradle.properties` 中 `java_version` 指定的 JDK 版本。

构建模组：

```bash
./gradlew build
```

生成的 jar 文件位于 `build/libs/`。

运行客户端游戏测试。测试会启动 Minecraft 和一个本地专用服务器，检查每项功能：拖动（包括从其他界面返回之后）、按键绑定及其重新绑定、搜索及其排序锁定、暂停菜单按钮、在游戏中切换服务器、Ping 相关的改动、添加/编辑服务器界面的区域及其 API，以及设置和配置模式：

```bash
./gradlew runClientGameTest
```

游戏测试需要图形显示环境。在无图形界面的 Linux 机器上，需要通过 Xvfb 运行测试。由于 Xvfb 不提供支持 sRGB 的 OpenGL 图形配置，因此需要安装 Mesa 的 Vulkan 驱动（Ubuntu 上的软件包为 `mesa-vulkan-drivers`），供游戏的 Vulkan 后端使用。该驱动使用 CPU 进行渲染，而只有设置了系统属性 `renderpearl.vulkan.allowcpudevice` 时，游戏才会接受这类设备，`build.gradle` 只在运行测试时设置该属性：

```bash
xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew runClientGameTest
```

测试生成的截图保存在 `build/run/clientGameTest/screenshots/`。

默认情况下，开发客户端和测试都在未安装 OneConfig 的情况下运行。添加 `-PoneConfigRuntime=true` 可以在安装了 OneConfig 的情况下运行它们，这时可以选择 OneConfig 模式：

```bash
./gradlew runClientGameTest -PoneConfigRuntime=true
```

模组图标由 `art/icon.svg` 渲染生成。

## 许可证

[MIT](LICENSE)

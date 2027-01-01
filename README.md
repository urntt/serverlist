# serverlist

## English

English | [中文](#中文)

A client-side Fabric mod for Minecraft: Java Edition that makes the multiplayer server list more usable, reconnects after a lost connection, and can act for you after joining a server.

There's also a [Forge version of this mod](https://github.com/urntt/serverlist-forge) for Minecraft: Java Edition 1.8.9.

## Features

- **Drag to reorder.** Drag a saved server up or down in the server list. The new order is saved right away.
- **Edit and delete shortcuts.** Right-click a server to edit it, or select a server and press <kbd>Delete</kbd> to delete it. Both do exactly what the Edit and Delete buttons do, including the confirmation before deleting.
- **Search.** A search box above the buttons filters saved servers by name or address. Press <kbd>Ctrl</kbd>+<kbd>F</kbd> (<kbd>Cmd</kbd>+<kbd>F</kbd> on macOS) to jump to it. While a search is active, servers cannot be reordered, because the visible order is incomplete.
- **Server list in game.** The pause menu has a server list button at the end of its row of icon buttons, and a key (unbound by default) opens the server list while playing. "Back" returns to where you were. Joining a server from there first leaves your current world or server, the same way the Disconnect button does (a singleplayer world is saved), and then connects.
- **Faster, more informative pings.**
  - Vanilla pings at most five servers at a time, so a few slow or unreachable servers can keep the rest at "Pinging...". The mod pings up to 32 at a time; idle pinger threads stop after 30 seconds.
  - Servers entered as IP addresses no longer trigger a reverse DNS lookup when pinged or joined, which can take several seconds on some networks.
  - Each server shows its latency in milliseconds next to its player count, colored like the signal bars.
- **Reconnect.** After a lost connection, a Reconnect button takes you back to the same server. Automatic reconnecting is off by default. Once you turn it on, it waits for a countdown and tries again, but only when the disconnect reason contains one of your keywords, such as "timed out" or "restart" (see [Reconnecting and join actions](#reconnecting-and-join-actions)).
- **Join actions.** Set actions for a server that run by themselves after you join it: send a command or a chat message, use a hotbar item, click a slot in a menu, or press a key or mouse button.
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

In custom mode, every feature that changes vanilla behavior can be turned off. All of them are on by default, except automatic reconnecting. Settings are saved to `config/serverlist.json` as soon as you change them.

| Setting | Key in `serverlist.json` |
| --- | --- |
| Drag to Reorder | `dragToReorder` |
| Search Box | `searchBox` |
| Show Latency | `showPingMs` |
| Pause Menu Button | `pauseMenuButton` |
| Faster Pings | `fasterServerPings` |
| Skip Reverse DNS for IPs | `skipReverseDnsForIpAddresses` |
| Reconnect Button | `reconnectButton` |
| Auto-Reconnect (off by default) | `autoReconnect` |
| Delay (10 seconds) | `reconnectDelaySeconds` |
| Attempts (20) | `reconnectMaxAttempts` |
| Reconnect Keywords | `reconnectKeywords` |
| Join Actions | `joinActions` |

Numbers have a slider for the usual values and a text box next to it that takes any number, also outside of the slider's range. Text that cannot be used turns red and is not saved.

| Number | Decimals | 0 | Negative |
| --- | --- | --- | --- |
| Delay | Yes, as precise as a game tick (0.05 seconds) | Reconnect at once | Not possible |
| Attempts | No | Never reconnect automatically | Never give up |

### Reconnecting and join actions

Some servers do not allow reconnecting or acting automatically, and their anti-cheat may react to clicks and key presses that do not come from the player. Check a server's rules before you use these features there.

**When the mod reconnects by itself.** All of these must be true:

- Auto-Reconnect is on, for all servers in the settings or for this server.
- The disconnect reason contains one of the reconnect keywords. Upper and lower case do not matter, and vanilla's own messages also match in English, whatever language the game uses. The defaults cover timeouts, broken connections and server restarts, but not kicks or bans.
- The attempts are not used up. They count from the start again after one minute on the server.

The disconnected screen shows the countdown. Press the button to reconnect right away, or stop automatic reconnecting. Escape stops it too, also while an attempt is connecting, which is the only way if you set a delay of 0. Be careful with very short delays and unlimited attempts: servers may throttle or ban players who reconnect too quickly. Leaving a server yourself never reconnects.

**Settings for one server.** Select the server, press **Edit**, then **Auto-Reconnect & Join Actions...**:

- **Auto-Reconnect** follows the mod's settings, or is always on or always off for this server.
- **Run Join Actions** runs the actions on every join, or only after the mod reconnected automatically.
- **Actions** run from top to bottom. Each one waits until it is possible, then for its own delay:

| Action | What it does | Waits until |
| --- | --- | --- |
| Send Command or Chat | Sends the text. Text that starts with `/` is sent as a command. | The world is shown. |
| Use Hotbar Item | Switches to hotbar slot 1 to 9 and uses the item once. | The slot has an item and no menu is open. |
| Click Menu Slot | Clicks a slot of the open menu with the left or right button, with or without Shift. Slots are counted from the top left, row by row, starting at 1. | The server opened a menu and the slot has an item. |
| Press Key or Mouse Button | Presses a key or mouse button as if you did, so it also works for other mods' key bindings. Click the button and press what you want, also together with Shift, Ctrl or Alt. | No screen is open. Keys also go to a menu the server opened, for example Escape to close it. |

The wait takes any number of seconds from 0, which runs the action at once, and can have decimals. A key or mouse button also has a time to hold it: 0 presses it once, and a negative number holds it until you leave the server or press the same key yourself. The next action follows when the time is over, or at once if there is no limit. Opening a screen, such as the chat, releases the key until you close the screen.

Actions also run while the game is in the background. For a key or mouse button, the mod closes the pause menu that opened by itself and keeps it closed as long as the key is held.

If an action is not possible within ten seconds, it and the actions after it are skipped, and a chat message that only you can see says so. The actions run once per connection: being moved to another server of the same network does not start them again.

The settings are saved with the server in vanilla's `servers.dat`. **Commands and messages are saved as plain text.** If you enter a password, for example in a `/login` command, do not share that file. The mod never writes the text to the game's log.

## Compatibility

- **Essential** has its own drag-and-drop for the server list, but it stops working after you return from the Edit, Delete, Add, or Direct Connection screen. While Essential's drag-and-drop works, it handles dragging; once it stops, this mod takes over. Essential's "Show to Friends" button on the Edit Server Info screen is placed in the shared area like any other mod's button.
- **Server Pinger Fixer**, **FastServerPings**, and **Fast IP Ping** overlap with the ping features. If you use one of them, you can turn off the matching setting.
- **AutoReconnect Reforged** and other reconnecting mods overlap with reconnecting and join actions. Use only one of them: turn off Reconnect Button, Auto-Reconnect and Join Actions here, or remove the other mod.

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
- A widget may open another screen and return. The name and address that the player typed are kept.

The API lives in `com.urntt.serverlist.api` and follows the mod's Semantic Versioning. serverlist is only published on GitHub Releases, so download the jar and compile against it, for example with `compileOnly files("libs/serverlist-<version>.jar")`.

Widgets that a mod adds to the screen without the API are also arranged, as long as they sit in the screen's central column below the address field.

## Development

Building requires the JDK version set by `java_version` in `gradle.properties`.

Build the mod:

```bash
./gradlew build
```

The jar is written to `build/libs/`.

Run the client game tests, which start Minecraft and a local dedicated server and check every feature: dragging (also after returning from other screens), the key bindings and their rebinding, the search and its reorder lock, the pause menu button, switching servers from in game, the ping changes, the Add/Edit Server area and its API, reconnecting, the join actions, and the settings and their modes:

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

一个适用于 Minecraft: Java Edition 的客户端 Fabric 模组，让多人游戏服务器列表更好用，还能在断线后重新连接，并在加入服务器后替你执行动作。

该模组也有适用于 Minecraft: Java Edition 1.8.9 的 [Forge 版本](https://github.com/urntt/serverlist-forge)。

## 功能

- **拖动排序**：在服务器列表中上下拖动已保存的服务器即可调整顺序，新的顺序会立即保存。
- **编辑和删除快捷操作**：右键单击服务器即可编辑它，选中服务器后按 <kbd>Delete</kbd> 即可删除它。两者的效果与“编辑”和“删除”按钮完全相同，包括删除前的确认。
- **搜索**：按钮上方的搜索框可以按名称或地址筛选已保存的服务器。按 <kbd>Ctrl</kbd>+<kbd>F</kbd>（macOS 上为 <kbd>Cmd</kbd>+<kbd>F</kbd>）可以跳转到搜索框。搜索时无法调整服务器顺序，因为显示出来的顺序并不完整。
- **游戏内服务器列表**：暂停菜单的图标按钮行末尾有一个服务器列表按钮，游戏中还可以用一个快捷键（默认未绑定）打开服务器列表。“返回”会回到你之前所在的地方。从这里加入服务器时，会先像“断开连接”按钮一样离开当前的世界或服务器（单人世界会被保存），然后再连接。
- **更快、信息更丰富的 Ping**：
  - 原版最多同时 Ping 五个服务器，所以少数慢速或无法连接的服务器就会让其余服务器一直停留在“检测中…”状态。该模组最多同时 Ping 32 个服务器；空闲的 Ping 线程会在 30 秒后停止。
  - 以 IP 地址形式输入的服务器在 Ping 或加入时不再触发反向 DNS 查询，这种查询在某些网络上可能需要几秒钟。
  - 每个服务器会在在线人数旁边显示以毫秒为单位的延迟，颜色与信号格一致。
- **重新连接**：连接断开后，可以用“重新连接”按钮回到同一个服务器。自动重连默认关闭；开启后，它会在倒计时结束后重试，但只在断开原因包含你设置的关键词（例如“timed out”或“重启”）时才会触发（详见[断线重连与进服动作](#断线重连与进服动作)）。
- **进服动作**：可以为服务器设置加入后自动执行的动作：发送命令或聊天、使用快捷栏物品、点击菜单格子，或按下按键或鼠标键。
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

在自定义模式下，每个改变原版行为的功能都可以关闭。除自动重连外，它们默认全部开启。每次修改设置时，设置都会立即保存到 `config/serverlist.json`。

| 设置 | `serverlist.json` 中的键 |
| --- | --- |
| 拖动排序 | `dragToReorder` |
| 搜索框 | `searchBox` |
| 显示延迟 | `showPingMs` |
| 暂停菜单按钮 | `pauseMenuButton` |
| 更快的 Ping | `fasterServerPings` |
| IP 地址跳过反向 DNS | `skipReverseDnsForIpAddresses` |
| 重新连接按钮 | `reconnectButton` |
| 自动重连（默认关闭） | `autoReconnect` |
| 重连间隔（10 秒） | `reconnectDelaySeconds` |
| 重连次数（20 次） | `reconnectMaxAttempts` |
| 重连关键词 | `reconnectKeywords` |
| 进服动作 | `joinActions` |

数值设置的左侧是滑块，用于选择常用数值；右侧是输入框，可以填写任意数值，不受滑块范围限制。无法使用的内容会变红，并且不会保存。

| 数值 | 小数 | 0 | 负数 |
| --- | --- | --- | --- |
| 重连间隔 | 可以，精确到一个游戏刻（0.05 秒） | 立即重连 | 不可用 |
| 重连次数 | 不可用 | 不自动重连 | 无限次 |

### 断线重连与进服动作

有些服务器不允许自动重连或自动操作，它们的反作弊也可能对不是玩家本人做出的点击和按键有反应。在服务器上使用这些功能之前，请先了解它的规则。

**何时会自动重连**：必须同时满足以下条件：

- 自动重连已开启，可以在设置中为所有服务器开启，也可以只为这个服务器开启。
- 断开原因包含任意一个重连关键词。匹配时不区分大小写；无论游戏使用哪种语言，原版自己的提示都可以用英文关键词匹配。默认的关键词包括超时、连接中断和服务器重启，不包括被踢出或封禁。
- 重连次数还没有用完。在服务器中停留一分钟后会重新计数。

断开连接的界面会显示倒计时。按下按钮可以立即重新连接，也可以停止自动重连。按 Esc 同样可以停止，正在重新连接时也有效；如果把重连间隔设为 0，这是唯一的停止方法。请谨慎使用很短的间隔和无限次重连：重连太频繁可能会被服务器限流或封禁。自己主动离开服务器时不会重连。

**单个服务器的设置**：选中服务器，依次按下**编辑**和**自动重连与进服动作…**：

- **自动重连**可以跟随模组的设置，也可以让这个服务器始终开启或始终关闭。
- **执行进服动作**决定是每次进服都执行动作，还是只在模组自动重连后执行。
- **动作**从上到下依次执行。每个动作会先等到可以执行，再等待它自己的延迟时间：

| 动作 | 作用 | 等待条件 |
| --- | --- | --- |
| 发送命令或聊天 | 发送文字。以 `/` 开头的文字会作为命令发送。 | 世界已显示。 |
| 使用快捷栏物品 | 切换到快捷栏的第 1 到 9 格，并使用一次其中的物品。 | 格子中有物品，且没有打开菜单。 |
| 点击菜单格子 | 点击已打开菜单中的格子，可选左键或右键，也可以同时按住 Shift。格子从左上角开始逐行编号，第一个为 1。 | 服务器打开了菜单，且格子中有物品。 |
| 按下按键或鼠标键 | 像你自己一样按下按键或鼠标键，因此对其他模组的快捷键也有效。点击按钮后按下想要的键即可，可以同时按住 Shift、Ctrl 或 Alt。 | 没有打开任何界面。按键也会发给服务器打开的菜单，例如用 Esc 关闭它。 |

等待时间可以是 0 或更大的任意秒数，也可以是小数；0 表示立即执行。按键和鼠标键还可以设置按住的时间：0 表示只按一次，负数表示一直按住，直到离开服务器，或者你自己按下同一个键。按住的时间结束后才会执行下一个动作；一直按住时，下一个动作会立即开始。打开聊天栏等界面时会暂时松开，关闭界面后继续按住。

游戏窗口在后台时，动作同样会执行。执行按键或鼠标键动作时，模组会关闭自动弹出的暂停菜单，并在按住期间阻止它再次弹出。

如果某个动作在十秒内无法执行，它和之后的动作都会被跳过，并在聊天栏显示一条只有你能看到的提示。每次连接只执行一次动作：在同一个服务器网络中被转移到另一个服务器时，不会重新执行。

这些设置与服务器一起保存在原版的 `servers.dat` 中。**命令和聊天内容以明文保存**，如果你填写了密码（例如在 `/login` 命令中），请不要把这个文件发给别人。模组不会把这些文字写入游戏日志。

## 兼容性

- **Essential** 自带服务器列表的拖放功能，但从编辑、删除、添加服务器或直接连接界面返回后，它就会失效。在 Essential 的拖放功能正常工作时，由它处理拖动；一旦它失效，就由该模组接管。Essential 在“编辑服务器信息”界面上的“Show to Friends”按钮会像其他模组的按钮一样放在共用区域中。
- **Server Pinger Fixer**、**FastServerPings** 和 **Fast IP Ping** 与 Ping 相关的功能有重叠。如果你使用了其中之一，可以关闭对应的设置。
- **AutoReconnect Reforged** 等重连模组与断线重连和进服动作的功能有重叠。请只使用其中一个：在这里关闭重新连接按钮、自动重连和进服动作，或者移除另一个模组。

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
- 组件可以打开另一个界面再返回，玩家已输入的名称和地址会保留。

API 位于 `com.urntt.serverlist.api`，遵循该模组的语义化版本。serverlist 只在 GitHub Releases 上发布，因此请下载 jar 并针对它进行编译，例如使用 `compileOnly files("libs/serverlist-<version>.jar")`。

其他模组不通过 API 添加到界面上的组件也会被排列，只要它们位于界面的中间一列、地址输入框下方。

## 开发

构建模组需要使用 `gradle.properties` 中 `java_version` 指定的 JDK 版本。

构建模组：

```bash
./gradlew build
```

生成的 jar 文件位于 `build/libs/`。

运行客户端游戏测试。测试会启动 Minecraft 和一个本地专用服务器，检查每项功能：拖动（包括从其他界面返回之后）、按键绑定及其重新绑定、搜索及其排序锁定、暂停菜单按钮、在游戏中切换服务器、Ping 相关的改动、添加/编辑服务器界面的区域及其 API、断线重连、进服动作，以及设置和配置模式：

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

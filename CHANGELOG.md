# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.3.0+26.4.1] - 2027-01-01

### Added

- A text box next to every slider, for the delay and the number of attempts of automatic reconnecting and for the wait of a join action. It also takes numbers outside of the slider's range, and decimals for seconds. A delay of 0 reconnects at once, 0 attempts never reconnect automatically, and a negative number of attempts never gives up. In OneConfig, the two reconnect numbers are text boxes instead of sliders.
- A join action that presses a key or mouse button, also together with Shift, Ctrl or Alt. It can press once, hold for some time, or hold until you leave the server, and works while the game is in the background.
- A choice of how the join action for menu slots clicks: left, right, Shift + left or Shift + right.
- Escape stops automatic reconnecting, on the disconnected screen and while an attempt is connecting.

### Changed

- On the Auto-Reconnect & Join Actions screen, the wait of an action has a line of its own.
- Settings saved by earlier versions still work, but going back to an earlier version can lose settings: it ignores a server's settings if they contain the new kind of join action or a wait above 60 seconds, and the whole configuration file if the reconnect delay has decimals.

### Fixed

- Automatic reconnecting also works when the server closes the connection without a reason, for example because it crashed. The screen now shows "End of stream" instead of "Disconnected", which matches a default keyword.

## [1.2.0+26.4.1] - 2026-12-31

### Added

- A Reconnect button on the screen that shows why the connection to a server was lost.
- Automatic reconnecting, off by default: after a countdown, the mod reconnects when the disconnect reason contains one of the reconnect keywords. The delay, the number of attempts and the keywords can be changed, and each server can override whether it reconnects.
- Join actions that a server's Edit Server Info screen sets up and the mod runs after joining: send a command or chat message, use a hotbar item, or click a menu slot. They run on every join or only after an automatic reconnect.

### Changed

- Update to Minecraft 26.4.1.

### Fixed

- The reason a server gives for a disconnect is no longer sometimes replaced by a generic "Disconnected".
- A name and address typed on the Add Server or Edit Server Info screen are kept when another mod's button in the shared area opens its own screen and returns.

## [1.1.1+26.4] - 2026-12-15

### Changed

- Update to Minecraft 26.4.

## [1.1.0+26.3] - 2026-11-27

### Added

- A mode button at the top of the settings screen: Disabled turns every feature off, Custom applies the settings on the screen, and OneConfig applies the settings from OneConfig. OneConfig mode is the default when OneConfig is installed; without it, the custom settings apply.
- Optional OneConfig integration that manages the settings in OneConfig mode.
- An unbound key binding that opens the settings screen while playing.

### Changed

- New mod icon.

## [1.0.0+26.3] - 2026-11-19

### Added

- Drag saved servers up or down in the server list to reorder them.
- Right-click a server to edit it, and press Delete to delete the selected server. Both bindings can be changed in the Controls screen and do not conflict with in-game bindings on the same key.
- A search box above the server list's buttons that filters saved servers by name or address (Ctrl+F to focus it). Reordering is disabled while a search is active.
- A server list button in the pause menu, and an unbound key that opens the server list while playing. Joining a server from there leaves the current world or server first.
- Faster server list pings: up to 32 servers are pinged at once instead of 5.
- Servers entered as IP addresses skip the reverse DNS lookup when pinged or joined.
- Each server shows its latency in milliseconds.
- An API for other mods to add widgets to the Add Server and Edit Server Info screens, and automatic placement of widgets that mods add there by hand, so they no longer overlap. Done and Cancel sit side by side at the bottom of these screens to leave room for the widgets.
- A settings screen (through Mod Menu) and `config/serverlist.json` to turn each feature off.

### Fixed

- Moving a server with the vanilla arrows or Shift+arrow keys no longer reverts visually when the list is refreshed, for example when a LAN world is found.

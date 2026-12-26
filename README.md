<div align="center">
  <img src="docs/title.png" width="520" alt="PingOut" />
  <br />
  <p>Desktop notifications when Minecraft is in the background.</p>
  <p><a href="README.md">English</a> | <a href="README.ru.md">Русский</a></p>
  <p>
    <img src="https://img.shields.io/badge/loaders-Fabric%20%7C%20Quilt%20%7C%20NeoForge%20%7C%20Forge-dbd0b4?style=flat-square" alt="Loaders" />
    <img src="https://img.shields.io/badge/minecraft-1.20.1%20%7C%201.21.x%20%7C%2026.x-5b8731?style=flat-square" alt="Minecraft" />
    <img src="https://img.shields.io/badge/side-client-4f9ec4?style=flat-square" alt="Client" />
    <img src="https://img.shields.io/badge/license-All%20Rights%20Reserved-b06c1e?style=flat-square" alt="License" />
  </p>
</div>

PingOut sends native Windows notifications when you are alt-tabbed or minimized, plus optional in-game ping chimes and chat mention highlights when you are playing.

## Showcase

| Chat Mention + Highlight | Private Message |
| :---: | :---: |
| ![Chat Mention](docs/mention.gif) | ![Private Message](docs/dm.gif) |

| Taking Damage | Server Kick |
| :---: | :---: |
| ![Taking Damage](docs/damage.gif) | ![Server Kick](docs/disconnect.gif) |

### Settings

<p align="center">
  <img src="docs/settings.png" width="760" alt="PingOut settings" />
</p>

## Features

- Native Windows alerts for chat mentions, private messages (`/msg`, `/tell`, `/w`, and common plugin formats), damage, death, and server kicks.
- In-game ping sound even while Minecraft is focused, with built-in Minecraft chimes, Windows default sound, or your own `.wav` / `.ogg` file from `config/pingout/sounds/`.
- Color highlighting for your nickname and custom keywords right inside chat.
- Optional taskbar icon flashing until you switch back to the game.
- Per-event cooldown, privacy toggle to hide chat text and kick reasons, and optional self-message testing.
- Quick test buttons in settings and `/pingout test` / `/pingout sound` commands in chat.
- English and Russian translations.

## Downloads

| Minecraft | Fabric / Quilt | NeoForge | Forge | Java |
| --- | --- | --- | --- | :---: |
| 26.4, 26.4.1 | `pingout-1.1.0+fabric-26.4.jar` | `pingout-1.1.0+neoforge-26.4.jar` | - | 25 |
| 26.3 | `pingout-1.1.0+fabric-26.3.jar` | `pingout-1.1.0+neoforge-26.3.jar` | - | 25 |
| 26.2 | `pingout-1.1.0+fabric-26.2.jar` | `pingout-1.1.0+neoforge-26.2.jar` | - | 25 |
| 26.1 to 26.1.2 | `pingout-1.1.0+fabric-26.1.jar` | `pingout-1.1.0+neoforge-26.1.jar` | - | 25 |
| 1.21.11 | `pingout-1.1.0+fabric-1.21.11.jar` | `pingout-1.1.0+neoforge-1.21.11.jar` | - | 21 |
| 1.21.4 | `pingout-1.1.0+fabric-1.21.4.jar` | `pingout-1.1.0+neoforge-1.21.4.jar` | - | 21 |
| 1.21.1 | `pingout-1.1.0+fabric-1.21.1.jar` | `pingout-1.1.0+neoforge-1.21.1.jar` | - | 21 |
| 1.20.1 | `pingout-1.1.0+fabric-1.20.1.jar` | - | `pingout-1.1.0+forge-1.20.1.jar` | 17 |

Works standalone with no required dependencies. YetAnotherConfigLib (YACL) is optional and enables the in-game settings screen (with Mod Menu on Fabric / Quilt).

## Commands

| Command | Description |
| --- | --- |
| `/pingout test` | Sends a sample mention notification after 3 seconds so you can alt-tab |
| `/pingout test now` | Sends a test notification immediately |
| `/pingout test dm\|damage\|death\|disconnect` | Sends a specific sample alert after 3 seconds |
| `/pingout sound` | Plays the currently selected ping sound |

## License

All Rights Reserved (Source-Available), see [LICENSE](LICENSE). Copyright (c) 2026 Ambar-Bochka Team.

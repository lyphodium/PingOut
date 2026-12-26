<div align="center">
  <img src="https://raw.githubusercontent.com/lyphodium/PingOut/main/docs/title.png" width="460" alt="PingOut" />
  <br />
  <p>Native Windows notifications when Minecraft is in the background.</p>
  <p>
    <img src="https://img.shields.io/badge/loaders-Fabric%20%7C%20Quilt%20%7C%20NeoForge%20%7C%20Forge-dbd0b4?style=flat-square" alt="Loaders" />
    <img src="https://img.shields.io/badge/minecraft-1.20.1%20%7C%201.21.x%20%7C%2026.x-5b8731?style=flat-square" alt="Minecraft" />
    <img src="https://img.shields.io/badge/side-client-4f9ec4?style=flat-square" alt="Client" />
    <img src="https://img.shields.io/badge/license-All%20Rights%20Reserved-b06c1e?style=flat-square" alt="License" />
  </p>
</div>

PingOut sends native Windows notifications when you are alt-tabbed or minimized (`1.20.1`, `1.21.1`, `1.21.4`, `1.21.11`, `26.1` to `26.4.1`) on **Fabric**, **Quilt**, **NeoForge**, and **Forge** (`1.20.1`). Works on the client in singleplayer and multiplayer.

## Showcase

| Chat Mention + Highlight | Private Message |
| :---: | :---: |
| ![Chat Mention](https://raw.githubusercontent.com/lyphodium/PingOut/main/docs/mention.gif) | ![Private Message](https://raw.githubusercontent.com/lyphodium/PingOut/main/docs/dm.gif) |

| Taking Damage | Server Kick |
| :---: | :---: |
| ![Taking Damage](https://raw.githubusercontent.com/lyphodium/PingOut/main/docs/damage.gif) | ![Server Kick](https://raw.githubusercontent.com/lyphodium/PingOut/main/docs/disconnect.gif) |

## Settings Preview

| English | Русский |
| :---: | :---: |
| ![Settings EN](https://raw.githubusercontent.com/lyphodium/PingOut/main/docs/settings.png) | ![Settings RU](https://raw.githubusercontent.com/lyphodium/PingOut/main/docs/settings.ru.png) |

## Features
- Native Windows alerts for chat mentions, private messages (`/msg`, `/tell`, `/w`, and common plugin formats), damage, death, and server kicks
- In-game ping sound when focused, with Minecraft chimes, Windows default sound, or your own `.wav` / `.ogg` file from `config/pingout/sounds/`
- Color highlighting for your nickname and custom keywords in chat
- Taskbar flashing until you switch back to Minecraft
- Cooldown control, privacy toggle to hide message text and kick reasons, and `/pingout test` / `/pingout sound` commands
- Optional **YACL** settings screen (plus **Mod Menu** on Fabric/Quilt)
- English and Russian included

## По-русски
PingOut присылает настоящие уведомления Windows, когда Minecraft свёрнут или в фоне (`1.20.1`, `1.21.1`, `1.21.4`, `1.21.11`, `26.1` .. `26.4.1`) на **Fabric**, **Quilt**, **NeoForge** и **Forge** (`1.20.1`). Работает на клиенте в одиночной игре и на серверах.

- Настоящие уведомления об упоминаниях, ЛС (`/msg`, `/tell`, `/w` и популярные плагины, включая русские), уроне, смерти и кике с сервера
- Звуковой пинг прямо в игре: звуки Minecraft, стандартный звук Windows или свой `.wav` / `.ogg` из `config/pingout/sounds/`
- Подсветка вашего ника и ключевых слов в чате с выбором цвета
- Мигание иконки на панели задач, пауза между повторами, режим приватности и команды `/pingout test` / `/pingout sound`
- Настройки через опциональный **YACL** (+ **Mod Menu** на Fabric/Quilt)

## Commands

| Command | Description |
| --- | --- |
| `/pingout test` | Sends a sample mention notification after 3 seconds so you can alt-tab |
| `/pingout test now` | Sends a test notification immediately |
| `/pingout test dm\|damage\|death\|disconnect` | Sends a specific sample alert after 3 seconds |
| `/pingout sound` | Plays the currently selected ping sound |

## License
All Rights Reserved (Source-Available). Free to include the unmodified JAR in non-monetized modpacks with credit and a link back.

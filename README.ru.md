<div align="center">
  <img src="docs/title.png" width="520" alt="PingOut" />
  <br />
  <p>Системные уведомления Windows, когда Minecraft свёрнут.</p>
  <p><a href="README.md">English</a> | <a href="README.ru.md">Русский</a></p>
  <p>
    <img src="https://img.shields.io/badge/loaders-Fabric%20%7C%20Quilt%20%7C%20NeoForge%20%7C%20Forge-dbd0b4?style=flat-square" alt="Loaders" />
    <img src="https://img.shields.io/badge/minecraft-1.20.1%20%7C%201.21.x%20%7C%2026.x-5b8731?style=flat-square" alt="Minecraft" />
    <img src="https://img.shields.io/badge/side-client-4f9ec4?style=flat-square" alt="Client" />
    <img src="https://img.shields.io/badge/license-All%20Rights%20Reserved-b06c1e?style=flat-square" alt="License" />
  </p>
</div>

PingOut присылает настоящие уведомления Windows, когда игра свёрнута или в фоне, а в самой игре умеет проигрывать выбранный дзынь и подсвечивать ваш ник в чате.

## Демонстрация

| Упоминание и подсветка в чате | Личное сообщение |
| :---: | :---: |
| ![Упоминание в чате](docs/mention.gif) | ![Личное сообщение](docs/dm.gif) |

| Получение урона | Кик с сервера |
| :---: | :---: |
| ![Получение урона](docs/damage.gif) | ![Кик с сервера](docs/disconnect.gif) |

### Настройки

<p align="center">
  <img src="docs/settings.ru.png" width="760" alt="Настройки PingOut" />
</p>

## Возможности

- Системные уведомления об упоминаниях в чате, ЛС и шёпоте (`/msg`, `/tell`, `/w` и популярные плагины, включая русские), уроне, смерти и кике с сервера.
- Звуковой пинг прямо в игре, если вас упомянули или написали в ЛС: можно выбрать один из звуков Minecraft, стандартный звук Windows или свой `.wav` / `.ogg` файл из `config/pingout/sounds/`.
- Подсветка вашего ника и своих ключевых слов прямо в чате с выбором цвета.
- Мигание иконки Minecraft на панели задач до возврата в игру.
- Пауза между повторами, скрытие текста сообщений для приватности и переключатель для проверки на своих сообщениях.
- Кнопки теста в настройках и команды `/pingout test` и `/pingout sound`.
- Русская и английская локализация.

## Скачать

| Minecraft | Fabric / Quilt | NeoForge | Forge | Java |
| --- | --- | --- | --- | :---: |
| 26.4, 26.4.1 | `pingout-1.1.0+fabric-26.4.jar` | `pingout-1.1.0+neoforge-26.4.jar` | - | 25 |
| 26.3 | `pingout-1.1.0+fabric-26.3.jar` | `pingout-1.1.0+neoforge-26.3.jar` | - | 25 |
| 26.2 | `pingout-1.1.0+fabric-26.2.jar` | `pingout-1.1.0+neoforge-26.2.jar` | - | 25 |
| 26.1 .. 26.1.2 | `pingout-1.1.0+fabric-26.1.jar` | `pingout-1.1.0+neoforge-26.1.jar` | - | 25 |
| 1.21.11 | `pingout-1.1.0+fabric-1.21.11.jar` | `pingout-1.1.0+neoforge-1.21.11.jar` | - | 21 |
| 1.21.4 | `pingout-1.1.0+fabric-1.21.4.jar` | `pingout-1.1.0+neoforge-1.21.4.jar` | - | 21 |
| 1.21.1 | `pingout-1.1.0+fabric-1.21.1.jar` | `pingout-1.1.0+neoforge-1.21.1.jar` | - | 21 |
| 1.20.1 | `pingout-1.1.0+fabric-1.20.1.jar` | - | `pingout-1.1.0+forge-1.20.1.jar` | 17 |

Работает без обязательных зависимостей. YetAnotherConfigLib (YACL) ставится по желанию и открывает экран настроек прямо в игре (вместе с Mod Menu на Fabric / Quilt).

## Команды

| Команда | Описание |
| --- | --- |
| `/pingout test` | Отправит тестовое упоминание через 3 секунды, чтобы успеть альт-табнуться |
| `/pingout test now` | Сразу отправит тестовое уведомление |
| `/pingout test dm\|damage\|death\|disconnect` | Проверит конкретный тип уведомления через 3 секунды |
| `/pingout sound` | Проиграет выбранный звук пинга |

## Лицензия

All Rights Reserved (Source-Available), см. [LICENSE](LICENSE). Copyright (c) 2026 Ambar-Bochka Team.

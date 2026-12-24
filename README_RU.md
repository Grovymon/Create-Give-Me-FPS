<div align="center">

<img src="docs/icon.png" alt="Create: Give Me FPS" width="200" />

# Create: Give Me FPS

**Клиентская оптимизация рендеринга Create**

**[ Русский ](README_RU.md)** &nbsp;|&nbsp; **[ English ](README.md)**

[![Minecraft](https://img.shields.io/badge/Minecraft-1.18.2–1.21.1-1E293B?logo=minecraft&logoColor=62B47A)](https://github.com/Grovymon/Create-Give-Me-FPS/releases)
[![Java](https://img.shields.io/badge/Java-21%20(1.21.1)-1E293B?logo=openjdk&logoColor=ED8B00)](gradle.properties)
[![License](https://img.shields.io/badge/License-MIT-1E293B)](LICENSE)

[![Релизы](https://img.shields.io/github/v/release/Grovymon/Create-Give-Me-FPS?color=1E293B&logo=github&logoColor=00E676)](https://github.com/Grovymon/Create-Give-Me-FPS/releases)
[![Downloads](https://img.shields.io/github/downloads/Grovymon/Create-Give-Me-FPS/total?color=1E293B&logo=github&logoColor=0088CC)](https://github.com/Grovymon/Create-Give-Me-FPS/releases)
[![Stars](https://img.shields.io/github/stars/Grovymon/Create-Give-Me-FPS?color=1E293B&logo=github&logoColor=F5A623)](https://github.com/Grovymon/Create-Give-Me-FPS/stargazers)
[![Issues](https://img.shields.io/github/issues/Grovymon/Create-Give-Me-FPS?color=1E293B&logo=github&logoColor=E53935)](https://github.com/Grovymon/Create-Give-Me-FPS/issues)
[![Discord](https://img.shields.io/badge/Discord-Community-1E293B?logo=discord&logoColor=5865F2)](https://discord.gg/gUPsQCnTeN)

</div>

---

## Alpha Industries: сравнение FPS

**Слева без GMF: 143 FPS · Справа GMF 0.1.5 («Картошка»): 161 FPS**

![Без GMF: 143 FPS · GMF 0.1.5 («Картошка»): 161 FPS](docs/alpha-industries/comparison.gif)

[Без GMF](docs/alpha-industries/before.png) · [GMF 0.1.5](docs/alpha-industries/after.png)

Minecraft 1.21.1 · NeoForge · Create All The Creativity · 854 × 480 · 12 чанков · VSync выключен

Один ракурс в двух копиях мира, по 30 секунд прогрева и 20 секунд замера перед записью. Первый прогон (PNG): 122 и 162 FPS. Второй (GIF, 30 кадров/с): 143 и 161 FPS. Профиль «Картошка» ограничивает анимации и эффекты. Результат зависит от сцены, настроек и компьютера.

## Оглавление

1. [О моде](#1-о-моде)
2. [Возможности](#2-возможности)
3. [Совместимость](#3-совместимость)
4. [Установка](#4-установка)
5. [Диагностика](#5-диагностика)
6. [Сборка](#6-сборка)
7. [Обратная связь](#7-обратная-связь)
8. [Лицензия и авторство](#8-лицензия-и-авторство)

## 1. О моде

GMF предназначен для миров с большим количеством механизмов Create. Он позволяет уменьшить нагрузку от анимаций, предметов на конвейерах и частиц, а также настроить рендер Flywheel.

Мод работает на клиенте: рецепты, инвентари, кинетическая сеть и серверная симуляция не меняются. Результат зависит от сцены, настроек и других модов; фиксированный прирост FPS не гарантируется.

## 2. Возможности

| Раздел | Настройки |
| --- | --- |
| Механизмы | Отдельные группы механизмов, дальность полной анимации (0–32 блока), частота упрощённой анимации, статический режим |
| Ленты | Отображение перевозимых предметов, их теней и предметов возле дробилок |
| Частицы | Полный, упрощённый или отключённый режим для поддерживаемых эффектов Create, дыма, пара и жидкостей |
| Flywheel | Default, Indirect, Instancing, Off; опциональный ускоренный рендер для Sodium + Iris |
| Отсечение | Скрытие невидимых визуалов обычных механизмов через Entity Culling |
| Профили | Картошка, Низкий, Средний, Выше среднего, Высокий, Ультра |

При ручном изменении параметров профиль становится пользовательским. Настройки сохраняются локально. Смена бэкенда Flywheel и ускоренного рендера требует перезапуска игры.

## 3. Совместимость

Сборки GMF 0.1.4 доступны в следующих вариантах:

| Minecraft | Загрузчики |
| --- | --- |
| 1.21.1 | NeoForge |
| 1.20.1 | Forge / NeoForge, Fabric / Quilt |
| 1.19.2 | Forge, Fabric / Quilt |
| 1.18.2 | Forge, Fabric / Quilt |

Основная ветка репозитория рассчитана на Minecraft 1.21.1, NeoForge 21.1.x, Create 6.0.10, Flywheel 1.0.6 и Java 21. Для этой сборки Entity Culling является обязательной клиентской зависимостью. Для старых портов проверяйте требования конкретного файла.

Интеграция с Create Aeronautics и Sable появилась в релизе 0.1.4 только для 1.21.1 NeoForge. Она охватывает поддерживаемые визуальные эффекты, а не физику конструкции. При наличии Create: Nowheel управление пересекающимся отсечением передаётся Nowheel.

> [!NOTE]
> [Предварительная версия 0.1.4.1](https://github.com/Grovymon/Create-Give-Me-FPS/releases/tag/v0.1.4.1) предназначена для тестирования изменений Entity Culling, Flywheel, Sable и анимаций. Другие версии Minecraft пока не перенесены. Игровое тестирование ещё требуется.

## 4. Установка

1. Выберите JAR под свою версию Minecraft и загрузчик на странице [Releases](https://github.com/Grovymon/Create-Give-Me-FPS/releases) или [CurseForge](https://www.curseforge.com/minecraft/mc-mods/give-me-fps).
2. Установите Create и необходимые зависимости для выбранной версии.
3. Поместите JAR в папку `mods`. Удалите предыдущую версию GMF из этой папки.
4. Запустите Minecraft и откройте настройки **Create: Give Me FPS** через меню модов.

GMF не требуется на сервере. Мод не добавляет низкополигональные модели или LOD. Некоторые эффекты аддонов и шейдеров могут не попадать под его настройки.

## 5. Диагностика

Режим разработчика записывает FPS, время кадра, 1% low, сведения о механизмах и путях рендера. Отчёты сохраняются локально в `logs/GMF/`, без отправки в сеть.

Для сравнения FPS используйте одну сцену, одинаковую позицию камеры, разрешение, дальность прорисовки и шейдеры. Прогрейте мир перед замерами. Счётчики механизмов не заменяют CPU/GPU-профайлер.

- [Методика тестирования](docs/BENCHMARK.md)
- [Архитектура](docs/ARCHITECTURE.md)
- [Mixin-перехваты](docs/MIXINS.md)
- [Совместимость](docs/COMPATIBILITY.md)

## 6. Сборка

Требуется JDK 21.

```powershell
.\gradlew.bat clean test build
```

Linux:

```sh
./gradlew clean test build
```

Файлы сборки находятся в `build/libs/`.

## 7. Обратная связь

При создании [Issue](https://github.com/Grovymon/Create-Give-Me-FPS/issues) укажите версии Minecraft, загрузчика, GMF, Create и Flywheel, список модов, шаги воспроизведения и лог. Для проблемы с производительностью приложите сравнение с GMF и без него.

Обсуждение и тестирование: [Discord](https://discord.gg/gUPsQCnTeN).

## 8. Лицензия и авторство

Проект распространяется по [MIT](LICENSE).

- Ускоренный рендер адаптирован из [CreateBetterFPS](https://github.com/MoePus/CreateBetterFPS) автора MoePus ([лицензия](THIRD_PARTY_LICENSES/CreateBetterFPS-MIT.txt)).
- Мост отсечения адаптирован из [Create: Nowheel](https://github.com/lap2ka/nowheel) автора Lap2ka ([лицензия](THIRD_PARTY_LICENSES/Nowheel-MIT.txt)).
- Дополнительные сведения: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

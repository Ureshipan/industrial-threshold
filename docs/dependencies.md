# Зависимости M0

| Компонент | Закрепление | Назначение и лицензия |
|---|---|---|
| Официальный MDK-1.21.1-ModDevGradle | d69737d705926b200c23769f0a674ff6379badb4 | MIT, уведомление в TEMPLATE_LICENSE.txt |
| Minecraft Java | 1.21.1 | клиент, сервер, официальные имена Mojang, Minecraft EULA и уведомление в mappings |
| NeoForge | net.neoforged:neoforge:21.1.267 | FE и GameTest входят в платформу, LGPL-2.1-only |
| NeoForm | net.neoforged:neoform:1.21.1-20240808.144430 | транзитивная база преобразования Minecraft |
| Parchment | org.parchmentmc.data:parchment-1.21.1:2024.11.17 | параметры и документация, CC0 |
| ModDevGradle / Foojay resolver | net.neoforged.moddev 2.0.148 / org.gradle.toolchains.foojay-resolver-convention 1.0.0 | плагины сборки из MDK |
| Gradle | 9.2.1-bin | Apache-2.0, контрольная сумма дистрибутива в gradle-wrapper.properties |
| Java | toolchain 21, локально Temurin 21.0.13.1+2 | OpenJDK, GPLv2 с Classpath Exception |
| JUnit | org.junit:junit-bom:5.11.4 | Jupiter 5.11.4, Platform 1.11.4, EPL-2.0, только тесты |

SHA-256 wrapper JAR из MDK — `7d3a4ac4de1c32b59bc6a4eb8ecb8e612ccd0cf1ae1e99f66902da64df296172`. Проверенный NeoForge sources JAR — `e7b409c01ad4c80177e03d52c6d7dc2ad4d1c0342d44f60205a1528a64152785`. Методы сверены по IEnergyStorage, Capabilities, DeferredRegister, RegisterCapabilitiesEvent, BlockCapabilityCache и патчам GameTest данной версии. Владелец утвердил MIT для собственного кода и оригинальных ресурсов Industrial Threshold. Текст лицензии проекта и уведомление MDK включены в META-INF поставляемого JAR. Модели ссылаются на установленные ванильные текстуры.

[Шаблон MDK](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle/tree/d69737d705926b200c23769f0a674ff6379badb4) · [Исходники NeoForge](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.267/neoforge-21.1.267-sources.jar) · [GameTest для 1.21.1](https://docs.neoforged.net/docs/1.21.1/misc/gametest/)

## Отдельный профиль SQ

| Компонент | Файл | SHA-256 |
|---|---|---|
| SQ Nuclear 0.99.6.2, MIT | CurseForge 1803929 / 9845443 | `90822c3f47a1e052c81685dd324c2d3274c895c7d51cca12760ae43a5ac14779` |
| GeckoLib NeoForge 1.21.1 4.9.3, MIT | Modrinth 8BmcQJ2H / Grwn5rUB | `20a1995e4074f387ff549e2c57ea79dd7d41ee83c6afb9dd6a6e840e592d1c47` |

Манифест выпущенного SQ требует NeoForge ≥21.1.234, Minecraft 1.21.1 и GeckoLib ≥4.9.3. Внутри опубликованного JAR уже есть Sable Companion Common 1.6.0 (MIT). Create, Power Grid, ComputerCraft, Mekanism и Sable опциональны. GeckoLib требует NeoForge ≥21.1.150. Core загружает только собственные блоки. Обе внешние поставки устанавливает в отдельный каталог `scripts/prepare-sq.sh`; SHA-256 сверяется до запуска.

[Релиз SQ](https://www.curseforge.com/minecraft/mc-mods/sq-nuclear/files/9845443) · [Исходный экспорт 0.99.6.2](https://github.com/SideQuestServer/SQ-Nuclear/tree/b2f7138693fe1db3acea0ebd29ee8a911e587759) · [GeckoLib](https://modrinth.com/mod/geckolib/version/Grwn5rUB)

У RTG `nuclearsq:rtg_sqc` обе половины опрашивают соседей и передают FE методом receiveEnergy с simulate=false. Запрос extractEnergy к самому RTG возвращает ноль. Топливная капсула определяет начальный уровень и спад мощности. У турбины есть другой путь: буфер Gen с ёмкостью 128 000 000 FE, extract до 160 000 FE за запрос, обход потребителей у контроллера и энергетического порта собранной конструкции. Константа OUT ограничивает предложение одному соседу. Совокупную устойчивую мощность турбины следует измерять при реальной подаче пара. Для RTG преобразователь не требуется по коду.

[RTG](https://github.com/SideQuestServer/SQ-Nuclear/blob/b2f7138693fe1db3acea0ebd29ee8a911e587759/src/main/java/com/sqc/nuclearsq/power/RtgBlockEntity.java) · [Турбина](https://github.com/SideQuestServer/SQ-Nuclear/blob/b2f7138693fe1db3acea0ebd29ee8a911e587759/src/main/java/com/sqc/nuclearsq/turbine/TurbineControllerBlockEntity.java) · [Лицензия SQ](https://github.com/SideQuestServer/SQ-Nuclear/blob/b2f7138693fe1db3acea0ebd29ee8a911e587759/LICENSE)

Разрешённые версии compileClasspath, runtimeClasspath, testCompileClasspath и testRuntimeClasspath записаны в корневой gradle.lockfile. Он включает JUnit и транзитивные библиотеки. Подготовка игры использует NeoForm Runtime 2.0.31 из ModDevGradle, сборщик FML 4.0.45 указан выбранным NeoForge. Запуски и результаты приведены в [отчёте M0](m0-report.md).

### Стартовый источник для H01

У SQ Nuclear 0.99.6.2 есть угольный генератор, комплект которого собирается на обычном верстаке. В опубликованном JAR рецепт `nuclearsq:coal_generator_kit_sqc` требует четыре железных слитка, плавильную печь, два медных слитка, блок красной пыли и железный блок. Это даёт путь к первому источнику FE из ванильных материалов. [Рецепт комплекта](https://github.com/SideQuestServer/SQ-Nuclear/blob/b2f7138693fe1db3acea0ebd29ee8a911e587759/src/main/resources/data/nuclearsq/recipe/coal_generator_kit_sqc.json)

Комплект занимает площадку 3×3×3. В описании конструкции указаны отдельные порты ввода предметов и вывода энергии. В исходных значениях без карт улучшения указано 720 FE/т, буфер 4096 FE и лимит выходного порта 4096 FE/т. Генератор использует время горения топлива плавильной печи с коэффициентом 50%. При заполненном выходе он приостанавливает расход топлива. Контроллер предлагает FE соседям выходного порта через стандартную capability NeoForge. [Конструкция](https://github.com/SideQuestServer/SQ-Nuclear/blob/b2f7138693fe1db3acea0ebd29ee8a911e587759/src/main/resources/data/nuclearsq/multiblocks/coal_generator.json) · [Параметры машин](https://github.com/SideQuestServer/SQ-Nuclear/blob/b2f7138693fe1db3acea0ebd29ee8a911e587759/src/main/resources/data/nuclearsq/cooling_values.json) · [Обработка топлива](https://github.com/SideQuestServer/SQ-Nuclear/blob/b2f7138693fe1db3acea0ebd29ee8a911e587759/src/main/java/com/sqc/nuclearsq/machine/big/BigCrafter.java)

При непрерывной подаче номинальных 720 FE/т расчётное время накопления 5 млн FE для профиля RTG составляет 6945 тиков. Удержание прохода стоит 5000 FE/т, поэтому для одиночного угольного генератора нужен запас сверх цены открытия. Эти числа рассчитаны по исходникам. Измерения RTG выше относятся к другому устройству.

## Профиль Expedition 1.0.0

Манифест CurseForge закрепляет NeoForge 21.1.267 и четыре внешних файла. В overrides включены собственный JAR и серверный пресет STANDARD. Лаунчер получает сторонние артефакты у издателей.

| Мод | Версия | CurseForge project/file | SHA-256 фактически загруженного JAR |
|---|---|---|---|
| SQ Nuclear | 0.99.6.2 | 1803929 / 9845443 | `90822c3f47a1e052c81685dd324c2d3274c895c7d51cca12760ae43a5ac14779` |
| GeckoLib | 4.9.3 | 388172 / 8893490 | `20a1995e4074f387ff549e2c57ea79dd7d41ee83c6afb9dd6a6e840e592d1c47` |
| Just Enough Items | 19.76.1.483 | 238222 / 9863867 | `84d497eb971c0cc27421dfa98cd4f64a6b8a5d2d9de958efc12b56ce36449762` |
| MezzConfig | 0.7.1 | 1689768 / 9527937 | `c42510938584eda0aae134003e367d745fd32ceac1836221cecac4cbc7bfa3a1` |

Прямая загрузка JEI с CurseForge дала тот же SHA-512, что и запись релиза на Modrinth. Манифест этого JEI требует mezz_config в диапазоне [0.6.10, 1.0.0). Первичная попытка старта без него дала ошибку обязательной зависимости. Используется standalone-поставка MezzConfig с вложенным модом. JEI и MezzConfig содержат уведомления MIT. [JEI](https://modrinth.com/mod/jei/version/bePda9En) · [MezzConfig](https://modrinth.com/mod/mezzconfig/version/V6oWFnxW) · [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib/files/8893490) · [SQ Nuclear](https://www.curseforge.com/minecraft/mc-mods/sq-nuclear/files/9845443)

## Совместимость с NeoForge в версии 1.0.3

Минимальная версия для Minecraft 1.21.1 — NeoForge 21.1.267. По ней закреплены компиляция и lockfile. Метаданные мода допускают обновления в пределах ветки 21.1. Профиль Expedition 1.0.3 устанавливает 21.1.268. Выделенный сервер на 21.1.268 загрузил поставляемый JAR вместе с SQ Nuclear, GeckoLib, JEI и MezzConfig, создал мир и сохранил его при остановке. [Официальные версии NeoForge](https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge)

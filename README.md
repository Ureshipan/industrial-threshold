# Industrial Threshold

Стенд M0 для Minecraft Java 1.21.1 и NeoForge 21.1.267. Готовый мод после сборки находится в `build/libs/industrial_threshold-0.1.0-m0.jar`. Для установки поместите его в `mods/` клиента и сервера с указанной версией NeoForge. Для работы core достаточно Java 21 и платформы.

## Разработка и проверка

Установите JDK 21, укажите его в JAVA_HOME. В Windows используйте gradlew.bat. Первый запуск скачивает Minecraft, инструменты NeoForge и игровые ресурсы.

```sh
./gradlew tasks --all
./gradlew test build
./gradlew runClient
./gradlew runData
git status --porcelain -- src/generated/resources
```

После принятия [Minecraft EULA](https://aka.ms/MinecraftEULA) владельцем тестовой среды создайте `run/gametest/eula.txt` со строкой `eula=true`. Затем запустите `./gradlew runGameTestServer`. В отчёте должны появиться две обязательные проверки. Обычный dedicated smoke на Linux запускается командой `MINECRAFT_EULA=true python3 scripts/dedicated-smoke.py`: он создаёт временный мир на loopback, ждёт готовности, посылает stop и проверяет сохранение. На GitHub Actions для этой среды владелец задаёт repository variable `MINECRAFT_EULA=true`. Имя обязательной проверки для настройки branch protection — `verify`.

Оператор может получить блоки командами `/give @s industrial_threshold:debug_source` и `/give @s industrial_threshold:debug_sink`. Поставьте их рядом и запросите `/data get block X Y Z Stored` у приёмника. Запуск сервера с `-PtraceFE=true` записывает каждое фактическое поступление. Правила лимитов, сохранений и отключения описаны в [решении по FE](docs/decisions/0001-m0-energy.md).

Для проверки двух клиентов задайте в тестовом server.properties конкретный свободный порт на 127.0.0.1. Запустите `./gradlew runServer -PserverDir=<каталог_сервера>`. Для каждого клиента используйте свой каталог с теми же модами и отдельное имя, например `./gradlew runClient -PclientDir=run/client-one -PclientName=BenchOne -PconnectTo=127.0.0.1:25565`. После входа обеих сессий команда сервера `list` показывает обоих игроков.

## Воспроизведение опыта SQ Nuclear

1. Запустите `scripts/prepare-sq.sh` (Bash, curl, sha256sum). Поставки загружаются с CurseForge и Modrinth в `run/sq/mods`.
2. После принятия EULA для отдельного профиля добавьте `run/sq/eula.txt`, затем запустите `./gradlew runSqGameTest`. Показания в строках `SQ_MEASURE`. Клиент этого профиля запускается через `./gradlew runClient -PclientDir=run/sq`.
3. Для измерения при обычной частоте выделенного сервера и проверки сохранений запустите `MINECRAFT_EULA=true python3 scripts/dedicated-smoke.py --sq`. Сервер использует новый мир с seed 175001, затем повторно загружает его. В каждом запуске стенд исключает 40 тиков прогрева и измеряет ещё 1200 тиков. Два файла `build/m0/dedicated-sq*.log` содержат результаты.

[Версии, лицензии и энергетические интерфейсы](docs/dependencies.md) · [Отчёт M0](docs/m0-report.md)

## Отладочный маршрут M1

Игрок с уровнем прав 2 может выполнить в Overworld команду `/industrial_threshold debug enter`. Она ведёт внутрь Level 0. Команда `/industrial_threshold debug return` ищет свободное место около исходной позиции, затем около точки спавна Overworld. Заблокированная площадка сохраняет привязку для повторной попытки.

Проверка генерации Level 0 запускается командой `MINECRAFT_EULA=true python3 scripts/dedicated-smoke.py --m1`. Два временных мира с seed 175001 запрашивают 11 чанков по оси X в противоположном порядке. Тест сравнивает блоки Y=63…70, охватывает координаты от −2064 до 2063 и отдельно проверяет контрольный изумрудный блок после полного перезапуска первого сервера. Журналы находятся в `build/m0/survey-*.log`.

В первом мире этот же прогон строит непрерывный путь по блокам Level 0 от точки входа через 16 западных и 16 северных границ секторов. На каждом шаге проверяются твёрдый пол и два свободных блока над ним. Строка `M1_ROUTE` в survey-forward.log содержит длину найденного маршрута и конечную позицию. Это автоматическая проверка геометрии. Визуальная оценка атмосферы и повторяемости проводится отдельно.

## Энергетический вход M2

Запитайте Threshold I в Overworld. При накоплении 20 млн FE используйте блок пустой рукой, чтобы открыть проход, затем используйте его снова для входа. Для штатного возврата подойдите к месту прибытия в Level 0 и выполните `/industrial_threshold return`. Домашнее устройство должно оставаться открытым и загруженным. Из любой точки Level 0 доступна команда `/industrial_threshold evacuate`. После эвакуации новый энергетический вход доступен через 6000 игровых тиков.

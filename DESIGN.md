# Industrial Threshold — Game Design & Technical Design Document
Версия концепта 0.1 | рабочее имя, mod ID `industrial_threshold` | язык интерфейса en_us + ru_ru

## 1. Видение и ограничения
Игрок — инженер исследовательской программы, открывающей проходы в бесконечное Закулисье. Электроэнергия позволяет закреплять локальные фрагменты чужой реальности, исследовать их и подавлять сущностей. АЭС находится в обычном мире; противники и пространственные эффекты мода никогда не пересекают его границу. Это не гарантия безопасности от собственных аварий SQ Nuclear или других модов. Никакой обязательной обороны домашней базы. Экспедиция начинается добровольно. Хоррор строится на одиночестве, повторении, масштабе, непредсказуемости и потере связи, а не на постоянных скримерах.

Бесконечность означает отсутствие достижимой сюжетной границы, процедурное продолжение горизонтального пространства до технических ограничений Minecraft, а позднее — новые адресуемые области. Нельзя обещать математически бесконечный мир: координаты, диски и память конечны. Не генерировать всё заранее. Не использовать тысячи зарегистрированных измерений; один уровень = одно статически зарегистрированное измерение, новые области внутри него. Техническая граница мира должна иметь понятный путь продолжения через региональные переходы в будущей версии, без коллизий адресов.

Игровые столпы: (1) неизвестное пространство, (2) энергетика как обязательный инструмент прогрессии, (3) инженерная свобода и видимый рост, (4) локальный риск с возможностью отступления, (5) бесконечное исследование после финала. Не делать обычный данж с дорогим ключом, бесконечный гринд или очередной мод генерации энергии.

## 2. Игровой цикл и прогрессия
Подготовить питание и оборудование → открыть Threshold → разведать неизвестный сектор → найти сигнал/аномалию → доставить якорь и закрепить маршрут → провести исследование/подавление → вернуться с данными и образцами → расширить сеть и открыть новые возможности. Игрок может исследовать пешком без якоря, но не может завершить высокоуровневые исследования или убить фазовых существ без питания. Образцы уникальны по ID исследования; повторение одного простого объекта не продвигает сюжет бесконечно.

| Этап | Открытие | Условие перехода |
|---|---|---|
| 0. Threshold | Портал, ручной сканер | Накопить стартовый заряд, открыть проход |
| 1. First Contact | Level 0, якорь I, ретранслятор | Закрепить форпост и исследовать 3 разных типа сигнала |
| 2. Infrastructure | Level 1, кабели, мониторинг | Поддержать 2 якоря, исследовать узел связи |
| 3. Hostile Geometry | Levels 2–3, фазовый подавитель | Победить Architect в локальном секторе |
| 4. Deep Survey | Level 37/94, бур, дальняя связь | Собрать сигнатуры 3 разных уровней |
| 5. Origin | Синхронизация сети | Удержать 3 узла и завершить кульминационное исследование |
| 6. Beyond | Бесконечные экспедиции | Нет обязательного финального лимита |

Точные числа — стартовые настройки, не финальный баланс. Прогрессия общая для экспедиционной команды (MVP: один мир = одна исследовательская программа), личные находки и привязка возврата хранятся отдельно. В будущем команды/права доступа. Никаких ежедневных обязательств. Добыча ресурсов из аномалий открывает уникальные компоненты, но не должна создавать бесплатную энергию или бесконечное дублирование ванильных ресурсов.

## 3. Бесконечное пространство: генерация и топология
### 3.1 Два слоя пространства
Физический слой — обычные чанки Minecraft. Логический слой — граф комнат/секторов и особых переходов. Нормальные коридоры существуют физически, особые двери могут соединять далёкие помещения. В MVP граф только планирует физические комнаты, без телепортации через двери. В v0.3 специальные переходы меняют логическую связь, не перестраивая целиком существующие чанки. Это позволяет сохранить постройки и создаёт эффект невозможной геометрии.

Адрес сектора: `(dimensionId, regionId, sectorX, sectorZ, floor, generationVersion)`. В MVP regionId=0 и floor=0; сектор 64×64 блока (4×4 чанка), высота помещения 4 блока, пол Y=64, потолок Y=69, декоративное пространство сверху; точные Y закрепить в конфиге генератора до выпуска. Замкнутые стены мира сверху/снизу не дают выйти в пустоту. Прямой чанк-генератор реализовать через Codec и регистрацию типа генератора, проверить сигнатуры 1.21.1 по MDK. Не использовать обработчик тиков для массовой начальной заливки блоков.

Детерминированный план сектора — чистая Java-функция от seed мира, адреса и версии алгоритма. Использовать фиксированный 64-битный хеш с явным порядком входов, `floorDiv`/`floorMod` для отрицательных координат, без глобального Random. Граница двух секторов определяется общим ключом отсортированной пары соседей; обе стороны получают одинаковые двери независимо от порядка генерации. На каждой стороне минимум один гарантированный проём. Внутренний граф проходов строится остовным деревом + дополнительными рёбрами; входы и POI соединены. Варианты комнат: прямые коридоры, широкие офисы, колонные залы, тупики, технические ниши, длинные монотонные участки. Шаблоны разбиваются на чанки; генератор пишет только в свой разрешённый объём. Соседи не загружаются принудительно. План кэшируется ограниченным LRU или пересчитывается; он неизменяем и потокобезопасен.

### 3.2 Как ощущается бесконечность
- 70% пространства — простые повторяющиеся модули, 25% вариации, 5% необычные зоны (начальные веса). Не ставить интересный объект в каждой комнате. Редкие огромные пустые участки, повторяющиеся мотивы с небольшими отклонениями, очень далёкие слабые сигналы.
- Глубина определяется не линейным расстоянием до мирового спавна, а расстоянием от ближайшего закреплённого маршрута, классом уровня и адресом экспедиции. Не повышать сложность бесконечно числовым множителем здоровья.
- Карта хранит только посещённые сектора и обнаруженные рёбра; неизвестность видна как пустота. Никакого глобального процента исследования. Фиксировать наблюдения с отметкой времени; устаревшие связи помечать.
- Позднее: двери-переходы, повторяющиеся помещения с различными адресами, локальные петли и разрывы координат. Перемещение серверное, только между безопасными целевыми площадками; без рекурсивного портального рендера в первой версии. Один переход за тик, cooldown, проверка коллизий, ограниченный билет загрузки с таймаутом. Стабильные рёбра не переназначаются при наличии активного якоря.
- Изменения геометрии затрагивают лишь заранее обозначенные аномальные двери/ячейки. Никогда не перезаписывать блоки игрока, контейнеры, машины сторонних модов и закреплённые области. В MVP вообще нет физического перестроения. При потере питания изменяются эффекты и доступность маршрута, а не постройки.

### 3.3 Уровни
| ID | Среда | Инженерная задача | Релиз |
|---|---|---|---|
| level_0 | Жёлтые офисы, гул ламп | Ориентация, якоря, связь | MVP |
| level_1 | Бетонные склады | Развёртывание крупной базы | v0.3 |
| level_2 | Трубы, жар | Охлаждение экспедиционного оборудования | v0.4 |
| level_3 | Электротехнические тоннели | Помехи и резервирование связи | v0.4 |
| level_37 | Затопленные кафельные пространства | Насосы, водостойкая аппаратура | v0.5 |
| level_94 | Искусственные холмы | Периодическое изменение опасности | v0.5 |
| origin | Авторская мегаструктура | Синхронизация узлов, финальная операция | v1.0 |

Канон не обязателен. Использовать оригинальные тексты, модели, звуки и имена там, где лицензия источника не проверена. Реализация уровней через data-driven `LevelProfile` (палитры, веса шаблонов, опасность, ambient, коэффициент энергии, список POI). Реестр измерений статический; datapack reload не меняет уже созданную физическую геометрию. Неверные профили отклонять с диагностикой, не молча сбрасывать.

## 4. Электроэнергия и инфраструктура
FE — единица интеграции, FE/t — мощность. Внутренние ёмкости и счётчики long; адаптер IEnergyStorage использует int, насыщение при преобразовании, ограничение на один вызов и общий лимит за тик. Проверять отрицательные запросы, переполнение, simulate без мутации, no energy creation. Реальные возможности SQ Nuclear НЕ измерены: все следующие числа — предварительный пресет, до M0 не считать их достижимыми. Ввести `energyScale` (положительный коэффициент, по умолчанию 1) и отдельные профили. Стоимость не должна зависеть от наличия конкретного генератора; SQ Nuclear — рекомендуемая энергетика, но не hard dependency.

| Устройство | Потребление / пропускная способность | Буфер / прочее |
|---|---|---|
| Threshold I | 20 000 FE/t удержание | 20 млн FE за открытие; буфер 40 млн |
| Межпространственный шлюз | до 200 000 FE/t вход | КПД 90%, буфер каждой стороны 20 млн |
| Ретранслятор | 1 000 FE/t служебная нагрузка | 100 000 FE/t передача, радиус 64 блока |
| Якорь I | 2 000–50 000 FE/t | радиус 16–64, буфер 10 млн |
| Сканер стационарный | 10 000 FE/t | 200 000 FE за скан |
| Фазовый подавитель | 100 000 FE/t при активации | 5 млн буфер |
| Лаборатория | 25 000 FE/t | 30 секунд на базовый анализ |
| Бур реальности | 500 000 FE/t | 600 млн FE за глубокий проход |
| Origin, один узел | 1 млн FE/t | 3 узла одновременно, 120 секунд |

Удержание Threshold не включает мощность передаваемой энергии. Межпространственная передача не бесплатна: исходный буфер уменьшается на gross, принимающий увеличивается на floor(gross×efficiency); остаток — потери. При заполнении приёмника уменьшить gross до допустимого, никогда не выбрасывать энергию без учёта. Все операции на серверном потоке. На каждый тик сохраняется бюджет порта: нельзя обойти лимит несколькими вызовами. MVP передача только односторонняя и напрямую между парой устройств, без собственного графа проводов; локальная разводка через сторонние FE кабели или соседние блоки. Для самостоятельного режима добавить простой ограниченный кабель/порт, без генератора в survival; тестовый источник только creative/operator. Встроенный генератор не нужен.

Позднее сеть ретрансляторов — ориентированный от источника граф с уникальными узлами и запретом циклического маршрута, ограничением полосы, потерями и приоритетами: возврат/связь > якоря > исследования > боевые устройства. Привязка пары через UUID, проверка владельца, измерения, расстояния; нельзя клонировать ID предметом. Не загружать чанки всей трассы. MVP работает только с загруженными узлами; при выгрузке одного конца обмен останавливается. У игрока в Закулисье один ограниченный билет на домашний шлюз (опционально), остальные части электростанции должны быть загружены игроком или сторонним chunk loader. GUI объясняет причину отсутствия мощности. Не вмешиваться в охлаждение/управление SQ Nuclear: выделенный внешний буфер, приоритеты касаются только нашего оборудования.

Портал: OFF → CHARGING → READY → OPEN → BROWNOUT → OFF. Не открывается до накопления полной цены; при открытии списание один раз. При потере питания 200 тиков льготного режима, затем закрытие; обратный аварийный выход всегда доступен, чтобы игрок не оказался необратимо заперт. Аварийный выход не позволяет войти бесплатно и не транспортирует груз автоматически; цена — потеря незавершённого исследования и cooldown 5 минут, без удаления инвентаря. Позиция возврата хранится на сервере; если портал разрушен, безопасная позиция рядом с ним или спавн мира. Телепортация в транспортных средствах/с пассажирами в MVP запрещена с объяснением.

Баланс: M0 измеряет устойчивую выдачу SQ Nuclear, максимальный поток одного порта, буфер, фактическое FE/t на нагрузке и поведение при отключении. Подобрать пресеты: первый портал доступен ранней энергетике; 3–5 якорей требуют полноценного реактора; финальная операция требует нескольких энергоблоков или длительного накопления и высокой полосы. Цель не абсолютный запрет альтернативных генераторов, а реальная цена мощности. Опциональный datapack прогрессии может требовать компоненты SQ Nuclear после проверки registry IDs.

## 5. Reality Engine
Стабильность S ∈ [0,1] определяется в загруженных секторах (для MVP — на уровне чанка, выборка по центру), базовая B зависит от профиля уровня и seed. Якорь имеет радиус R и мощность P; цена P(R)=ceil(K×(R/16)^2), K=3125 FE/t по умолчанию, при R=64 получаем 50 000 FE/t. При частичном питании q=clamp(received/required,0,1). Вклад A=max(0,1−d/R)×q. Перекрытия: S_target = 1−(1−B)×product(1−A_i), ограничено [0,1]. Раз в 20 тиков S приближается к цели: рост до 0.08 за секунду, падение до 0.04; гистерезис безопасной зоны: вход 0.8, выход 0.65. На границе радиуса нет вклада; гарантированная безопасная зона меньше номинального R. Индекс якорей по чанкам, только соседние кандидаты. Оплата полного тика происходит до начисления эффекта. Для MVP обновлять только загруженные чанки с игроком/активной машиной; при повторной загрузке начальное S вычислять из текущего питания, не начислять бесплатную работу за офлайн. Не хранить запись для каждого когда-либо посещённого чанка: вычисляемые данные transient, сохранять лишь явные изменения и наблюдения.

| S | Эффекты |
|---|---|
| 0–0.25 | помехи, опасные звуки, высокий шанс сущностей |
| 0.25–0.65 | нестабильная навигация, ограничение исследовательских установок |
| 0.65–0.8 | частичная безопасность, предупреждения |
| 0.8–1 | подавление спавна, полноценная работа исследований |

Стабильность не запрещает ставить обычные блоки; не стирает инвентарь и не ломает машины. Эффекты только в собственных измерениях. Доступность особых дверей может меняться при низкой S, но маршрут эвакуации защищён. Ограничить громкость/частоту звуков, вспышки отключаемы; не применять сильное мерцание по умолчанию.

## 6. Сущности и исследование
MVP: один оригинальный моб `phase_watcher` — медленный наблюдатель, появляется в нестабильных секторах, держится на расстоянии, приближается при потере связи. Состояния IDLE → STALK → MANIFEST → RETREAT. Вне активного поля фазового подавителя обычный урон не завершает бой; в поле он становится уязвим. Проверка server-side damage, не только визуальная броня. Creative/operator допускает удаление. Моб не телепортируется в защищённый сектор, не проходит в обычный мир, не разрушает машины. Ограничение количества на игрока и сектор; не спавнить за пределами загруженных чанков.

Будущее: Smiler-подобная сущность, подавляемая освещением; Architect, изменяющий рёбра графа, не блоки игрока; Null, временно нарушающий работу нашего оборудования в пределах фронта; Colossus, чья уязвимость требует нескольких синхронных станций. Разные контрмеры, а не рост HP. Null не отключает реактор и не модифицирует чужие кабели. Не использовать постоянные волны как основной режим.

Исследования: серверный реестр `ResearchDefinition` с ID, prerequisites, стоимостью энергии, длительностью, требуемыми образцами и эффектом. Проверять DAG при загрузке. Сканер выдаёт образец с уникальным идентификатором аномалии; лаборатория резервирует входы, списывает энергию по тикам, сохраняет прогресс, при остановке не выдаёт результат; результат фиксируется один раз. MVP — 3 типа POI (сигнал, повторяющаяся комната, фазовый след) и одна цепочка открытия подавителя. Предметы и рецепты генерировать через datagen, прогрессию показывать в журнале; скрытые исследования открываются по находкам. Сервер проверяет prerequisites при запуске, а не только в JEI.

## 7. Финал и бесконечный эндгейм
Origin — локальная аномалия, не источник всей бесконечности. Чтобы завершить операцию, активировать три узла разных уровней, обеспечить питание и стабильность каждого 120 секунд; краткий сбой допускает паузу/частичный откат. Сущность нарушает работу локальной сети и требует переключения мощности; нет угрозы Overworld. Победа открывает новые алгоритмы адресации, более дальние экспедиции, редкие шаблоны, инструменты картографии и собственные стабильные карманы. Нет глобальной зачистки, обязательного сброса мира или бесконечного роста цены. Повторяемые экспедиции генерируются по seed из набора задач (найти, закрепить, исследовать, эвакуировать), с ограниченными наградами и разной геометрией. Не создавать награды за повторное вход/выход из одной комнаты.

## 8. UX и художественный стиль
Блоки — промышленный бетон, сталь, кабельные вводы, аналоговые приборы, зелёные/янтарные дисплеи, минимум футуристических голограмм. Level 0: низкие потолки, ковролин, тёплые лампы, длинная реверберация; тишина важнее музыки. Свои текстуры 16/32 px, vanilla JSON models и оригинальные OGG; GeckoLib позднее. Интерфейс машин: входная мощность, запрос, буфер, причина остановки, состояние связи, радиус/стабильность. Журнал экспедиции: адрес сектора, заметки, найденные сигналы, маршрут, исследование. Не показывать глобальный процент освоения. HUD сканера локальный, без всевидящего радара. Локализация en_us и ru_ru. Настройки звука, мерцания, субтитры, контраст без зависимости только от цвета.

## 9. Техническая архитектура
Один Gradle-проект на старте, пакеты по ответственности. Не дробить на микросервисы. Чистые алгоритмы не импортируют Minecraft; интеграции через интерфейсы.
```
src/main/java/.../industrialthreshold/
  core/          bootstrap, registries, config
  worldgen/      ChunkGenerator, LevelProfile, template placement
  topology/      SectorAddress, SectorPlanner, EdgeKey, PortalGraph
  energy/        LongEnergyBuffer, FeAdapter, TransferLedger, EnergyPort
  reality/       StabilitySolver, AnchorIndex, StabilityService
  machine/       block/entity/menu, ThresholdController, AnchorController
  expedition/    ReturnService, ExpeditionRegistry, ChunkTicketBudget
  research/      ResearchGraph, ResearchService, POI, Journal
  entity/        PhaseWatcher, combat rules
  persistence/   SavedData codecs, migration
  network/       payloads, validation
  compat/        sqnuclear, cctweaked, jei (isolated)
  client/        renderer, screens, sound, overlays
src/main/resources/{assets,data}/industrial_threshold/
src/generated/resources/
src/test/java/  pure unit/property tests
src/main/java/.../gametest/  or dedicated MDK test source set
```

Persistence: BlockEntity NBT for buffer, settings, job state; world-level SavedData (overworld storage) for link UUIDs, research, portal pairs, POI claims, schemaVersion; player attachment or persistent server data for return address and journal; chunk data only when genuinely necessary. `setDirty` on mutation; persist IDs and primitive values, not live object refs. Invalidate capability cache on removal/side changes. On load validate schema and bounds; migration additive, no silent data wipe. Save files per world, no static global mutable state shared across worlds. Cross-chunk transfer not atomic across crash: avoid duplicating energy by limiting in-flight state and reconcile via transfer IDs/sequence if durable transfer is introduced; MVP stops on unload and must test normal restart, document crash consistency limitation.

Network: versioned payloads; request machine position + action only, server derives actor and validates distance, dimension, menu/ownership, values, rate limit. Sync GUI only to viewers, 5–10 Hz max; bounded strings/collections, no arbitrary NBT from clients. No world scan on client request. Client visual effects cannot alter server state. Dedicated server must load without client class references.

Performance: no full-world iteration, no per-tick block cube scan, no unbounded queue or cache. Tick budgets: stability every 20 ticks, POI checks ≤1/s/player, max 8 active anchors per indexed query initially (reject excess or aggregate deterministically), capped spawn attempts, bounded chunk tickets (default 4 remote chunks per player, 16 per server). Profiling baseline on fixed hardware, seed and view distance; target 20 TPS with 2 players and 20 anchors, additional p95 server tick ≤5 ms over baseline, no growth in retained active-state maps after unload. Targets not measured yet. Generation async work must be pure; Minecraft world access only on appropriate thread.

## 10. Dependencies and tools
| Dependency | Role | Status |
|---|---|---|
| Minecraft 1.21.1 | platform | hard |
| NeoForge 21.1.x | loader, FE, registry, networking | hard; pin tested patch |
| JDK 21 | compile/runtime | hard |
| Gradle wrapper + ModDevGradle | build | official MDK pinned revision |
| Mojang mappings, optional Parchment | API names | pin from MDK |
| JUnit Jupiter 5 | pure tests | test-only, exact version pinned M0 |
| NeoForge GameTest | in-world tests | bundled |
| SQ Nuclear | recommended energy source | optional runtime, exact release + dependencies M0 |
| GeckoLib | animated models | optional later; may be required by SQ Nuclear distribution |
| JEI / Jade | recipe/info integration | optional later |
| CC:Tweaked | telemetry/control peripheral | optional later |
| Create / Aeronautics | transport | optional later, no hard dependence |
| Oritech / AE2 / Mekanism | alternative machinery | optional pack, not tested |
| Blockbench, GIMP/Krita, Audacity | assets | external developer tools |
| Git, GitHub Actions | repository/CI | development |

References for exact version/API verification:
- https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle
- https://docs.neoforged.net/docs/1.21.1/gettingstarted/
- https://docs.neoforged.net/docs/1.21.1/inventories/capabilities/
- https://docs.neoforged.net/docs/1.21.1/datastorage/saveddata/
- https://docs.neoforged.net/docs/1.21.1/misc/gametest/
- https://github.com/SideQuestServer/SQ-Nuclear
- https://www.curseforge.com/minecraft/mc-mods/sq-nuclear

Do not infer compatibility from shared loader alone. M0 create `docs/dependencies.md` with artifact coordinates/file IDs, hashes where feasible, licenses, mandatory transitive dependencies, verified commands and results. SQ Nuclear integration first test adjacent standard FE sink and actual transfer direction/limits; if unsupported, inspect legal public API and implement adapter or mark blocked. Never require unofficial binary downloads. Prefer original code/assets; proposed project license MIT subject to owner approval; audit all third-party notices and Backrooms source material before publication.

## 11. Roadmap and acceptance
- M0 — Bootstrap: official MDK, minimal registry, dev client/server, CI, JUnit, GameTest smoke, creative FE test source/sink, SQ Nuclear measurements and dependency lock. Exit: build + test + GameTest + dedicated boot, integration report with working transfer or explicit blocker.
- M1 — Infinite Level 0: deterministic sector planner, connected seams, chunk generator, templates, debug entry/return. Exit: negative coordinates, varied generation order, restart and exploration tests pass; no forced neighbor generation.
- M2 — Powered entry and stabilization: Threshold, paired gateway, energy budget, anchor, UI, return safety. Exit: complete power loss/recovery, buffer accounting, reload, two-player tests.
- M3 — Vertical slice: phase watcher, suppressor, 3 POIs, lab, scanner, journal, survival recipes, basic sounds. Exit: playable loop from power to research and combat, no creative commands required; without power no high-level completion. v0.1 MVP.
- M4 — Level 1, physical route building, logical door transitions, repeatable expeditions, sparse map, optional FE transport/CC telemetry. v0.3.
- M5 — levels 2/3/37/94, deeper research, more entities, robust network. v0.4–0.5.
- M6 — Origin operation, endless postgame, performance and localization, compatibility pack. v1.0.

Non-goals for MVP: real non-Euclidean renderer, runtime-created dimensions, fully simulated unloaded world, complex multiblock assembly, moving Aeronautics portal, multiplayer factions, dozens of entities, automated drones, new generators, integration with every tech mod. Preserve extension interfaces but implement only working slice. Do not mark later features complete using placeholders.

### Референсы и приёмка уровней

Перед реализацией нового уровня изучить опубликованное описание и визуальные референсы. Зафиксировать источник, узнаваемые пространственные признаки и собственную игровую задачу. Для приёмки проверить переход в survival, достижимость цели и возврат, а также снять вид из игрового клиента. Модель мира, тексты и графику создавать для проекта.

Для M5 инженерные галереи с трубами и машинными нишами опираются на [Level 2](https://backrooms-wiki.wikidot.com/level-2), кирпичные электрические коридоры с машинными залами — на [Level 3](https://backrooms-wiki.wikidot.com/level-3). Белые бассейны с колоннами и обходами опираются на [Level 37](https://backrooms-wiki.wikidot.com/level-37), холмы с маленькими домами и сменой опасности после заката — на [Level 94](https://backrooms-wiki.wikidot.com/level-94).

Для последующих изменений офисов используются [фотография интерьера в Ошкоше](https://commons.wikimedia.org/wiki/File:HobbyTown_USA_Oshkosh_interior_under_construction_2002_(The_Backrooms).jpg) и существующее решение о разведке. Для складов ориентиры — широкие бетонные пролёты, редкие опоры и чередование открытой и служебной зоны. [Level 1](https://backrooms-wiki.wikidot.com/level-1)

Для авторского Origin пространственными ориентирами служат замкнутый высокий двор с рядами окон и верхними переходами из [Level 188](https://backrooms-wiki.wikidot.com/level-188), а для технических проходов — оборудование и освещение [Level 3](https://backrooms-wiki.wikidot.com/level-3). В центре находятся медное перекрестие и две резервные панели. В дальних секторах меняются высота галерей, приборные стойки и положение световых окон. Развёрнутые игроком сети и постройки сохраняются при каждой смене адреса.

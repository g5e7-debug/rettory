# Как превратить эти исходники в мод для Minecraft Forge 1.20.1

Пошаговая инструкция на примере мода **Rettory: Chest Highlight** (подсветка сундуков сквозь стены, клавиша **H**).

> Если брать этот репозиторий как есть — шаги 3–5 уже выполнены, начинайте с шага 6 (установка в игру) или с шага 7 (своя сборка). Инструкция ниже объясняет, как это было сделано и как повторить с нуля с любыми файлами.

---

## 0. Что понадобится

| Что | Зачем | Где взять |
|---|---|---|
| **JDK 17** (не JRE!) | компиляция мода и запуск Gradle | [adoptium.net](https://adoptium.net) → Temurin 17 LTS |
| Minecraft **1.20.1** + **Forge 47.2.18** (или новее 47.x) | целевая версия игры | files.minecraftforge.net |
| Интернет при первой сборке | Gradle, Forge и Minecraft качаются один раз, потом кэш в `~/.gradle` | — |
| (желательно) IntelliJ IDEA / VS Code | удобнее править и запускать `runClient` | — |
| ~2–3 ГБ свободного места на первую сборку | декомпиляция Minecraft | — |

Проверка Java в терминале — должна быть именно 17.x:

```bash
java -version        # Windows / Linux / macOS
# openjdk version "17.x.x"
```

Если там `1.8` или Java нет вовсе — поставьте JDK 17 (при установке на Windows отметьте «Set JAVA_HOME», либо Gradle сам найдёт JDK через toolchain).

---

## 1. Возьмите шаблон мода (MDK)

Чистый Forge-мод — это обычный Java-проект с Gradle. Официальный шаблон (MDK) для 1.20.1:

1. Откройте https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html
2. Для версии **47.2.18** скачайте **MDK** (zip).
3. Распакуйте в удобную папку. Внутри уже есть: `build.gradle`, `settings.gradle`, `gradle.properties`, папки `src/main/java/...`, `src/main/resources/META-INF/mods.toml`, Gradle Wrapper.

Структура готового мода:

```
ваш-мод/
├── build.gradle                  ← плагины, версия Forge, mappings, java 17
├── settings.gradle               ← репозитории плагинов (forge, parchment, portal)
├── gradle.properties             ← версия мода, modid, версия MC/Forge
├── gradlew / gradlew.bat         ← запуск Gradle без установки Gradle
├── src/main/java/com/rettory/
│   ├── Rettory.java              ← главный класс мода (@Mod)
│   └── client/                   ← клиентский код
│       ├── ChestHighlightClient.java
│       └── ClientModEvents.java
└── src/main/resources/
    ├── META-INF/mods.toml        ← описание мода для загрузчика Forge
    ├── pack.mcmeta
    └── assets/rettory/lang/      ← переводы
        ├── ru_ru.json
        └── en_us.json
```

---

## 2. Положите исходники по правильным путям

Имя пакета в `.java`-файле обязано совпадать с папкой, иначе компилятор не найдёт классы. Для наших файлов:

| Было (загрузка) | Стало в проекте | Что поправить внутри |
|---|---|---|
| `ChestHighlightMod.java` | `src/main/java/com/rettory/Rettory.java` | пакет `com.rettory`; `@Mod("rettory")` |
| `ChestHighlightClient.java` | `src/main/java/com/rettory/client/ChestHighlightClient.java` | пакет `com.rettory.client`; импорт `com.rettory.Rettory`; modid = `Rettory.MOD_ID` |
| `ClientModEvents.java` | `src/main/java/com/rettory/client/ClientModEvents.java` | пакет `com.rettory.client`; modid = `Rettory.MOD_ID` |
| `mods.toml` | `src/main/resources/META-INF/mods.toml` | `modId="rettory"`, зависимости с `side="CLIENT"` |
| `ru_ru.json` | `src/main/resources/assets/rettory/lang/ru_ru.json` | ключи переименовать под modid (см. ниже) |

**Правило modid:** только строчные латинские буквы, цифры и `_`. Это одно слово должно совпадать **везде**: в `@Mod("rettory")`, в `mods.toml` (`modId` и заголовки `[[dependencies.rettory]]`), в папке `assets/rettory/`, в блоке `runs` в `build.gradle` (`mods { rettory { ... } }`), в ключах языка. Поменяли modid в одном месте — поменяйте во всех, иначе мод не загрузится или не найдёт переводы.

---

## 3. Главный класс мода

```java
package com.rettory;

import net.minecraftforge.fml.common.Mod;

@Mod(Rettory.MOD_ID)                       // ← Forge ищет этот класс при старте
public class Rettory {
    public static final String MOD_ID = "rettory";

    public Rettory() {
        // конструктор вызывается загрузчиком один раз при старте игры
    }
}
```

Без `@Mod` с вашим modid Forge мод вообще не увидит.

---

## 4. Клиентская логика (подсветка и клавиша)

В этом моде две клиентские части — важно, **на каких шинах** они висят:

1. **MOD-шина** (жизненный цикл): регистрация клавиши. Событие `RegisterKeyMappingsEvent` срабатывает при загрузке мода, его слушает `ClientModEvents` (`bus = Mod.EventBusSubscriber.Bus.MOD`):

```java
@Mod.EventBusSubscriber(modid = Rettory.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientModEvents {
    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(ChestHighlightClient.TOGGLE_KEY);   // ← сама клавиша H
    }
}
```

2. **FORGE-шина** (обычная, по умолчанию): тики и рендер. Их слушает `ChestHighlightClient`:

```java
@Mod.EventBusSubscriber(modid = Rettory.MOD_ID, value = Dist.CLIENT)
public final class ChestHighlightClient {
    public static final KeyMapping TOGGLE_KEY = new KeyMapping(
            "key.rettory.toggle",                 // ключ перевода (см. шаг 5)
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,                      // клавиша по умолчанию — H
            "key.categories.rettory");            // категория в настройках управления

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        // раз в 10 тиков: найти сундуки вокруг игрока (findChests)
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        // на AFTER_PARTICLES: нарисовать контуры с отключённым depth-тестом
    }
}
```

Ключевые моменты именно для 1.20.1:

- `value = Dist.CLIENT` — класс загружается **только на клиенте**. Клиентский код без этого крашит выделенный сервер.
- Поиск сундуков: итерация по загруженным чанкам (`level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false)`), внутри — `ChestBlockEntity` (ловушечный сундук подсвечивается сам, т.к. его класс наследуется от обычного). Сканируются только загруженные чанки, поэтому радиус ограничен дальностью прорисовки.
- Рендер сквозь стены: `RenderSystem.disableDepthTest()` на время отрисовки линий + возврат `enableDepthTest()` после.
- **Матрица — JOML:** с Minecraft 1.19.3 `com.mojang.math.Matrix4f` не существует, правильно `import org.joml.Matrix4f;` (`poseStack.last().pose()` возвращает его). Это была единственная ошибка компиляции в исходной загрузке.

---

## 5. Языковые файлы

Путь: `src/main/resources/assets/<modid>/lang/<язык>.json`. Ключи обязаны совпадать с теми, что переданы в `KeyMapping`:

```json
// assets/rettory/lang/ru_ru.json
{
  "key.categories.rettory": "Rettory",
  "key.rettory.toggle": "Подсветка сундуков"
}
```

```json
// assets/rettory/lang/en_us.json
{
  "key.categories.rettory": "Rettory",
  "key.rettory.toggle": "Toggle chest highlight"
}
```

Если ключ не совпал — клавиша будет видна в настройках как сырой текст `key.rettory.toggle`.

---

## 6. `mods.toml` — паспорт мода

Файл `src/main/resources/META-INF/mods.toml`. Forge читает его **внутри готового JAR**, поэтому он должен лежать именно в `META-INF`:

```toml
modLoader="javafml"
loaderVersion="[47,)"          # диапазон версий Forge загрузчика: 47 и выше
license="MIT"

[[mods]]
modId="rettory"                 # ← совпадает с @Mod("rettory")
version="1.0.0"                 # ← версия мода (держать синхронно с build.gradle!)
displayName="Rettory: Chest Highlight"
authors="rettory contributors"
description=''' ... '''

[[dependencies.rettory]]        # ← заголовок зависит от modid
modId="forge"
mandatory=true
versionRange="[47,)"           # Forge 47.x.x, т.е. под 1.20.1
ordering="NONE"
side="CLIENT"                   # мод только для клиента

[[dependencies.rettory]]
modId="minecraft"
mandatory=true
versionRange="[1.20.1,1.21)"    # только Minecraft 1.20.1
ordering="NONE"
side="CLIENT"
```

Типичная ошибка: версия Forge в `mods.toml` шире/уже версии, с которой собран мод, — игра ругнётся «mod requires forge X» и не запустится.

---

## 7. `build.gradle` — сборочный конвейер

Для 1.20.1 рабочая связка (та, что по умолчанию в официальном MDK):

```groovy
plugins {
    id 'java'
    id 'net.minecraftforge.gradle' version '[6.0,6.2)'               // ForgeGradle 6
    id 'org.parchmentmc.librarian.forgegradle' version '1.+'        // Parchment (после ForgeGradle!)
}

group = 'com.rettory'
version = '1.0.0'                                                  // ← синхронизировать с mods.toml

java.toolchain.languageVersion = JavaLanguageVersion.of(17)

minecraft {
    mappings channel: 'parchment', version: '2023.06.26-1.20.1'      // имена классов/методов
    runs {
        client { /* стандартная конфигурация runClient, см. README */ }
    }
}

dependencies {
    minecraft 'net.minecraftforge:forge:1.20.1-47.2.18'              // ← версия Forge под 1.20.1
}
```

Три грабли, на которые мы наступили при сборке этого проекта:

1. **ForgeGradle 5.x не поддерживает Gradle 8** — ошибка `Found Gradle version Gradle 8.1.1. Versions Gradle 8.0 and newer are not supported. Use ForgeGradle 6...` Лечится либо FG 6 + Gradle 8.1.1, либо FG 5.1 + Gradle 7.6.
2. **Plugin id Parchment** — именно `org.parchmentmc.librarian.forgegradle`, а не `org.parchmentmc.librarian`. И в `settings.gradle` должны быть репозитории `maven.minecraftforge.net`, `maven.parchmentmc.org` и `gradlePluginPortal()`.
3. **Версия Parchment** должна существовать: формат `ГГГГ.ММ.ДД-1.20.1` (например `2023.06.26-1.20.1` из MDK). Несуществующая дата упадёт на этапе `downloadMappings`.

Gradle Wrapper берётся из MDK (`gradle/wrapper/gradle-wrapper.properties` → `gradle-8.1.1-bin.zip` вместе с `gradlew`, `gradlew.bat`, `gradle-wrapper.jar`). С ним не нужно ставить Gradle отдельно.

---

## 8. Сборка

В папке проекта:

```bash
./gradlew build            # Linux / macOS
gradlew.bat build          # Windows
```

Что происходит при первой сборке (5–10 минут, нужен интернет):

1. Скачиваются Gradle, ForgeGradle, Forge, Minecraft и библиотеки Mojang.
2. Minecraft декомпилируется и маппится на Parchment-имена — это самая долгая часть; результат кэшируется в `~/.gradle`, повторные сборки быстрые.
3. Компилируются ваши классы.
4. Собирается JAR и **переобфусцируется** (reobf) под production-имена — только такой JAR работает в обычной игре (а не в dev-окружении).

Готовый мод: **`build/libs/rettory-1.0.0.jar`** — это и есть файл для игроков. Не путайте его с файлами в `build/tmp` и не раздавайте `*-sources.jar`, если не настраивали его специально.

Быстрая проверка перед раздачей — что внутри JAR:

```bash
jar tf build/libs/rettory-1.0.0.jar     # или unzip -l
# META-INF/mods.toml
# com/rettory/Rettory.class
# com/rettory/client/ChestHighlightClient.class
# assets/rettory/lang/ru_ru.json ...
```

### Тест без установки в игру

```bash
./gradlew runClient
```

Поднимется «девовая» копия Minecraft сразу из исходников (первый запуск качает ассеты — долго). В ней можно проверять клавишу H и подсветку, не трогая обычную игру. Если в IDE нужны готовые конфиги запуска — `./gradlew genIntellijRuns`.

---

## 9. Установка в обычную игру

1. Установите Minecraft 1.20.1 с профилем **Forge 1.20.1-47.2.18+** (инсталлятор с files.minecraftforge.net → «Install client» → выбрать в лаунчере).
2. Положите `rettory-1.0.0.jar` в папку `mods`:
   - Windows: `%appdata%\.minecraft\mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`
3. Запустите профиль Forge. Проверка: в главном меню кнопка **Mods** — в списке есть «Rettory: Chest Highlight».
4. Зайдите в мир, поставьте сундук, отойдите за стену — виден золотой контур. Нажимайте **H** — подсветка вкл/выкл, в чат падает сообщение.
5. Если игра крашится при старте — подробности в `.minecraft/crash-reports/` и логе `.minecraft/logs/latest.log` (ищите свой modid).

На выделенный сервер этот мод **ставить не нужно и нельзя** — он клиентский (`side="CLIENT"`, весь код под `Dist.CLIENT`).

---

## 10. Если нет JDK / нет сети до Maven Forge

- **GitHub Actions** (так собран этот проект): workflow на `ubuntu-latest` с `actions/setup-java` (JDK 17) и `./gradlew build` — раннер GitHub свободно ходит на все Maven-хосты. Готовый JAR можно забирать артефактом запуска или коммитить обратно в ветку. Этот способ работает даже из песочниц без Java.
- **Свой компьютер:** JDK 17 + интернет один раз на первую сборку — дальше всё в кэше `~/.gradle`.

---

## 11. Частые ошибки и их лечение

| Симптом | Причина | Лечение |
|---|---|---|
| `Unsupported class file major version` / `No matching toolchain` | стоит Java 8/11 или только JRE | поставьте **JDK 17** |
| `Found Gradle version 8.1.1... not supported. Use ForgeGradle 6` | FG 5.x + Gradle 8 | FG `[6.0,6.2)` + Gradle 8.1.1 **или** FG 5.1 + Gradle 7.6.x |
| `cannot find symbol: class Matrix4f, package com.mojang.math` | код писан под ≤1.19.2 | `import org.joml.Matrix4f;` |
| `Plugin [id: 'org.parchmentmc.librarian'] was not found` | неверный id плагина | `org.parchmentmc.librarian.forgegradle` + репозиторий в `settings.gradle` |
| Падает `downloadMappings` | несуществующая версия Parchment | версия из MDK, напр. `2023.06.26-1.20.1`, либо `channel: 'official', version: '1.20.1'` |
| Игра: «mod requires forge/minecraft …» | версии в `mods.toml` не подходят | `versionRange` под вашу сборку: `[47,)` и `[1.20.1,1.21)` |
| Клавиша не появляется в настройках | не зарегистрировали на MOD-шине | `@SubscribeEvent` в классе с `bus = Bus.MOD` на `RegisterKeyMappingsEvent` |
| В настройках сырое имя `key.rettory.toggle` | ключ не совпал с lang-файлом | ключи в `assets/rettory/lang/*.json` = строкам в `KeyMapping` |
| Подсветки не видно | выключена (H), чанк не загружен, маленькая дальность прорисовки | скан только по загруженным чанкам; радиус 48 блоков |
| Краш на сервере при старте | клиентский код в общем классе | `value = Dist.CLIENT` и никаких ссылок на клиент из common-кода |
| Мод «не находит» после переименования modid | modid разошёлся по файлам | `@Mod`, `mods.toml` (+заголовки зависимостей), `assets/<modid>`, `runs` в build.gradle — везде одинаково |
| Мод работает в `runClient`, но не в обычной игре | взяли dev-jar вместо production | брать `build/libs/*.jar` после `./gradlew build` (там reobf) |
| Кракозябры в русских строках | кодировка не UTF-8 | `options.encoding = 'UTF-8'` в `tasks.withType(JavaCompile)` (уже есть в build.gradle) |

---

## 12. Шпаргалка (коротко)

```
1. JDK 17 + интернет
2. MDK 1.20.1-47.2.18 → распаковать (или клонировать этот репозиторий)
3. Исходники в src/main/java/<пакеты>, lang в assets/<modid>/lang
4. @Mod("rettory") + modid везде одинаковый
5. mods.toml: modId, version = build.gradle, side CLIENT
6. build.gradle: FG 6, parchment-plugin forgegradle, forge 1.20.1-47.2.18
7. ./gradlew build  →  build/libs/rettory-1.0.0.jar
8. (тест) ./gradlew runClient
9. Jar в .minecraft/mods → запустить профиль Forge → клавиша H
```

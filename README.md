# Rettory: Chest Highlight

Клиентский мод для **Minecraft 1.20.1** (Forge 47+) — подсвечивает сундуки сквозь стены.

## Что делает

- Раз в 0,5 секунды сканирует загруженные чанки в радиусе **48 блоков** от игрока.
- Обычные и ловушечные сундуки рисует золотым контуром поверх стен (depth-тест отключён на время отрисовки линий).
- Переключение — клавиша **H** (настраивается в «Управление») или чат-сообщение о текущем состоянии.

Мод только клиентский: на сервер его ставить не нужно.

## Установка

1. Установи Minecraft 1.20.1 и **Forge 1.20.1-47.2.18** (или любой новее из ветки 47.x).
2. Положи собранный `rettory-1.0.0.jar` в папку `mods`.
3. Запусти игру, в мире нажми **H**, чтобы включить/выключить подсветку.

## Сборка из исходников

Нужен JDK 17.

```bash
./gradlew build        # Linux/macOS
gradlew.bat build      # Windows
```

Готовый JAR будет в `build/libs/rettory-1.0.0.jar`.

Для запуска клиентской отладочной копии игры из исходников:

```bash
./gradlew runClient
```

## Структура

- `src/main/java/com/rettory/Rettory.java` — точка входа мода (`@Mod("rettory")`).
- `src/main/java/com/rettory/client/ChestHighlightClient.java` — поиск сундуков и рендер контуров.
- `src/main/java/com/rettory/client/ClientModEvents.java` — регистрация клавиши на MOD-шине.
- `src/main/resources/assets/rettory/lang/` — переводы клавиши (RU/EN).
- `src/main/resources/META-INF/mods.toml` — метаданные мода.

## Лицензия

MIT

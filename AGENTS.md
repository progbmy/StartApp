# AGENTS.md — правила работы с проектом StartApp

Инструкция для AI-агентов и разработчиков, работающих с репозиторием `StartApp`.
Перед любой задачей прочитайте этот файл и [docs/architecture.md](docs/architecture.md) —
там описано устройство проекта и как связаны слои.

## О проекте

`StartApp` — учебный Android-магазин приложений: список приложений, карточка
приложения, установка/удаление, вишлист, «понравившиеся», загрузка рейтингов.

Стек: **Kotlin**, **Jetpack Compose**, **MVVM + Clean Architecture**, **Hilt** (DI),
**Room** (локальный кэш), **Retrofit** (сеть), корутины и `Flow`/`StateFlow`.

## Архитектура (кратко)

Четыре слоя, зависимости направлены внутрь (домен ни от чего не зависит):

- `presentation` — Compose-экраны и ViewModel; работает только с доменными моделями.
- `domain` — модели (`App`) и контракты-порты (`AppRepository`, `RatingRepository`), use case.
- `data` — источники данных (сеть, Room, демо), мапперы DTO/Entity → domain, реализации репозиториев.
- `di` — Hilt-модули, связывающие интерфейсы с реализациями.

Подробно — в [docs/architecture.md](docs/architecture.md).

## Стиль кода

- Kotlin, официальный стиль (`kotlin.code.style=official`), отступ — 4 пробела, без табов.
- Публичные классы, функции и свойства документируются **KDoc на русском языке**.
- Имена: классы и интерфейсы — `PascalCase`; функции, свойства, параметры — `camelCase`;
  константы — `UPPER_SNAKE_CASE`; Compose-композибы — `PascalCase`.
- Состояние экрана — `sealed interface` с вариантами `data object` / `data class`
  (см. `AppDetailUiState`, `AppListUiState`, `InstallState`).
- Асинхронщина — корутины и `Flow`/`StateFlow`; не блокировать поток, не использовать
  `runBlocking` в продакшн-коде.
- Compose-экраны — **stateless**: состояние и колбэки приходят снаружи из Route/ViewModel.
- В слой `domain` не класть Android-типы (`Context`, `R`, drawable, Compose-типы).
  Маппинг «id → иконка/снимок» живёт в `presentation` (см. `App.icon()`).
- Строки UI — в `res/values/strings.xml`, не хардкодить текст в Compose-коде.

## Коммиты

- Короткая тема в повелительном наклонении, при необходимости префикс:
  `feat:`, `fix:`, `docs:`, `test:`, `refactor:`; учебные работы — `ДЗ-<номер>: ...`.
- Один коммит = одна логическая задача; не смешивать фичу и рефакторинг.
- Перед коммитом обязательно собрать проект и прогнать тесты (см. «Порядок проверки»).
- **Не коммитить**: `local.properties`, `.idea/`, `.gradle/`, `build/`, `.kotlin/`.

## Порядок проверки изменений

1. Сборка: `./gradlew :app:assembleDebug` — код компилируется, APK собирается.
2. Юнит-тесты: `./gradlew :app:testDebugUnitTest` — логика ViewModel/репозиториев/мапперов.
3. UI-тесты (нужен запущенный эмулятор/устройство):
   `./gradlew :app:connectedDebugAndroidTest`.
4. Ручная проверка нужного экрана на эмуляторе (команды ниже).

Если изменили схему Room — повысьте `version` в `AppDatabase` и убедитесь,
что миграция/пересоздание не роняет приложение (`fallbackToDestructiveMigration`).

## Команды

Сборка и тесты (крест-платформенно; на Windows — `gradlew.bat`):

```bash
./gradlew :app:assembleDebug            # debug APK
./gradlew :app:assembleRelease          # release APK
./gradlew :app:testDebugUnitTest        # юнит-тесты (JVM)
./gradlew :app:connectedDebugAndroidTest  # инструментальные/UI-тесты (эмулятор)
```

Проверка экрана на эмуляторе (AVD `Medium_Phone_API_35`):

```bash
# запустить эмулятор (путь к SDK из local.properties)
"%LOCALAPPDATA%\Android\Sdk\emulator\emulator.exe" -avd Medium_Phone_API_35

# установить и запустить приложение
./gradlew :app:installDebug
adb shell am start -n ru.mobile.startapp/.MainActivity

# проверить дерево доступности и сделать скриншот
adb shell uiautomator dump
adb exec-out screencap -p > screen.png
```

## Правила для типичных задач

- **Новая фича:** сначала запишите требования и критерии проверки в `specs/<имя>.md`,
  составьте план, и только потом реализуйте. Проверяйте реализацию по критериям из спеки.
- Не менять публичные контракты `domain` (интерфейсы репозиториев, модель `App`)
  без необходимости; если меняете — обновите реализации, мапперы и тесты.
- Данные текут `data → domain → presentation`; представление не знает о DTO, Room и сети.
- На новую логику ViewModel/репозитория — юнит-тест (`app/src/test`),
  на новый экран или состояние — UI-тест (`app/src/androidTest`).
- Ссылки на файлы в документации давайте относительным путём от корня репозитория.

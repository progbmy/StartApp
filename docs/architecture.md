# Архитектура проекта StartApp

Документ описывает устройство проекта: слои, поток данных и то, как состояние
доводится до Compose. Правила работы с репозиторием — в
[AGENTS.md](../AGENTS.md).

Проект построен по мотивам **Clean Architecture + MVVM**: зависимости направлены
«внутрь», к домену. Слой `presentation` знает о `domain`, `data` реализует
контракты `domain`, а `domain` не зависит ни от чего.

```
presentation  →  domain  ←  data
     │              ▲          │
     └── di (Hilt) ─┴──────────┘
```

## Пакеты и их ответственность

Корень исходников: `app/src/main/java/ru/mobile/startapp/`.

### `presentation` — слой представления

Compose-экраны и ViewModel. Работает **только с доменными моделями** (`domain.App`)
и не знает о DTO, Room и сети.

- `presentation/list/` — экран списка приложений:
  [AppListScreen.kt](../app/src/main/java/ru/mobile/startapp/presentation/list/AppListScreen.kt) (stateless UI),
  [AppListRoute.kt](../app/src/main/java/ru/mobile/startapp/presentation/list/AppListRoute.kt) (связка с ViewModel),
  [AppListViewModel.kt](../app/src/main/java/ru/mobile/startapp/presentation/list/AppListViewModel.kt) (состояние, рейтинги).
- `presentation/detail/` — карточка приложения:
  [AppDetailScreen.kt](../app/src/main/java/ru/mobile/startapp/presentation/detail/AppDetailScreen.kt),
  [AppDetailRoute.kt](../app/src/main/java/ru/mobile/startapp/presentation/detail/AppDetailRoute.kt),
  [AppDetailViewModel.kt](../app/src/main/java/ru/mobile/startapp/presentation/detail/AppDetailViewModel.kt).
- `presentation/navigation/` — навигация:
  [AppNavHost.kt](../app/src/main/java/ru/mobile/startapp/presentation/navigation/AppNavHost.kt),
  [AppRoutes.kt](../app/src/main/java/ru/mobile/startapp/presentation/navigation/AppRoutes.kt).
- `presentation/components/` — общие состояния (загрузка/сообщение):
  [StateViews.kt](../app/src/main/java/ru/mobile/startapp/presentation/components/StateViews.kt).
- `presentation/AppIcon.kt` — маппинг «id приложения → иконка» (Android-специфичный,
  поэтому живёт именно здесь, а не в домене).
- `presentation/AppScreenshots.kt` — подбор снимков приложения по id (тот же приём,
  что и для иконки) и модель `AppScreenshot` для галереи в карточке.
- `presentation/detail/ScreenshotViewer.kt` — полноэкранный просмотр снимков:
  оверлей-диалог поверх карточки (не отдельный маршрут); состояние просмотра
  (`ScreenshotViewerState`) хранит `AppDetailViewModel`.

ViewModel отдаёт наружу `StateFlow<UiState>` (состояние экрана) и, при необходимости,
`Flow<Event>` (разовые события). Экран — stateless: всё состояние и колбэки
приходят снаружи.

### `domain` — домен

Бизнес-модели и контракты. Не зависит от Android, Compose, Room и сети.

- [App.kt](../app/src/main/java/ru/mobile/startapp/domain/App.kt) — доменная модель приложения.
- [repository/AppRepository.kt](../app/src/main/java/ru/mobile/startapp/domain/repository/AppRepository.kt) —
  порт источника данных каталога (`apps`, `observeApp`, `observeFavorites`, `toggleWishlist`, `setFavorite`).
- [repository/RatingRepository.kt](../app/src/main/java/ru/mobile/startapp/domain/repository/RatingRepository.kt) — порт рейтингов.
- [usecase/LoadRatingsUseCase.kt](../app/src/main/java/ru/mobile/startapp/domain/usecase/LoadRatingsUseCase.kt) —
  последовательная и параллельная загрузка рейтингов.
- [SimilarApps.kt](../app/src/main/java/ru/mobile/startapp/domain/SimilarApps.kt) — подбор похожих приложений.

### `data` — слой данных

Источники данных, мапперы и реализации репозиториев. Знает о домене и превращает
внешние данные в доменные модели.

- Реализации репозитория:
  [NetworkAppRepository.kt](../app/src/main/java/ru/mobile/startapp/data/NetworkAppRepository.kt)
  (Retrofit + Room, **используется в приложении**),
  [DemoAppRepositoryImpl.kt](../app/src/main/java/ru/mobile/startapp/data/DemoAppRepositoryImpl.kt)
  (демо-данные в памяти, для тестов),
  [EmulatedRatingRepository.kt](../app/src/main/java/ru/mobile/startapp/data/EmulatedRatingRepository.kt).
- Источник сети: [source/network/CatalogApiService.kt](../app/src/main/java/ru/mobile/startapp/data/source/network/CatalogApiService.kt),
  [CatalogAppDto.kt](../app/src/main/java/ru/mobile/startapp/data/source/network/CatalogAppDto.kt),
  [RatingApi.kt](../app/src/main/java/ru/mobile/startapp/data/source/network/RatingApi.kt).
- Локальное хранилище (Room): [source/local/db/AppDatabase.kt](../app/src/main/java/ru/mobile/startapp/data/source/local/db/AppDatabase.kt),
  [AppDao.kt](../app/src/main/java/ru/mobile/startapp/data/source/local/db/AppDao.kt),
  [AppEntity.kt](../app/src/main/java/ru/mobile/startapp/data/source/local/db/AppEntity.kt).
- Демо-данные и локальный DTO: [source/local/DemoAppDataSource.kt](../app/src/main/java/ru/mobile/startapp/data/source/local/DemoAppDataSource.kt),
  [AppDto.kt](../app/src/main/java/ru/mobile/startapp/data/source/local/AppDto.kt).
- Мапперы между слоями: [mapper/AppMapper.kt](../app/src/main/java/ru/mobile/startapp/data/mapper/AppMapper.kt).

**Room — единственный источник правды.** Сетевой ответ записывается в таблицу `apps`,
а UI подписывается на потоки из DAO, поэтому любое изменение в БД само доходит до экрана.

### `di` — внедрение зависимостей (Hilt)

- [AppModule.kt](../app/src/main/java/ru/mobile/startapp/di/AppModule.kt) — связывает `AppRepository`
  с `NetworkAppRepository` (через `@Binds`), рейтинги — с эмулированными реализациями.
- [DatabaseModule.kt](../app/src/main/java/ru/mobile/startapp/di/DatabaseModule.kt) — создаёт `AppDatabase` и отдаёт `AppDao`.
- [NetworkModule.kt](../app/src/main/java/ru/mobile/startapp/di/NetworkModule.kt) — создаёт `Retrofit` и `CatalogApiService`.
- Точка входа DI: [StartAppApp.kt](../app/src/main/java/ru/mobile/startapp/StartAppApp.kt) (`@HiltAndroidApp`)
  и [MainActivity.kt](../app/src/main/java/ru/mobile/startapp/MainActivity.kt) (`@AndroidEntryPoint`).

## Как карточка приложения получает данные

Поток данных для экрана карточки (`apps/{appId}`), сверху вниз:

1. **Навигация.** [AppNavHost.kt](../app/src/main/java/ru/mobile/startapp/presentation/navigation/AppNavHost.kt)
   регистрирует маршрут `apps/{appId}` и открывает
   [AppDetailRoute.kt](../app/src/main/java/ru/mobile/startapp/presentation/detail/AppDetailRoute.kt).
   `id` приложения едет аргументом маршрута.

2. **Создание ViewModel.** `AppDetailRoute` получает ViewModel через `hiltViewModel()`:
   ```kotlin
   val viewModel: AppDetailViewModel = hiltViewModel()
   ```
   Hilt подставляет зависимости в конструктор
   [AppDetailViewModel.kt](../app/src/main/java/ru/mobile/startapp/presentation/detail/AppDetailViewModel.kt):
   ```kotlin
   @HiltViewModel
   class AppDetailViewModel @Inject constructor(
       private val repository: AppRepository,
       savedStateHandle: SavedStateHandle
   ) : ViewModel()
   ```
   - `repository` — реализация `AppRepository`, привязанная в
     [AppModule.kt](../app/src/main/java/ru/mobile/startapp/di/AppModule.kt) к `NetworkAppRepository`.
   - `savedStateHandle` — аргументы маршрута; из него ViewModel достаёт `appId`
     (`savedStateHandle.get<String>(ARG_APP_ID)`), поэтому экран переживает поворот и
     смерть процесса.

3. **Подписка на данные.** В `init` ViewModel подписывается на потоки репозитория
   через `onEach` + `launchIn` (дз про корутины):
   ```kotlin
   repository.observeApp(appId).onEach { app -> _app.value = app }.launchIn(viewModelScope)
   repository.apps.onEach { apps -> _catalog.value = apps }.launchIn(viewModelScope)
   ```
   `observeApp` в [NetworkAppRepository.kt](../app/src/main/java/ru/mobile/startapp/data/NetworkAppRepository.kt)
   — это поток из Room: `appDao.getAppDetails(appId).map { it?.toDomain() }`.
   Сам каталог в БД попадает из сети: `NetworkAppRepository.loadCatalog()` вызывает
   `CatalogApiService.catalog()` и пишет ответ через `AppDao.upsertCatalog()`
   (транзакция: вставка новых строк `insertNew` + обновление контента `updateContent`),
   а записи, которых уже нет на сервере, удаляет `AppDao.deleteMissing()`.

4. **Сборка состояния экрана.** `uiState` — это `combine` трёх потоков
   (`_app`, `_catalog`, `_installState`), превращённый в `StateFlow` через `stateIn`:
   ```kotlin
   val uiState: StateFlow<AppDetailUiState> = combine(_app, _catalog, _installState) { ... }
       .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppDetailUiState.Loading)
   ```
   Варианты состояния — `sealed interface AppDetailUiState`: `Loading`, `Content`
   (несёт карточку `app`, похожие приложения `similarApps`, отметки `isInWishlist` /
   `isFavorite` и `installState`) и `NotFound`.

5. **Доставка в Compose.** `AppDetailRoute` собирает состояние с учётом lifecycle:
   ```kotlin
   val uiState by viewModel.uiState.collectAsStateWithLifecycle()
   ```
   и передаёт его в stateless-экран `AppDetailScreen(uiState = uiState, ...)`.

## Как Compose узнаёт об изменении состояния

Ключ — `collectAsStateWithLifecycle()` (из `androidx.lifecycle.runtime.compose`):

- она превращает `StateFlow<AppDetailUiState>` в объект Compose `State`, на который
  подписан Composition;
- когда репозиторий/Room эммитит новое значение (например, пользователь переключил
  вишлист и `AppDao` инвалидировал запрос), `StateFlow` обновляется → `State` обновляется →
- Compose **рекомпозирует** только те компоновщики, которые читали изменившееся состояние.

Поэтому кнопка/иконка меняется сама, без ручного обновления UI: источник правды — строка
в Room, а не состояние экрана. Разовые события (снекбар об установке) идут отдельным
`Flow<Event>` и собираются в `LaunchedEffect` в
[AppDetailRoute.kt](../app/src/main/java/ru/mobile/startapp/presentation/detail/AppDetailRoute.kt).

Состояние полноэкранного просмотра снимков (`viewerState`) — отдельный `StateFlow`
в той же ViewModel. `AppDetailRoute` собирает его своим
`collectAsStateWithLifecycle()` и передаёт в экран; сам просмотр — оверлей-диалог
поверх карточки, а не запись в back stack навигации, поэтому системный «Назад»
закрывает именно просмотр и возвращает к карточке.

## Как ViewModel получает зависимости (пример)

На примере карточки:

1. `AppDetailViewModel` помечен `@HiltViewModel`, конструктор — `@Inject`.
2. Hilt генерирует фабрику, которая в конструктор подставляет:
   - `AppRepository` — берётся из графа Hilt; конкретная реализация (`NetworkAppRepository`)
     назначена интерфейсу через `@Binds` в
     [AppModule.kt](../app/src/main/java/ru/mobile/startapp/di/AppModule.kt);
   - `SavedStateHandle` — предоставляется навигационным хабом при `hiltViewModel()`
     и содержит аргументы маршрута (`appId`).
3. `NetworkAppRepository`, в свою очередь, получает `CatalogApiService` и `AppDao`
   через свой `@Inject constructor`; `AppDao` отдаёт
   [DatabaseModule.kt](../app/src/main/java/ru/mobile/startapp/di/DatabaseModule.kt),
   а `CatalogApiService` — [NetworkModule.kt](../app/src/main/java/ru/mobile/startapp/di/NetworkModule.kt).

Итог: ни одной ручной сборки объектов — зависимости связаны аннотациями и подставляются
автоматически. Для списока приложений тот же приём:
[AppListViewModel.kt](../app/src/main/java/ru/mobile/startapp/presentation/list/AppListViewModel.kt)
получает `AppRepository` и `LoadRatingsUseCase`.

## Где смотреть тесты

- Юнит-тесты (JVM): `app/src/test/java/ru/mobile/startapp/` — ViewModel, репозитории,
  мапперы, use case; фейки — [testing/TestFakes.kt](../app/src/test/java/ru/mobile/startapp/testing/TestFakes.kt).
- UI/инструментальные тесты: `app/src/androidTest/java/ru/mobile/startapp/` — экраны и
  навигация; данные — [testing/UiTestData.kt](../app/src/androidTest/java/ru/mobile/startapp/testing/UiTestData.kt).

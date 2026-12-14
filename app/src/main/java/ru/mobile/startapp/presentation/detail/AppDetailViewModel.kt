package ru.mobile.startapp.presentation.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import ru.mobile.startapp.domain.App
import ru.mobile.startapp.domain.repository.AppRepository
import ru.mobile.startapp.domain.similarApps
import javax.inject.Inject

/** Состояние установки приложения: кнопка на карточке работает по нему. */
sealed interface InstallState {

    /** Приложение не установлено — кнопка «Установить». */
    data object NotInstalled : InstallState

    /** Идёт эмуляция установки, [progress] — 0..100. Кнопка «Отменить». */
    data class Installing(val progress: Int) : InstallState

    /** Установка завершена. */
    data object Installed : InstallState
}

/** Состояние карточки приложения. */
sealed interface AppDetailUiState {

    data object Loading : AppDetailUiState

    data class Content(
        val app: App,
        val similarApps: List<App>,
        val installState: InstallState = InstallState.NotInstalled,
        /** Добавлено ли приложение в вишлист — иконка в тулбаре смотрит сюда. */
        val isInWishlist: Boolean = false,
        /** Добавлено ли приложение в «Понравившиеся» — состояние кнопки под установкой. */
        val isFavorite: Boolean = false
    ) : AppDetailUiState

    data object NotFound : AppDetailUiState
}

/** Разовые события карточки: показываются один раз и не хранятся в состоянии. */
enum class AppDetailEvent { InstallStarted, InstallFinished, InstallCancelled }

/**
 * Состояние полноэкранного просмотра снимков карточки.
 *
 * Хранится во ViewModel, а не в Compose-состоянии экрана: просмотр — это оверлей
 * поверх карточки, а не отдельный маршрут навигации. [currentIndex] — индекс
 * текущего снимка (0-based), [totalCount] — сколько всего снимков (запоминается
 * при открытии, чтобы «Следующий»/«Предыдущий» не выходили за границы).
 */
data class ScreenshotViewerState(
    val isOpen: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0
)

/**
 * ViewModel карточки приложения.
 *
 * [AppRepository] подставляется через Hilt DI.
 * id приложения приходит из аргументов маршрута через [SavedStateHandle],
 * поэтому экран восстанавливается после смерти процесса и поворота.
 *
 * Данные не запрашиваются разово: ViewModel подписан на [AppRepository.observeApp]
 * (карточка) и [AppRepository.apps] (похожие приложения). После [toggleWishlist]
 * Room присылает обновлённую строку, подписка пересобирает [uiState],
 * и иконка в тулбаре меняется без ручного обновления состояния.
 */
@HiltViewModel
class AppDetailViewModel @Inject constructor(
    private val repository: AppRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val appId: String = savedStateHandle.get<String>(ARG_APP_ID).orEmpty()

    private val _events = Channel<AppDetailEvent>(Channel.BUFFERED)
    val events: Flow<AppDetailEvent> = _events.receiveAsFlow()

    /**
     * Прогресс установки — отдельный поток: это состояние UI, а не данные каталога.
     * В [AppDetailUiState.Content] оно попадает через [combine].
     */
    private val _installState = MutableStateFlow<InstallState>(InstallState.NotInstalled)

    /** Текущая эмуляция установки: держим ссылку, чтобы её можно было отменить. */
    private var installJob: Job? = null

    /** Карточка из БД; null — строки ещё нет (холодный старт или чужой id). */
    private val _app = MutableStateFlow<App?>(null)

    /** Каталог целиком; null — первое значение из Room ещё не пришло. */
    private val _catalog = MutableStateFlow<List<App>?>(null)

    /**
     * Состояние полноэкранного просмотра снимков. Отдельный поток: просмотр —
     * состояние UI поверх карточки, а не данные каталога.
     */
    private val _viewerState = MutableStateFlow(ScreenshotViewerState())
    val viewerState: StateFlow<ScreenshotViewerState> = _viewerState.asStateFlow()

    init {
        // Подписка на данные из БД — через onEach + launchIn (требование задания):
        // любое изменение строки в Room обновляет _app, а не только ручной запрос.
        repository.observeApp(appId)
            .onEach { app -> _app.value = app }
            .launchIn(viewModelScope)

        repository.apps
            .onEach { apps -> _catalog.value = apps }
            .launchIn(viewModelScope)
    }

    val uiState: StateFlow<AppDetailUiState> = combine(
        _app,
        _catalog,
        _installState
    ) { app, apps, installState ->
        when {
            app != null -> AppDetailUiState.Content(
                app = app,
                similarApps = apps.orEmpty().similarApps(app.id),
                installState = installState,
                isInWishlist = app.isInWishlist,
                isFavorite = app.isFavorite
            )

            // каталог ещё не пришёл в Room — показываем загрузку, а не «не найдено»
            apps.isNullOrEmpty() -> AppDetailUiState.Loading

            else -> AppDetailUiState.NotFound
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppDetailUiState.Loading
    )

    /**
     * Клик по иконке вишлиста в тулбаре.
     *
     * Состояние здесь не меняем: репозиторий переключает флаг в БД,
     * Room инвалидирует запрос, обновление приходит через [uiState].
     */
    fun toggleWishlist() {
        viewModelScope.launch {
            repository.toggleWishlist(appId)
        }
    }

    /**
     * Клик по кнопке «В понравившиеся».
     *
     * Текущее значение берём из карточки, а запись идёт в БД; обновлённый
     * `isFavorite` вернётся подпиской [observeApp] и перерисует кнопку.
     */
    fun toggleFavorite() {
        val current = _app.value ?: return
        viewModelScope.launch {
            repository.setFavorite(appId, !current.isFavorite)
        }
    }

    /**
     * Открыть полноэкранный просмотр снимков, начиная с [index].
     *
     * [total] — количество снимков у текущего приложения; запоминается, чтобы
     * кнопки «Предыдущий»/«Следующий» не выходили за границы. Если снимков нет
     * ([total] <= 0), просмотр не открывается.
     */
    fun openScreenshotViewer(index: Int, total: Int) {
        if (total <= 0) return
        _viewerState.value = ScreenshotViewerState(
            isOpen = true,
            currentIndex = index.coerceIn(0, total - 1),
            totalCount = total
        )
    }

    /** «Следующий»: увеличиваем индекс, но не заходим за последний снимок. */
    fun nextScreenshot() {
        _viewerState.update {
            if (it.isOpen && it.currentIndex < it.totalCount - 1) {
                it.copy(currentIndex = it.currentIndex + 1)
            } else {
                it
            }
        }
    }

    /** «Предыдущий»: уменьшаем индекс, но не заходим за первый снимок. */
    fun previousScreenshot() {
        _viewerState.update {
            if (it.isOpen && it.currentIndex > 0) {
                it.copy(currentIndex = it.currentIndex - 1)
            } else {
                it
            }
        }
    }

    /** «Закрыть» / системный «Назад»: сворачиваем просмотр и сбрасываем состояние. */
    fun closeScreenshotViewer() {
        _viewerState.value = ScreenshotViewerState()
    }

    /**
     * Нажатие кнопки установки.
     *
     * - установка уже идёт → отменяем [installJob] и возвращаем [InstallState.NotInstalled];
     * - иначе → переводим состояние в [InstallState.Installing] **сразу** (чтобы второй
     *   быстрый клик уже воспринимался как «Отменить», а не запускал вторую установку)
     *   и запускаем корутину установки в [viewModelScope], запоминая её в [installJob].
     */
    fun onInstallClick() {
        val current = _installState.value
        if (current is InstallState.Installing) {
            installJob?.cancel()
            installJob = null
            _installState.value = InstallState.NotInstalled
            _events.trySend(AppDetailEvent.InstallCancelled)
            return
        }

        _installState.value = InstallState.Installing(0)

        installJob = viewModelScope.launch {
            try {
                emulateInstall()
                _installState.value = InstallState.Installed
                _events.send(AppDetailEvent.InstallFinished)
            } finally {
                // джоба закончилась (успешно или отменой) — ссылку больше не держим,
                // но не затираем ссылку на новую установку: отменённая корутина может
                // доехать до finally уже после того, как пользователь запустил следующую
                if (installJob == coroutineContext.job) installJob = null
            }
        }
        _events.trySend(AppDetailEvent.InstallStarted)
    }

    /**
     * Эмуляция установки: прогресс 0..100 шагом [PROGRESS_STEP] каждые [PROGRESS_DELAY_MS].
     *
     * [delay] — точка отмены: при `installJob.cancel()` корутина выходит с
     * CancellationException, не доходя до [InstallState.Installed],
     * а состояние уже сброшено в [onInstallClick].
     */
    private suspend fun emulateInstall() {
        for (progress in 0..100 step PROGRESS_STEP) {
            delay(PROGRESS_DELAY_MS)
            _installState.update { InstallState.Installing(progress) }
        }
    }

    companion object {

        /** Ключ аргумента маршрута с id приложения. */
        const val ARG_APP_ID = "appId"

        /** Шаг прогресса установки, %. */
        const val PROGRESS_STEP = 5

        /** Пауза между шагами прогресса, мс. */
        const val PROGRESS_DELAY_MS = 150L
    }
}

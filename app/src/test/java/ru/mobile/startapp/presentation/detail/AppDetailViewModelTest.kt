package ru.mobile.startapp.presentation.detail

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.mobile.startapp.domain.repository.AppRepository
import ru.mobile.startapp.testing.FakeAppRepository

/**
 * ViewModel карточки приложения: поиск приложения по id, установка с прогрессом
 * и отмена установки (ДЗ про корутины).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        appId: String? = "browser",
        repository: FakeAppRepository = FakeAppRepository()
    ): AppDetailViewModel {
        val savedState = SavedStateHandle(
            appId?.let { mapOf(AppDetailViewModel.ARG_APP_ID to it) } ?: emptyMap()
        )
        return AppDetailViewModel(repository, savedState)
    }

    private fun TestScope.subscribe(viewModel: AppDetailViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    private fun TestScope.collectEvents(viewModel: AppDetailViewModel): List<AppDetailEvent> {
        val events = mutableListOf<AppDetailEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }
        return events
    }

    private fun AppDetailViewModel.content(): AppDetailUiState.Content =
        uiState.value as AppDetailUiState.Content

    @Test
    fun uiState_contentForKnownApp() = runTest(dispatcher) {
        val viewModel = viewModel(appId = "browser")
        subscribe(viewModel)
        advanceUntilIdle()

        val content = viewModel.content()

        assertEquals("browser", content.app.id)
        assertEquals(InstallState.NotInstalled, content.installState)
        assertEquals(AppRepository.SIMILAR_APPS_LIMIT, content.similarApps.size)
        assertTrue(content.similarApps.none { it.id == "browser" })
    }

    @Test
    fun uiState_notFoundForUnknownId() = runTest(dispatcher) {
        val viewModel = viewModel(appId = "unknown")
        subscribe(viewModel)
        advanceUntilIdle()

        assertEquals(AppDetailUiState.NotFound, viewModel.uiState.value)
    }

    @Test
    fun uiState_notFoundWithoutAppId() = runTest(dispatcher) {
        val viewModel = viewModel(appId = null)
        subscribe(viewModel)
        advanceUntilIdle()

        assertEquals(AppDetailUiState.NotFound, viewModel.uiState.value)
    }

    @Test
    fun uiState_contentCarriesWishlistFlag() = runTest(dispatcher) {
        val viewModel = viewModel(appId = "browser")
        subscribe(viewModel)
        advanceUntilIdle()

        assertFalse(viewModel.content().isInWishlist)
    }

    @Test
    fun toggleWishlist_updatesStateThroughSubscription() = runTest(dispatcher) {
        val viewModel = viewModel(appId = "browser")
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.toggleWishlist()
        advanceUntilIdle()

        assertTrue("после клика флаг должен приехать из репозитория", viewModel.content().isInWishlist)

        viewModel.toggleWishlist()
        advanceUntilIdle()

        assertFalse(viewModel.content().isInWishlist)
    }

    @Test
    fun uiState_contentCarriesFavoriteFlag() = runTest(dispatcher) {
        val viewModel = viewModel(appId = "browser")
        subscribe(viewModel)
        advanceUntilIdle()

        assertFalse(viewModel.content().isFavorite)
    }

    @Test
    fun toggleFavorite_updatesStateThroughOnEachSubscription() = runTest(dispatcher) {
        val viewModel = viewModel(appId = "browser")
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.toggleFavorite()
        advanceUntilIdle()

        assertTrue(
            "после клика isFavorite должен приехать из БД через observeApp",
            viewModel.content().isFavorite
        )

        viewModel.toggleFavorite()
        advanceUntilIdle()

        assertFalse(viewModel.content().isFavorite)
    }

    @Test
    fun wishlistAndFavorites_areIndependentInState() = runTest(dispatcher) {
        val viewModel = viewModel(appId = "browser")
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.toggleWishlist()
        advanceUntilIdle()
        assertTrue(viewModel.content().isInWishlist)
        assertFalse(viewModel.content().isFavorite)

        viewModel.toggleFavorite()
        advanceUntilIdle()
        assertTrue(viewModel.content().isInWishlist)
        assertTrue(viewModel.content().isFavorite)
    }

    @Test
    fun toggleWishlist_changesOnlyCurrentApp() = runTest(dispatcher) {
        val repository = FakeAppRepository()
        val viewModel = viewModel(appId = "browser", repository = repository)
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.toggleWishlist()
        advanceUntilIdle()

        val mail = repository.apps.first().first { it.id == "mail" }
        assertFalse("чужие приложения не должны попадать в вишлист", mail.isInWishlist)
    }

    @Test
    fun install_runsToCompletion_andEmitsEvents() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()
        val events = collectEvents(viewModel)

        viewModel.onInstallClick()
        advanceUntilIdle()

        assertEquals(InstallState.Installed, viewModel.content().installState)
        assertEquals(
            listOf(AppDetailEvent.InstallStarted, AppDetailEvent.InstallFinished),
            events
        )
    }

    @Test
    fun install_progressesGradually() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.onInstallClick()
        advanceTimeBy(AppDetailViewModel.PROGRESS_DELAY_MS * 5)
        runCurrent()

        val installing = viewModel.content().installState
        assertTrue("ожидали Installing, получили $installing", installing is InstallState.Installing)
        val progress = (installing as InstallState.Installing).progress
        assertTrue("прогресс $progress должен быть больше нуля и меньше 100", progress in 1..99)
    }

    @Test
    fun cancel_returnsToNotInstalled_andEmitsCancelled() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()
        val events = collectEvents(viewModel)

        viewModel.onInstallClick()
        advanceTimeBy(AppDetailViewModel.PROGRESS_DELAY_MS * 2)
        runCurrent()
        assertTrue(viewModel.content().installState is InstallState.Installing)

        viewModel.onInstallClick() // «Отменить»
        // состояние доезжает до uiState через combine — прокручиваем очередь
        advanceUntilIdle()

        assertEquals(InstallState.NotInstalled, viewModel.content().installState)

        advanceUntilIdle() // время идёт дальше, но корутина установки уже отменена
        assertEquals(InstallState.NotInstalled, viewModel.content().installState)
        assertEquals(
            listOf(AppDetailEvent.InstallStarted, AppDetailEvent.InstallCancelled),
            events
        )
    }

    @Test
    fun afterCancel_installCanBeStartedAgain() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.onInstallClick()
        advanceTimeBy(AppDetailViewModel.PROGRESS_DELAY_MS * 2)
        runCurrent()
        viewModel.onInstallClick() // отмена
        advanceUntilIdle()
        assertEquals(InstallState.NotInstalled, viewModel.content().installState)

        viewModel.onInstallClick() // новая установка после отмены
        advanceUntilIdle()

        assertEquals(InstallState.Installed, viewModel.content().installState)
    }

    @Test
    fun installProgress_reachesHundredOnLastStep() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.onInstallClick()
        // 20-я итерация цикла: 20 шагов по PROGRESS_DELAY_MS дают 95%
        advanceTimeBy(AppDetailViewModel.PROGRESS_DELAY_MS * 20)
        runCurrent()

        assertEquals(InstallState.Installing(95), viewModel.content().installState)
    }

    @Test
    fun install_doesNotAffectSimilarApps() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()
        val similarBefore = viewModel.content().similarApps

        viewModel.onInstallClick()
        advanceUntilIdle()

        assertEquals(similarBefore, viewModel.content().similarApps)
        assertEquals("browser", viewModel.content().app.id)
    }

    @Test
    fun install_switchesToInstallingImmediately() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.onInstallClick()
        runCurrent()

        assertEquals(InstallState.Installing(0), viewModel.content().installState)
    }

    @Test
    fun doubleTap_secondTapCancelsInsteadOfStartingSecondInstall() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()
        val events = collectEvents(viewModel)

        viewModel.onInstallClick() // установка
        viewModel.onInstallClick() // второй клик ещё до диспатча корутины — «Отменить»

        advanceUntilIdle()

        assertEquals(InstallState.NotInstalled, viewModel.content().installState)
        assertEquals(
            listOf(
                AppDetailEvent.InstallStarted,
                AppDetailEvent.InstallCancelled
            ),
            events
        )
    }

    /**
     * Регрессия: `finally` отменённой установки не должен обнулять ссылку
     * на уже запущенную следующую — иначе «Отменить» для неё перестаёт работать
     * и отменённая установка «доезжает» до [InstallState.Installed].
     */
    @Test
    fun cancelThenRestart_secondCancelStillCancelsInstall() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.onInstallClick() // установка №1
        advanceTimeBy(AppDetailViewModel.PROGRESS_DELAY_MS)
        runCurrent()

        viewModel.onInstallClick() // отмена №1: её finally ещё в очереди
        viewModel.onInstallClick() // установка №2 запускается сразу же
        runCurrent() // здесь отменённая №1 доезжает до finally

        viewModel.onInstallClick() // отмена №2 — должна отменить установку №2
        advanceUntilIdle()

        assertEquals(InstallState.NotInstalled, viewModel.content().installState)
    }

    @Test
    fun afterCancelledRestart_installCompletesWhenNotCancelled() = runTest(dispatcher) {
        val viewModel = viewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.onInstallClick()
        advanceTimeBy(AppDetailViewModel.PROGRESS_DELAY_MS)
        runCurrent()
        viewModel.onInstallClick() // отмена
        viewModel.onInstallClick() // новая установка
        advanceUntilIdle()

        assertEquals(InstallState.Installed, viewModel.content().installState)
    }

    // === Полноэкранный просмотр снимков (ДЗ-8) ===

    @Test
    fun viewer_opensAtGivenIndexAndRemembersTotal() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.openScreenshotViewer(index = 1, total = 4)

        val state = viewModel.viewerState.value
        assertTrue("просмотр должен быть открыт", state.isOpen)
        assertEquals(1, state.currentIndex)
        assertEquals(4, state.totalCount)
    }

    @Test
    fun viewer_openWithZeroTotalDoesNotOpen() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.openScreenshotViewer(index = 0, total = 0)

        assertFalse("при отсутствии снимков просмотр не открывается", viewModel.viewerState.value.isOpen)
    }

    @Test
    fun viewer_openClampsIndexToBounds() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.openScreenshotViewer(index = 99, total = 3)

        assertEquals("индекс не должен выходить за последний снимок", 2, viewModel.viewerState.value.currentIndex)
    }

    @Test
    fun viewer_nextIncrementsUntilLast() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.openScreenshotViewer(index = 0, total = 3)

        viewModel.nextScreenshot()
        assertEquals(1, viewModel.viewerState.value.currentIndex)

        viewModel.nextScreenshot()
        assertEquals(2, viewModel.viewerState.value.currentIndex)

        viewModel.nextScreenshot() // на последнем снимке — за границу не выходим
        assertEquals(2, viewModel.viewerState.value.currentIndex)
    }

    @Test
    fun viewer_previousDecrementsUntilFirst() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.openScreenshotViewer(index = 2, total = 3)

        viewModel.previousScreenshot()
        assertEquals(1, viewModel.viewerState.value.currentIndex)

        viewModel.previousScreenshot()
        assertEquals(0, viewModel.viewerState.value.currentIndex)

        viewModel.previousScreenshot() // на первом снимке — ниже нуля не уходим
        assertEquals(0, viewModel.viewerState.value.currentIndex)
    }

    @Test
    fun viewer_closeResetsState() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.openScreenshotViewer(index = 1, total = 4)

        viewModel.closeScreenshotViewer()

        val state = viewModel.viewerState.value
        assertFalse(state.isOpen)
        assertEquals(0, state.currentIndex)
        assertEquals(0, state.totalCount)
    }

    @Test
    fun viewer_nextPreviousDoNothingWhenClosed() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.nextScreenshot()
        viewModel.previousScreenshot()

        val state = viewModel.viewerState.value
        assertFalse(state.isOpen)
        assertEquals(0, state.currentIndex)
    }
}

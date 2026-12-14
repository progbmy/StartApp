package ru.mobile.startapp.presentation.detail

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.mobile.startapp.R
import ru.mobile.startapp.domain.App
import ru.mobile.startapp.presentation.AppScreenshot
import ru.mobile.startapp.presentation.components.LoadingState
import ru.mobile.startapp.presentation.components.MessageState
import ru.mobile.startapp.presentation.icon
import ru.mobile.startapp.ui.theme.StartAppTheme

/**
 * Карточка приложения: состояние приходит снаружи, экран stateless.
 *
 * Снимки и состояние их просмотра передаются параметрами: лента миниатюр рисуется
 * в [DetailContent], а полноэкранный [ScreenshotViewerDialog] — оверлей поверх
 * карточки (не отдельный маршрут навигации).
 */
@Composable
fun AppDetailScreen(
    uiState: AppDetailUiState,
    snackbarHostState: SnackbarHostState,
    onInstallClick: () -> Unit,
    onSimilarAppClick: (App) -> Unit,
    onWishlistClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onBack: () -> Unit,
    screenshots: List<AppScreenshot> = emptyList(),
    viewerState: ScreenshotViewerState = ScreenshotViewerState(),
    onScreenshotClick: (Int) -> Unit = {},
    onViewerNext: () -> Unit = {},
    onViewerPrevious: () -> Unit = {},
    onViewerClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val content = uiState as? AppDetailUiState.Content

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailToolBar(
                title = content?.app?.name.orEmpty(),
                isInWishlist = content?.isInWishlist == true,
                showWishlist = content != null,
                onWishlistClick = onWishlistClick,
                onBack = onBack
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        when (uiState) {
            AppDetailUiState.Loading ->
                LoadingState(modifier = Modifier.padding(innerPadding))

            AppDetailUiState.NotFound -> MessageState(
                text = stringResource(R.string.app_details_not_found),
                modifier = Modifier.padding(innerPadding)
            )

            is AppDetailUiState.Content -> DetailContent(
                app = uiState.app,
                similarApps = uiState.similarApps,
                installState = uiState.installState,
                isFavorite = uiState.isFavorite,
                onInstallClick = onInstallClick,
                onSimilarAppClick = onSimilarAppClick,
                onFavoriteClick = onFavoriteClick,
                screenshots = screenshots,
                onScreenshotClick = onScreenshotClick,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    // Полноэкранный просмотр снимков: оверлей поверх карточки, открывается тапом
    // по миниатюре. Закрытие — кнопка «Закрыть» или системный «Назад» (Dialog).
    if (viewerState.isOpen && screenshots.isNotEmpty()) {
        ScreenshotViewerDialog(
            screenshot = screenshots.getOrNull(viewerState.currentIndex),
            index = viewerState.currentIndex,
            total = viewerState.totalCount,
            onClose = onViewerClose,
            onPrevious = onViewerPrevious,
            onNext = onViewerNext
        )
    }
}

/**
 * Тулбар карточки: кнопка «назад», название приложения и иконка вишлиста.
 *
 * Иконка закрашенная, когда приложение уже в вишлисте, и контурная — когда нет.
 * Состояние приходит из ViewModel, поэтому после клика оно меняется само,
 * как только Room пришлёт обновлённую строку.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailToolBar(
    title: String,
    isInWishlist: Boolean,
    showWishlist: Boolean,
    onWishlistClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        modifier = modifier,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back)
                )
            }
        },
        actions = {
            if (showWishlist) {
                IconButton(onClick = onWishlistClick) {
                    Icon(
                        imageVector = if (isInWishlist) {
                            Icons.Default.Star
                        } else {
                            Icons.Default.StarBorder
                        },
                        contentDescription = stringResource(
                            if (isInWishlist) R.string.wishlist_remove else R.string.wishlist_add
                        )
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

/**
 * Содержимое карточки: иконка, название, описание, снимки, кнопка установки,
 * сведения о приложении и блок «Вам может понравиться».
 *
 * Лента снимков показывается, только если они есть ([screenshots] непустой);
 * тап по миниатюре зовёт [onScreenshotClick] с индексом снимка.
 */
@Composable
private fun DetailContent(
    app: App,
    similarApps: List<App>,
    installState: InstallState,
    isFavorite: Boolean,
    onInstallClick: () -> Unit,
    onSimilarAppClick: (App) -> Unit,
    onFavoriteClick: () -> Unit,
    screenshots: List<AppScreenshot> = emptyList(),
    onScreenshotClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    // при переходе между похожими приложениями карточка открывается с начала
    LaunchedEffect(app.id) { scrollState.scrollTo(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(
                imageVector = app.icon(),
                contentDescription = app.name,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .padding(24.dp)
                    .size(64.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = app.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = app.category,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = app.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (screenshots.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))

            ScreenshotsRow(
                screenshots = screenshots,
                onScreenshotClick = onScreenshotClick
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        InstallButton(
            installState = installState,
            onInstallClick = onInstallClick
        )

        Spacer(modifier = Modifier.height(12.dp))

        FavoriteButton(
            isFavorite = isFavorite,
            onFavoriteClick = onFavoriteClick
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.app_details_about),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = app.fullDescription,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                InfoRow(stringResource(R.string.app_details_developer), app.developer)
                InfoRow(stringResource(R.string.app_details_version), app.version)
                InfoRow(stringResource(R.string.app_details_size), app.size)
                InfoRow(stringResource(R.string.app_details_category), app.category)
            }
        }

        if (similarApps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))

            SimilarAppsRow(
                apps = similarApps,
                onAppClick = onSimilarAppClick
            )
        }
    }
}

/**
 * Лента миниатюр снимков приложения в карточке.
 *
 * Показывается, только если снимки есть. Тап по миниатюре открывает этот снимок
 * на весь экран — колбэк [onScreenshotClick] получает индекс снимка.
 */
@Composable
private fun ScreenshotsRow(
    screenshots: List<AppScreenshot>,
    onScreenshotClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.app_details_screenshots),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(screenshots) { index, screenshot ->
                ScreenshotThumbnail(
                    screenshot = screenshot,
                    index = index,
                    onClick = { onScreenshotClick(index) }
                )
            }
        }
    }
}

/**
 * Миниатюра одного снимка: тап открывает полноэкранный просмотр.
 *
 * Если ресурс снимка отсутствует, показывается заглушка с иконкой «битое
 * изображение» — сам снимок при этом остаётся доступным для открытия (в
 * просмотре покажется ошибка загрузки с возможностью закрыть).
 */
@Composable
private fun ScreenshotThumbnail(
    screenshot: AppScreenshot,
    index: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .width(96.dp)
            .height(160.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        val imageRes = screenshot.imageRes
        if (imageRes != null) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = stringResource(
                    R.string.app_details_screenshot_thumbnail,
                    index + 1
                ),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.BrokenImage,
                    contentDescription = stringResource(
                        R.string.app_details_screenshot_thumbnail,
                        index + 1
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

/**
 * Кнопка установки: «Установить» → «Отменить» во время установки.
 *
 * Пока идёт эмуляция ([InstallState.Installing]), вместо «Установить» показывается
 * «Отменить» и полоса прогресса; по завершении — «Установлено».
 */
@Composable
private fun InstallButton(
    installState: InstallState,
    onInstallClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        when (installState) {
            InstallState.NotInstalled -> Button(
                onClick = onInstallClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.app_details_download))
            }

            is InstallState.Installing -> {
                Button(
                    onClick = onInstallClick,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.app_details_install_cancel))
                }

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { installState.progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(R.string.app_details_install_progress, installState.progress),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            InstallState.Installed -> Button(
                onClick = onInstallClick,
                enabled = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.app_details_installed))
            }
        }
    }
}

/**
 * Кнопка «Понравившиеся»: добавление приложения в список понравившихся.
 *
 * Подпись и иконка зависят от [isFavorite]; клик только сообщает ViewModel,
 * что пользователь нажал, — запись в БД и обновление состояния происходят там.
 */
@Composable
private fun FavoriteButton(
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onFavoriteClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (isFavorite) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            }
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(
                if (isFavorite) R.string.favorite_remove else R.string.favorite_add
            )
        )
    }
}

/**
 * Блок «Вам может понравиться»: горизонтальный список похожих приложений.
 */
@Composable
private fun SimilarAppsRow(
    apps: List<App>,
    onAppClick: (App) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.app_details_similar),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items = apps) { app ->
                SimilarAppCard(
                    app = app,
                    onClick = { onAppClick(app) }
                )
            }
        }
    }
}

/**
 * Компактная карточка похожего приложения в горизонтальном списке.
 */
@Composable
private fun SimilarAppCard(app: App, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.width(140.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = app.icon(),
                    contentDescription = app.name,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = app.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = app.category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Строка сведений: подпись слева, значение справа.
 */
@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AppDetailContentPreview() {
    StartAppTheme {
        AppDetailScreen(
            uiState = AppDetailUiState.Content(
                app = demoAppsPreview[0],
                similarApps = demoAppsPreview.drop(1).take(4)
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onInstallClick = {},
            onSimilarAppClick = {},
            onWishlistClick = {},
            onFavoriteClick = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true, name = "Карточка: в вишлисте")
@Composable
private fun AppDetailWishlistPreview() {
    StartAppTheme {
        AppDetailScreen(
            uiState = AppDetailUiState.Content(
                app = demoAppsPreview[0].copy(isInWishlist = true),
                similarApps = emptyList(),
                isInWishlist = true
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onInstallClick = {},
            onSimilarAppClick = {},
            onWishlistClick = {},
            onFavoriteClick = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true, name = "Карточка: в понравившихся")
@Composable
private fun AppDetailFavoritePreview() {
    StartAppTheme {
        AppDetailScreen(
            uiState = AppDetailUiState.Content(
                app = demoAppsPreview[0].copy(isFavorite = true),
                similarApps = emptyList(),
                isFavorite = true
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onInstallClick = {},
            onSimilarAppClick = {},
            onWishlistClick = {},
            onFavoriteClick = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true, name = "Карточка: не найдено")
@Composable
private fun AppDetailNotFoundPreview() {
    StartAppTheme {
        AppDetailScreen(
            uiState = AppDetailUiState.NotFound,
            snackbarHostState = remember { SnackbarHostState() },
            onInstallClick = {},
            onSimilarAppClick = {},
            onWishlistClick = {},
            onFavoriteClick = {},
            onBack = {}
        )
    }
}

/** Демо-данные для превью: доменные модели. */
private val demoAppsPreview = listOf(
    ru.mobile.startapp.domain.App(
        id = "browser", name = "Браузер",
        description = "Быстрый поиск в интернете и просмотр сайтов",
        category = "Интернет",
        developer = "StartApp Studio",
        version = "2.4.1",
        size = "38 МБ",
        fullDescription = "Браузер с поиском в один тап, вкладками, режимом " +
            "инкогнито и блокировкой всплывающих окон."
    ),
    ru.mobile.startapp.domain.App(
        id = "mail", name = "Почта",
        description = "Просмотр писем, уведомления о новых сообщениях",
        category = "Связь",
        developer = "StartApp Studio",
        version = "1.9.0",
        size = "24 МБ",
        fullDescription = "Почтовый клиент с поддержкой нескольких ящиков, " +
            "поиском по письмам и уведомлениями о новой почте."
    ),
    ru.mobile.startapp.domain.App(
        id = "gallery", name = "Галерея",
        description = "Все фото и видео на устройстве в одном месте",
        category = "Медиа",
        developer = "StartApp Studio",
        version = "3.0.2",
        size = "52 МБ",
        fullDescription = "Собирает фото и видео по альбомам, умеет искать " +
            "по датам и местам съёмки, поддерживает обрезку и поворот."
    ),
    ru.mobile.startapp.domain.App(
        id = "music", name = "Музыка",
        description = "Плеер, плейлисты и любимые исполнители",
        category = "Медиа",
        developer = "StartApp Studio",
        version = "2.2.7",
        size = "31 МБ",
        fullDescription = "Плеер для локальной музыки: плейлисты, очередь " +
            "воспроизведения и эквалайзер."
    ),
    ru.mobile.startapp.domain.App(
        id = "navigator", name = "Навигатор",
        description = "Маршруты, пробки и поиск адресов",
        category = "Путешествия",
        developer = "StartApp Maps",
        version = "5.1.3",
        size = "76 МБ",
        fullDescription = "Прокладывает маршруты с учётом пробок, ведёт " +
            "голосовые подсказки и предупреждает о камерах."
    )
)

package ru.mobile.startapp.presentation

import androidx.annotation.DrawableRes
import ru.mobile.startapp.R
import ru.mobile.startapp.domain.App

/**
 * Снимок экрана приложения для полноэкранного просмотра.
 *
 * [imageRes] может отсутствовать (`null`): тогда просмотр этого снимка считается
 * ошибкой загрузки — экран покажет сообщение, но оставит возможность закрыть
 * просмотр (требование спеки [specs/screenshot-viewer.md]).
 */
data class AppScreenshot(
    val key: String,
    @DrawableRes val imageRes: Int?
)

/**
 * Снимки приложения для галереи в карточке.
 *
 * Каталог с сервера снимки не отдаёт, поэтому набор снимков подбирается слоем
 * представления по id приложения — тот же приём, что и для иконки ([App.icon]).
 * Домен и БД при этом не меняются. Приложения, которых нет в списке,
 * снимками не снабжены (лента миниатюр на их карточке не показывается).
 */
fun App.screenshots(): List<AppScreenshot> = when (id) {
    "browser" -> listOf(
        AppScreenshot("browser_1", R.drawable.screenshot_browser_1),
        AppScreenshot("browser_2", R.drawable.screenshot_browser_2),
        AppScreenshot("browser_3", R.drawable.screenshot_browser_3)
    )

    "gallery" -> listOf(
        AppScreenshot("gallery_1", R.drawable.screenshot_gallery_1),
        AppScreenshot("gallery_2", R.drawable.screenshot_gallery_2),
        AppScreenshot("gallery_3", R.drawable.screenshot_gallery_3),
        AppScreenshot("gallery_4", R.drawable.screenshot_gallery_4)
    )

    "music" -> listOf(
        AppScreenshot("music_1", R.drawable.screenshot_music_1)
    )

    "mail" -> listOf(
        AppScreenshot("mail_1", R.drawable.screenshot_mail_1),
        AppScreenshot("mail_2", R.drawable.screenshot_mail_2)
    )

    "maps" -> listOf(
        AppScreenshot("maps_1", R.drawable.screenshot_maps_1),
        AppScreenshot("maps_2", R.drawable.screenshot_maps_2)
    )

    "shop" -> listOf(
        AppScreenshot("shop_1", R.drawable.screenshot_shop_1)
    )

    // navigator, wallet и прочие — без снимков
    else -> emptyList()
}

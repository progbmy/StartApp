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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.mobile.startapp.R
import ru.mobile.startapp.presentation.AppScreenshot

/**
 * Полноэкранный просмотр одного снимка приложения.
 *
 * Реализован как [Dialog] на весь экран ([DialogProperties.usePlatformDefaultWidth] = false):
 * системная команда «Назад» закрывает диалог через [onDismissRequest], то есть
 * возвращает к карточке. Листание — только кнопками [onPrevious]/[onNext];
 * свайпы, увеличение и перетаскивание намеренно не реализуются (см. спеку).
 *
 * Снимок показывается целиком с сохранением пропорций ([ContentScale.Fit]).
 * Если ресурс снимка отсутствует ([AppScreenshot.imageRes] == null), показывается
 * сообщение об ошибке загрузки; кнопка «Закрыть» при этом остаётся доступной.
 *
 * @param screenshot снимок для текущего индекса или null (нет снимка/битый ключ).
 * @param index индекс текущего снимка (0-based), нужен для счётчика и границ кнопок.
 * @param total общее число снимков.
 */
@Composable
fun ScreenshotViewerDialog(
    screenshot: AppScreenshot?,
    index: Int,
    total: Int,
    onClose: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp)
            ) {
                // Верхняя панель: счётчик «N из M» и кнопка «Закрыть».
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.screenshot_viewer_counter,
                            index + 1,
                            total
                        ),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Button(onClick = onClose) {
                        Text(text = stringResource(R.string.screenshot_viewer_close))
                    }
                }

                // Снимок целиком с сохранением пропорций либо сообщение об ошибке.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val imageRes = screenshot?.imageRes
                    if (imageRes != null) {
                        Image(
                            painter = painterResource(imageRes),
                            contentDescription = stringResource(
                                R.string.screenshot_viewer_content_desc,
                                index + 1
                            ),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.BrokenImage,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.screenshot_viewer_error),
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Нижняя панель: «Предыдущий» / «Следующий» с отключением на краях.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPrevious,
                        enabled = index > 0
                    ) {
                        Text(text = stringResource(R.string.screenshot_viewer_previous))
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = onNext,
                        enabled = index < total - 1
                    ) {
                        Text(text = stringResource(R.string.screenshot_viewer_next))
                    }
                }
            }
        }
    }
}

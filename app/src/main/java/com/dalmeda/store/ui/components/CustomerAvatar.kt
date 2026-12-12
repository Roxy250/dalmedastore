
package com.dalmeda.store.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dalmeda.store.DAlmedaApp
import com.dalmeda.store.R
import java.io.File

// Muted background/foreground pairs; a customer always gets the same one.
private val AvatarPalette = listOf(
    Color(0xFFD7ECE5) to Color(0xFF0F5C4D),
    Color(0xFFFFE7B8) to Color(0xFF6B4A00),
    Color(0xFFDCE4F7) to Color(0xFF2B4A80),
    Color(0xFFF4DDE8) to Color(0xFF7A2E55),
    Color(0xFFE3E9D2) to Color(0xFF465B12),
    Color(0xFFEADFF6) to Color(0xFF5A3A86),
)

/** Round customer photo, or coloured initials when there is no photo. */
@Composable
fun CustomerAvatar(
    initials: String,
    photoFile: File?,
    size: Dp,
    modifier: Modifier = Modifier,
    colorKey: String = initials,
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }

    var photo by remember(photoFile, sizePx) {
        mutableStateOf<ImageBitmap?>(null)
    }

    LaunchedEffect(photoFile, sizePx) {
        photo = null

        val file = photoFile
        if (file != null) {
            photo = (context.applicationContext as? DAlmedaApp)
                ?.container
                ?.photoStore
                ?.loadThumbnail(file, sizePx)
        }
    }

    val (bg, fg) = AvatarPalette[
        (colorKey.hashCode() and Int.MAX_VALUE) % AvatarPalette.size
    ]

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = photo

        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.cd_customer_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initials,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.38f).sp,
            )
        }
    }
}

/** Default list avatar size. */
val ListAvatarSize = 44.dp

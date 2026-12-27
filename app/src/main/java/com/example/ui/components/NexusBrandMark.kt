package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R

/**
 * Reusable NexusPOS brand logo mark loaded asynchronously via Coil 2
 * with a preview-safe painter guard for design inspection.
 */
@Composable
fun NexusBrandMark(
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = (size.value * 0.28f).dp,
    border: BorderStroke? = null,
    shadowElevation: Dp = 0.dp,
    contentDescription: String? = stringResource(R.string.app_name)
) {
    val shape = RoundedCornerShape(cornerRadius)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_nexuspos_logo)
    } else {
        null
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = border,
        shadowElevation = shadowElevation,
        modifier = modifier.size(size)
    ) {
        AsyncImage(
            model = R.drawable.img_nexuspos_logo,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
        )
    }
}

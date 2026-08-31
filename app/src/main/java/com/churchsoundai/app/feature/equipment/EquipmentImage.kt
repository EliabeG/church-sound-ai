package com.churchsoundai.app.feature.equipment

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.churchsoundai.app.EquipmentPhoto
import com.churchsoundai.app.domain.model.EquipmentType
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_IMAGE_EDGE = 2_048
private const val MAX_SOURCE_DIMENSION = 32_768
private const val MAX_IMAGE_BYTES = 20L * 1_024L * 1_024L

private sealed interface EquipmentImageState {
    data object Loading : EquipmentImageState
    data object Fallback : EquipmentImageState
    data class Custom(val bitmap: ImageBitmap) : EquipmentImageState
}

/** Renders a durable user-selected content URI, or an explicitly generic category illustration. */
@Composable
internal fun EquipmentImage(
    type: EquipmentType,
    imageUri: String?,
    equipmentName: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by produceState<EquipmentImageState>(
        initialValue = if (imageUri.isNullOrBlank()) EquipmentImageState.Fallback else EquipmentImageState.Loading,
        key1 = imageUri,
        key2 = type,
    ) {
        value = if (imageUri.isNullOrBlank()) {
            EquipmentImageState.Fallback
        } else {
            decodePersistedImage(context, imageUri)?.let { EquipmentImageState.Custom(it) }
                ?: EquipmentImageState.Fallback
        }
    }

    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        when (val current = state) {
            is EquipmentImageState.Custom -> Image(
                bitmap = current.bitmap,
                contentDescription = "Imagem personalizada de $equipmentName",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
            EquipmentImageState.Fallback,
            EquipmentImageState.Loading,
            -> Box(
                Modifier.fillMaxSize().clearAndSetSemantics {
                    contentDescription = "Ilustração genérica da categoria ${type.displayName} para $equipmentName"
                },
                contentAlignment = Alignment.Center,
            ) {
                EquipmentPhoto(type, Modifier.fillMaxSize())
            }
        }
    }
}

private suspend fun decodePersistedImage(context: Context, uriText: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        if (uriText.length > 2_048) return@runCatching null
        val uri = Uri.parse(uriText)
        if (!uri.scheme.equals("content", ignoreCase = true)) return@runCatching null
        val mimeType = context.contentResolver.getType(uri)
        if (mimeType != null && !mimeType.startsWith("image/", ignoreCase = true)) return@runCatching null
        // The provider is opened exactly once and copied into an immutable, strictly bounded
        // source. This also protects against unknown lengths and providers that mutate per open.
        val bytes = context.contentResolver.openInputStream(uri)?.use(::readBoundedImageBytes)
            ?: return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        if (bounds.outWidth > MAX_SOURCE_DIMENSION || bounds.outHeight > MAX_SOURCE_DIMENSION) return@runCatching null

        var sample = 1
        while (bounds.outWidth / sample > MAX_IMAGE_EDGE || bounds.outHeight / sample > MAX_IMAGE_EDGE) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }.getOrNull()
}

internal fun readBoundedImageBytes(input: InputStream): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        if (total > MAX_IMAGE_BYTES) return null
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

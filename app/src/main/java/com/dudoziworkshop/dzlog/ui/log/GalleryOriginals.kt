package com.dudoziworkshop.dzlog.ui.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.dudoziworkshop.dzlog.data.mediastore.loadGalleryOriginals
import com.dudoziworkshop.dzlog.domain.model.MediaImageItem
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialReadOnly
import com.dudoziworkshop.dzlog.feature.log.policy.GalleryPhotoMovePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class GalleryOriginals(
    val photos: List<MediaImageItem> = emptyList(),
    val checking: Boolean = false,
    val failed: Boolean = false,
)

@Composable
internal fun rememberGalleryOriginals(
    selected: List<MediaImageItem>,
    snapshot: List<MediaImageItem>,
    enabled: Boolean = true,
): GalleryOriginals {
    if (!enabled || selected.isEmpty() || snapshot.isEmpty()) return GalleryOriginals()
    // Tutorial fixtures have synthetic URIs and no persistent records.
    if (LocalTutorialReadOnly.current) return remember(selected, snapshot) {
        GalleryOriginals(GalleryPhotoMovePolicy.tutorialOriginals(selected, snapshot))
    }
    val context = LocalContext.current.applicationContext
    var state by remember(context, selected, snapshot) { mutableStateOf(GalleryOriginals(checking = true)) }
    LaunchedEffect(context, selected, snapshot) {
        state = try {
            GalleryOriginals(withContext(Dispatchers.IO) { loadGalleryOriginals(context, selected, snapshot) })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            GalleryOriginals(failed = true)
        }
    }
    return state
}

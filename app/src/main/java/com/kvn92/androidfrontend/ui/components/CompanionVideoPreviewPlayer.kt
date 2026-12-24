package com.kvn92.androidfrontend.ui.components

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Lightweight muted looping hover video preview player for the Companion Desk Collector Card.
 * Uses MediaPlayer with zero volume (without requesting audio focus) so clips never duck or
 * interrupt ambient BGM or external audio.
 */
@Composable
fun CompanionVideoPreviewPlayer(
    videoUri: String,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
    onError: () -> Unit = {}
) {
    val context = LocalContext.current
    var activePlayer by remember(videoUri) { mutableStateOf<MediaPlayer?>(null) }
    var activeSurface by remember(videoUri) { mutableStateOf<Surface?>(null) }

    fun releasePlayback() {
        runCatching {
            activePlayer?.stop()
        }
        runCatching {
            activePlayer?.release()
        }
        runCatching {
            activeSurface?.release()
        }
        activePlayer = null
        activeSurface = null
    }

    DisposableEffect(videoUri) {
        onDispose { releasePlayback() }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        startPlayback(surfaceTexture)
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) = Unit

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        releasePlayback()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit

                    private fun startPlayback(texture: SurfaceTexture) {
                        runCatching {
                            releasePlayback()
                            val surface = Surface(texture)
                            activeSurface = surface
                            val mp = MediaPlayer().apply {
                                setSurface(surface)
                                setDataSource(context, Uri.parse(videoUri))
                                isLooping = true
                                setVolume(0f, 0f)
                                setOnPreparedListener { player ->
                                    runCatching {
                                        player.setVolume(0f, 0f)
                                        player.start()
                                        onReady()
                                    }.onFailure {
                                        onError()
                                    }
                                }
                                setOnErrorListener { _, _, _ ->
                                    onError()
                                    true
                                }
                                prepareAsync()
                            }
                            activePlayer = mp
                        }.onFailure {
                            releasePlayback()
                            onError()
                        }
                    }
                }
            }
        }
    )
}

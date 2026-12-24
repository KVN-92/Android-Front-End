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
 * Lightweight muted looping video preview player for the Home Hero Stage.
 * Automatically releases its `MediaPlayer` when detached or when `videoUri` changes.
 */
@Composable
fun HeroVideoSnapPlayer(
    videoUri: String,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
    onError: () -> Unit = {}
) {
    val context = LocalContext.current
    var activePlayer by remember(videoUri) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(videoUri) {
        onDispose {
            runCatching {
                activePlayer?.stop()
                activePlayer?.release()
            }
            activePlayer = null
        }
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
                        runCatching {
                            activePlayer?.stop()
                            activePlayer?.release()
                        }
                        activePlayer = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit

                    private fun startPlayback(texture: SurfaceTexture) {
                        runCatching {
                            activePlayer?.release()
                            val mp = MediaPlayer().apply {
                                setSurface(Surface(texture))
                                setDataSource(context, Uri.parse(videoUri))
                                isLooping = true
                                setVolume(0f, 0f)
                                setOnPreparedListener { player ->
                                    runCatching {
                                        player.setVolume(0f, 0f)
                                        player.start()
                                        onReady()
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
                            onError()
                        }
                    }
                }
            }
        }
    )
}

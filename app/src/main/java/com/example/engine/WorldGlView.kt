package com.example.engine

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@Composable
fun WorldGlView(
    simulation: GameSimulation,
    onHudUpdate: (HudSnapshot) -> Unit,
    onNetworkSyncTick: () -> Unit,
    dragMovesPlacement: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glView = remember(simulation) {
        var lastX = 0f
        var lastY = 0f
        object : GLSurfaceView(context) {
            var movePlacementOnDrag: Boolean = dragMovesPlacement

            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = event.x
                        lastY = event.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.x - lastX
                        val dy = event.y - lastY
                        lastX = event.x
                        lastY = event.y
                        if (simulation.placementPreview != null && movePlacementOnDrag) {
                            val sens = 0.035f
                            simulation.nudgePlacementWorld(dx * sens, -dy * sens)
                        } else {
                            simulation.camYawOffsetDeg = (simulation.camYawOffsetDeg - dx * 0.25f) % 360f
                            simulation.camPitchDeg = (simulation.camPitchDeg + dy * 0.18f).coerceIn(12f, 54f)
                        }
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            setEGLContextClientVersion(2)
            val renderer = ImagineWorldRenderer(
                simulation = simulation,
                onHudUpdate = onHudUpdate,
            ).also { it.onNetworkSyncTick = onNetworkSyncTick }
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        update = { view ->
            view.movePlacementOnDrag = dragMovesPlacement
        },
        modifier = modifier,
    )
}

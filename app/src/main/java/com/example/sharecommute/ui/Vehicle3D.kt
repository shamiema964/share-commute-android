package com.example.sharecommute.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.sceneview.Scene
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes

// Transparent 3D view of a .glb from app/src/main/assets/models. Spins by itself; drag to turn it by hand.
@Composable
fun Vehicle3D(file: String, modifier: Modifier = Modifier, scale: Float = 1.5f) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val camera = rememberCameraNode(engine) { position = Position(z = 12.6f, y = 1.4f); focalLength = 80.0 }
    val modelNode = remember(modelLoader) {
        ModelNode(modelInstance = modelLoader.createModelInstance("models/" + file), scaleToUnits = scale, centerOrigin = Position(0f, 0f, 0f))
    }
    val nodes = rememberNodes { add(modelNode) }
    Scene(
        modifier = modifier,
        engine = engine,
        modelLoader = modelLoader,
        cameraNode = camera,
        cameraManipulator = rememberCameraManipulator(orbitHomePosition = Position(0f, 1.4f, 12.6f), targetPosition = Position(0f, 0f, 0f)),
        childNodes = nodes,
        isOpaque = false,
        onFrame = { frameTimeNanos ->
            val deg = (frameTimeNanos / 1_000_000_000.0 * 28.0 % 360.0).toFloat()
            modelNode.rotation = Rotation(y = deg)
        },
    )
}
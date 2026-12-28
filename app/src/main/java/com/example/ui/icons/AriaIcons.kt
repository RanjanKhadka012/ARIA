package com.example.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

private inline fun ariaVectorIcon(
    name: String,
    autoMirror: Boolean = false,
    crossinline block: ImageVector.Builder.() -> Unit
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror
).apply(block).build()

private inline fun ImageVector.Builder.solidPath(block: PathBuilder.() -> Unit) {
    addPath(
        pathData = PathBuilder().apply(block).nodes,
        fill = SolidColor(Color.Black)
    )
}

private var _autoMirroredFilledChat: ImageVector? = null
val Icons.AutoMirrored.Filled.Chat: ImageVector
    get() = _autoMirroredFilledChat ?: ariaVectorIcon("AutoMirrored.Filled.Chat", autoMirror = true) {
        solidPath {
            moveTo(20.0f, 2.0f)
            lineTo(4.0f, 2.0f)
            curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
            lineTo(2.0f, 22.0f)
            lineToRelative(4.0f, -4.0f)
            horizontalLineToRelative(14.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(22.0f, 4.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(6.0f, 9.0f)
            horizontalLineToRelative(12.0f)
            verticalLineToRelative(2.0f)
            lineTo(6.0f, 11.0f)
            lineTo(6.0f, 9.0f)
            close()
            moveTo(14.0f, 14.0f)
            lineTo(6.0f, 14.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(8.0f)
            verticalLineToRelative(2.0f)
            close()
            moveTo(18.0f, 8.0f)
            lineTo(6.0f, 8.0f)
            lineTo(6.0f, 6.0f)
            horizontalLineToRelative(12.0f)
            verticalLineToRelative(2.0f)
            close()
        }
    }.also { _autoMirroredFilledChat = it }

private var _autoMirroredOutlinedChat: ImageVector? = null
val Icons.AutoMirrored.Outlined.Chat: ImageVector
    get() = _autoMirroredOutlinedChat ?: ariaVectorIcon("AutoMirrored.Outlined.Chat", autoMirror = true) {
        solidPath {
            moveTo(4.0f, 4.0f)
            horizontalLineToRelative(16.0f)
            verticalLineToRelative(12.0f)
            lineTo(5.17f, 16.0f)
            lineTo(4.0f, 17.17f)
            lineTo(4.0f, 4.0f)
            moveToRelative(0.0f, -2.0f)
            curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
            lineTo(2.0f, 22.0f)
            lineToRelative(4.0f, -4.0f)
            horizontalLineToRelative(14.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(22.0f, 4.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            lineTo(4.0f, 2.0f)
            close()
            moveTo(6.0f, 12.0f)
            horizontalLineToRelative(8.0f)
            verticalLineToRelative(2.0f)
            lineTo(6.0f, 14.0f)
            verticalLineToRelative(-2.0f)
            close()
            moveTo(6.0f, 9.0f)
            horizontalLineToRelative(12.0f)
            verticalLineToRelative(2.0f)
            lineTo(6.0f, 11.0f)
            lineTo(6.0f, 9.0f)
            close()
            moveTo(6.0f, 6.0f)
            horizontalLineToRelative(12.0f)
            verticalLineToRelative(2.0f)
            lineTo(6.0f, 8.0f)
            lineTo(6.0f, 6.0f)
            close()
        }
    }.also { _autoMirroredOutlinedChat = it }

private var _autoMirroredFilledOpenInNew: ImageVector? = null
val Icons.AutoMirrored.Filled.OpenInNew: ImageVector
    get() = _autoMirroredFilledOpenInNew ?: ariaVectorIcon("AutoMirrored.Filled.OpenInNew", autoMirror = true) {
        solidPath {
            moveTo(19.0f, 19.0f)
            horizontalLineTo(5.0f)
            verticalLineTo(5.0f)
            horizontalLineToRelative(7.0f)
            verticalLineTo(3.0f)
            horizontalLineTo(5.0f)
            curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(14.0f)
            curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(14.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            verticalLineToRelative(-7.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(7.0f)
            close()
            moveTo(14.0f, 3.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(3.59f)
            lineToRelative(-9.83f, 9.83f)
            lineToRelative(1.41f, 1.41f)
            lineTo(19.0f, 6.41f)
            verticalLineTo(10.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(3.0f)
            horizontalLineToRelative(-7.0f)
            close()
        }
    }.also { _autoMirroredFilledOpenInNew = it }

private var _autoMirroredFilledPlaylistPlay: ImageVector? = null
val Icons.AutoMirrored.Filled.PlaylistPlay: ImageVector
    get() = _autoMirroredFilledPlaylistPlay ?: ariaVectorIcon("AutoMirrored.Filled.PlaylistPlay", autoMirror = true) {
        solidPath {
            moveTo(3.0f, 10.0f)
            horizontalLineToRelative(11.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(-11.0f)
            close()
        }
        solidPath {
            moveTo(3.0f, 6.0f)
            horizontalLineToRelative(11.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(-11.0f)
            close()
        }
        solidPath {
            moveTo(3.0f, 14.0f)
            horizontalLineToRelative(7.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(-7.0f)
            close()
        }
        solidPath {
            moveTo(16.0f, 13.0f)
            lineToRelative(0.0f, 8.0f)
            lineToRelative(6.0f, -4.0f)
            close()
        }
    }.also { _autoMirroredFilledPlaylistPlay = it }

private var _autoMirroredFilledUndo: ImageVector? = null
val Icons.AutoMirrored.Filled.Undo: ImageVector
    get() = _autoMirroredFilledUndo ?: ariaVectorIcon("AutoMirrored.Filled.Undo", autoMirror = true) {
        solidPath {
            moveTo(12.5f, 8.0f)
            curveToRelative(-2.65f, 0.0f, -5.05f, 0.99f, -6.9f, 2.6f)
            lineTo(2.0f, 7.0f)
            verticalLineToRelative(9.0f)
            horizontalLineToRelative(9.0f)
            lineToRelative(-3.62f, -3.62f)
            curveToRelative(1.39f, -1.16f, 3.16f, -1.88f, 5.12f, -1.88f)
            curveToRelative(3.54f, 0.0f, 6.55f, 2.31f, 7.6f, 5.5f)
            lineToRelative(2.37f, -0.78f)
            curveTo(21.08f, 11.03f, 17.15f, 8.0f, 12.5f, 8.0f)
            close()
        }
    }.also { _autoMirroredFilledUndo = it }

private var _autoMirroredFilledVolumeOff: ImageVector? = null
val Icons.AutoMirrored.Filled.VolumeOff: ImageVector
    get() = _autoMirroredFilledVolumeOff ?: ariaVectorIcon("AutoMirrored.Filled.VolumeOff", autoMirror = true) {
        solidPath {
            moveTo(16.5f, 12.0f)
            curveToRelative(0.0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f)
            verticalLineToRelative(2.21f)
            lineToRelative(2.45f, 2.45f)
            curveToRelative(0.03f, -0.2f, 0.05f, -0.41f, 0.05f, -0.63f)
            close()
            moveTo(19.0f, 12.0f)
            curveToRelative(0.0f, 0.94f, -0.2f, 1.82f, -0.54f, 2.64f)
            lineToRelative(1.51f, 1.51f)
            curveTo(20.63f, 14.91f, 21.0f, 13.5f, 21.0f, 12.0f)
            curveToRelative(0.0f, -4.28f, -2.99f, -7.86f, -7.0f, -8.77f)
            verticalLineToRelative(2.06f)
            curveToRelative(2.89f, 0.86f, 5.0f, 3.54f, 5.0f, 6.71f)
            close()
            moveTo(4.27f, 3.0f)
            lineTo(3.0f, 4.27f)
            lineTo(7.73f, 9.0f)
            lineTo(3.0f, 9.0f)
            verticalLineToRelative(6.0f)
            horizontalLineToRelative(4.0f)
            lineToRelative(5.0f, 5.0f)
            verticalLineToRelative(-6.73f)
            lineToRelative(4.25f, 4.25f)
            curveToRelative(-0.67f, 0.52f, -1.42f, 0.93f, -2.25f, 1.18f)
            verticalLineToRelative(2.06f)
            curveToRelative(1.38f, -0.31f, 2.63f, -0.95f, 3.69f, -1.81f)
            lineTo(19.73f, 21.0f)
            lineTo(21.0f, 19.73f)
            lineToRelative(-9.0f, -9.0f)
            lineTo(4.27f, 3.0f)
            close()
            moveTo(12.0f, 4.0f)
            lineTo(9.91f, 6.09f)
            lineTo(12.0f, 8.18f)
            lineTo(12.0f, 4.0f)
            close()
        }
    }.also { _autoMirroredFilledVolumeOff = it }

private var _autoMirroredFilledVolumeUp: ImageVector? = null
val Icons.AutoMirrored.Filled.VolumeUp: ImageVector
    get() = _autoMirroredFilledVolumeUp ?: ariaVectorIcon("AutoMirrored.Filled.VolumeUp", autoMirror = true) {
        solidPath {
            moveTo(3.0f, 9.0f)
            verticalLineToRelative(6.0f)
            horizontalLineToRelative(4.0f)
            lineToRelative(5.0f, 5.0f)
            lineTo(12.0f, 4.0f)
            lineTo(7.0f, 9.0f)
            lineTo(3.0f, 9.0f)
            close()
            moveTo(16.5f, 12.0f)
            curveToRelative(0.0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f)
            verticalLineToRelative(8.05f)
            curveToRelative(1.48f, -0.73f, 2.5f, -2.25f, 2.5f, -4.02f)
            close()
            moveTo(14.0f, 3.23f)
            verticalLineToRelative(2.06f)
            curveToRelative(2.89f, 0.86f, 5.0f, 3.54f, 5.0f, 6.71f)
            reflectiveCurveToRelative(-2.11f, 5.85f, -5.0f, 6.71f)
            verticalLineToRelative(2.06f)
            curveToRelative(4.01f, -0.91f, 7.0f, -4.49f, 7.0f, -8.77f)
            reflectiveCurveToRelative(-2.99f, -7.86f, -7.0f, -8.77f)
            close()
        }
    }.also { _autoMirroredFilledVolumeUp = it }

private var _filledApps: ImageVector? = null
val Icons.Filled.Apps: ImageVector
    get() = _filledApps ?: ariaVectorIcon("Filled.Apps") {
        solidPath {
            moveTo(4.0f, 8.0f)
            horizontalLineToRelative(4.0f)
            lineTo(8.0f, 4.0f)
            lineTo(4.0f, 4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(10.0f, 20.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(4.0f, 20.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            lineTo(4.0f, 16.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(4.0f, 14.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            lineTo(4.0f, 10.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(10.0f, 14.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(16.0f, 4.0f)
            verticalLineToRelative(4.0f)
            horizontalLineToRelative(4.0f)
            lineTo(20.0f, 4.0f)
            horizontalLineToRelative(-4.0f)
            close()
            moveTo(10.0f, 8.0f)
            horizontalLineToRelative(4.0f)
            lineTo(14.0f, 4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(16.0f, 14.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(16.0f, 20.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
        }
    }.also { _filledApps = it }

private var _outlinedApps: ImageVector? = null
val Icons.Outlined.Apps: ImageVector
    get() = _outlinedApps ?: ariaVectorIcon("Outlined.Apps") {
        solidPath {
            moveTo(4.0f, 8.0f)
            horizontalLineToRelative(4.0f)
            lineTo(8.0f, 4.0f)
            lineTo(4.0f, 4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(10.0f, 20.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(4.0f, 20.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            lineTo(4.0f, 16.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(4.0f, 14.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            lineTo(4.0f, 10.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(10.0f, 14.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(16.0f, 4.0f)
            verticalLineToRelative(4.0f)
            horizontalLineToRelative(4.0f)
            lineTo(20.0f, 4.0f)
            horizontalLineToRelative(-4.0f)
            close()
            moveTo(10.0f, 8.0f)
            horizontalLineToRelative(4.0f)
            lineTo(14.0f, 4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(16.0f, 14.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(16.0f, 20.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-4.0f)
            verticalLineToRelative(4.0f)
            close()
        }
    }.also { _outlinedApps = it }

private var _filledAutoAwesome: ImageVector? = null
val Icons.Filled.AutoAwesome: ImageVector
    get() = _filledAutoAwesome ?: ariaVectorIcon("Filled.AutoAwesome") {
        solidPath {
            moveTo(19.0f, 9.0f)
            lineToRelative(1.25f, -2.75f)
            lineTo(23.0f, 5.0f)
            lineToRelative(-2.75f, -1.25f)
            lineTo(19.0f, 1.0f)
            lineToRelative(-1.25f, 2.75f)
            lineTo(15.0f, 5.0f)
            lineToRelative(2.75f, 1.25f)
            lineTo(19.0f, 9.0f)
            close()
            moveTo(11.5f, 9.5f)
            lineTo(9.0f, 4.0f)
            lineTo(6.5f, 9.5f)
            lineTo(1.0f, 12.0f)
            lineToRelative(5.5f, 2.5f)
            lineTo(9.0f, 20.0f)
            lineToRelative(2.5f, -5.5f)
            lineTo(17.0f, 12.0f)
            lineToRelative(-5.5f, -2.5f)
            close()
            moveTo(19.0f, 15.0f)
            lineToRelative(-1.25f, 2.75f)
            lineTo(15.0f, 19.0f)
            lineToRelative(2.75f, 1.25f)
            lineTo(19.0f, 23.0f)
            lineToRelative(1.25f, -2.75f)
            lineTo(23.0f, 19.0f)
            lineToRelative(-2.75f, -1.25f)
            lineTo(19.0f, 15.0f)
            close()
        }
    }.also { _filledAutoAwesome = it }

private var _filledBolt: ImageVector? = null
val Icons.Filled.Bolt: ImageVector
    get() = _filledBolt ?: ariaVectorIcon("Filled.Bolt") {
        solidPath {
            moveTo(11.0f, 21.0f)
            horizontalLineToRelative(-1.0f)
            lineToRelative(1.0f, -7.0f)
            horizontalLineTo(7.5f)
            curveToRelative(-0.58f, 0.0f, -0.57f, -0.32f, -0.38f, -0.66f)
            curveToRelative(0.19f, -0.34f, 0.05f, -0.08f, 0.07f, -0.12f)
            curveTo(8.48f, 10.94f, 10.42f, 7.54f, 13.0f, 3.0f)
            horizontalLineToRelative(1.0f)
            lineToRelative(-1.0f, 7.0f)
            horizontalLineToRelative(3.5f)
            curveToRelative(0.49f, 0.0f, 0.56f, 0.33f, 0.47f, 0.51f)
            lineToRelative(-0.07f, 0.15f)
            curveTo(12.96f, 17.55f, 11.0f, 21.0f, 11.0f, 21.0f)
            close()
        }
    }.also { _filledBolt = it }

private var _filledCalendarMonth: ImageVector? = null
val Icons.Filled.CalendarMonth: ImageVector
    get() = _filledCalendarMonth ?: ariaVectorIcon("Filled.CalendarMonth") {
        solidPath {
            moveTo(19.0f, 4.0f)
            horizontalLineToRelative(-1.0f)
            verticalLineTo(2.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(2.0f)
            horizontalLineTo(8.0f)
            verticalLineTo(2.0f)
            horizontalLineTo(6.0f)
            verticalLineToRelative(2.0f)
            horizontalLineTo(5.0f)
            curveTo(3.89f, 4.0f, 3.01f, 4.9f, 3.01f, 6.0f)
            lineTo(3.0f, 20.0f)
            curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(14.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            verticalLineTo(6.0f)
            curveTo(21.0f, 4.9f, 20.1f, 4.0f, 19.0f, 4.0f)
            close()
            moveTo(19.0f, 20.0f)
            horizontalLineTo(5.0f)
            verticalLineTo(10.0f)
            horizontalLineToRelative(14.0f)
            verticalLineTo(20.0f)
            close()
            moveTo(9.0f, 14.0f)
            horizontalLineTo(7.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(14.0f)
            close()
            moveTo(13.0f, 14.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(14.0f)
            close()
            moveTo(17.0f, 14.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(14.0f)
            close()
            moveTo(9.0f, 18.0f)
            horizontalLineTo(7.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(18.0f)
            close()
            moveTo(13.0f, 18.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(18.0f)
            close()
            moveTo(17.0f, 18.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(18.0f)
            close()
        }
    }.also { _filledCalendarMonth = it }

private var _outlinedCalendarMonth: ImageVector? = null
val Icons.Outlined.CalendarMonth: ImageVector
    get() = _outlinedCalendarMonth ?: ariaVectorIcon("Outlined.CalendarMonth") {
        solidPath {
            moveTo(19.0f, 4.0f)
            horizontalLineToRelative(-1.0f)
            verticalLineTo(2.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(2.0f)
            horizontalLineTo(8.0f)
            verticalLineTo(2.0f)
            horizontalLineTo(6.0f)
            verticalLineToRelative(2.0f)
            horizontalLineTo(5.0f)
            curveTo(3.89f, 4.0f, 3.01f, 4.9f, 3.01f, 6.0f)
            lineTo(3.0f, 20.0f)
            curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(14.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            verticalLineTo(6.0f)
            curveTo(21.0f, 4.9f, 20.1f, 4.0f, 19.0f, 4.0f)
            close()
            moveTo(19.0f, 20.0f)
            horizontalLineTo(5.0f)
            verticalLineTo(10.0f)
            horizontalLineToRelative(14.0f)
            verticalLineTo(20.0f)
            close()
            moveTo(19.0f, 8.0f)
            horizontalLineTo(5.0f)
            verticalLineTo(6.0f)
            horizontalLineToRelative(14.0f)
            verticalLineTo(8.0f)
            close()
            moveTo(9.0f, 14.0f)
            horizontalLineTo(7.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(14.0f)
            close()
            moveTo(13.0f, 14.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(14.0f)
            close()
            moveTo(17.0f, 14.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(14.0f)
            close()
            moveTo(9.0f, 18.0f)
            horizontalLineTo(7.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(18.0f)
            close()
            moveTo(13.0f, 18.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(18.0f)
            close()
            moveTo(17.0f, 18.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(18.0f)
            close()
        }
    }.also { _outlinedCalendarMonth = it }

private var _filledCalendarToday: ImageVector? = null
val Icons.Filled.CalendarToday: ImageVector
    get() = _filledCalendarToday ?: ariaVectorIcon("Filled.CalendarToday") {
        solidPath {
            moveTo(20.0f, 3.0f)
            horizontalLineToRelative(-1.0f)
            lineTo(19.0f, 1.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(2.0f)
            lineTo(7.0f, 3.0f)
            lineTo(7.0f, 1.0f)
            lineTo(5.0f, 1.0f)
            verticalLineToRelative(2.0f)
            lineTo(4.0f, 3.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(16.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(16.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(22.0f, 5.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(20.0f, 21.0f)
            lineTo(4.0f, 21.0f)
            lineTo(4.0f, 8.0f)
            horizontalLineToRelative(16.0f)
            verticalLineToRelative(13.0f)
            close()
        }
    }.also { _filledCalendarToday = it }

private var _filledCancel: ImageVector? = null
val Icons.Filled.Cancel: ImageVector
    get() = _filledCancel ?: ariaVectorIcon("Filled.Cancel") {
        solidPath {
            moveTo(12.0f, 2.0f)
            curveTo(6.47f, 2.0f, 2.0f, 6.47f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.47f, 10.0f, 10.0f, 10.0f)
            reflectiveCurveToRelative(10.0f, -4.47f, 10.0f, -10.0f)
            reflectiveCurveTo(17.53f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(17.0f, 15.59f)
            lineTo(15.59f, 17.0f)
            lineTo(12.0f, 13.41f)
            lineTo(8.41f, 17.0f)
            lineTo(7.0f, 15.59f)
            lineTo(10.59f, 12.0f)
            lineTo(7.0f, 8.41f)
            lineTo(8.41f, 7.0f)
            lineTo(12.0f, 10.59f)
            lineTo(15.59f, 7.0f)
            lineTo(17.0f, 8.41f)
            lineTo(13.41f, 12.0f)
            lineTo(17.0f, 15.59f)
            close()
        }
    }.also { _filledCancel = it }

private var _filledCloudQueue: ImageVector? = null
val Icons.Filled.CloudQueue: ImageVector
    get() = _filledCloudQueue ?: ariaVectorIcon("Filled.CloudQueue") {
        solidPath {
            moveTo(19.35f, 10.04f)
            curveTo(18.67f, 6.59f, 15.64f, 4.0f, 12.0f, 4.0f)
            curveTo(9.11f, 4.0f, 6.6f, 5.64f, 5.35f, 8.04f)
            curveTo(2.34f, 8.36f, 0.0f, 10.91f, 0.0f, 14.0f)
            curveToRelative(0.0f, 3.31f, 2.69f, 6.0f, 6.0f, 6.0f)
            horizontalLineToRelative(13.0f)
            curveToRelative(2.76f, 0.0f, 5.0f, -2.24f, 5.0f, -5.0f)
            curveToRelative(0.0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f)
            close()
            moveTo(19.0f, 18.0f)
            horizontalLineTo(6.0f)
            curveToRelative(-2.21f, 0.0f, -4.0f, -1.79f, -4.0f, -4.0f)
            reflectiveCurveToRelative(1.79f, -4.0f, 4.0f, -4.0f)
            horizontalLineToRelative(0.71f)
            curveTo(7.37f, 7.69f, 9.48f, 6.0f, 12.0f, 6.0f)
            curveToRelative(3.04f, 0.0f, 5.5f, 2.46f, 5.5f, 5.5f)
            verticalLineToRelative(0.5f)
            horizontalLineTo(19.0f)
            curveToRelative(1.66f, 0.0f, 3.0f, 1.34f, 3.0f, 3.0f)
            reflectiveCurveToRelative(-1.34f, 3.0f, -3.0f, 3.0f)
            close()
        }
    }.also { _filledCloudQueue = it }

private var _filledDeleteForever: ImageVector? = null
val Icons.Filled.DeleteForever: ImageVector
    get() = _filledDeleteForever ?: ariaVectorIcon("Filled.DeleteForever") {
        solidPath {
            moveTo(6.0f, 19.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(8.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(18.0f, 7.0f)
            lineTo(6.0f, 7.0f)
            verticalLineToRelative(12.0f)
            close()
            moveTo(8.46f, 11.88f)
            lineToRelative(1.41f, -1.41f)
            lineTo(12.0f, 12.59f)
            lineToRelative(2.12f, -2.12f)
            lineToRelative(1.41f, 1.41f)
            lineTo(13.41f, 14.0f)
            lineToRelative(2.12f, 2.12f)
            lineToRelative(-1.41f, 1.41f)
            lineTo(12.0f, 15.41f)
            lineToRelative(-2.12f, 2.12f)
            lineToRelative(-1.41f, -1.41f)
            lineTo(10.59f, 14.0f)
            lineToRelative(-2.13f, -2.12f)
            close()
            moveTo(15.5f, 4.0f)
            lineToRelative(-1.0f, -1.0f)
            horizontalLineToRelative(-5.0f)
            lineToRelative(-1.0f, 1.0f)
            lineTo(5.0f, 4.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(14.0f)
            lineTo(19.0f, 4.0f)
            close()
        }
    }.also { _filledDeleteForever = it }

private var _filledDeleteOutline: ImageVector? = null
val Icons.Filled.DeleteOutline: ImageVector
    get() = _filledDeleteOutline ?: ariaVectorIcon("Filled.DeleteOutline") {
        solidPath {
            moveTo(6.0f, 19.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(8.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(18.0f, 7.0f)
            lineTo(6.0f, 7.0f)
            verticalLineToRelative(12.0f)
            close()
            moveTo(8.0f, 9.0f)
            horizontalLineToRelative(8.0f)
            verticalLineToRelative(10.0f)
            lineTo(8.0f, 19.0f)
            lineTo(8.0f, 9.0f)
            close()
            moveTo(15.5f, 4.0f)
            lineToRelative(-1.0f, -1.0f)
            horizontalLineToRelative(-5.0f)
            lineToRelative(-1.0f, 1.0f)
            lineTo(5.0f, 4.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(14.0f)
            lineTo(19.0f, 4.0f)
            close()
        }
    }.also { _filledDeleteOutline = it }

private var _filledDeleteSweep: ImageVector? = null
val Icons.Filled.DeleteSweep: ImageVector
    get() = _filledDeleteSweep ?: ariaVectorIcon("Filled.DeleteSweep") {
        solidPath {
            moveTo(15.0f, 16.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(-4.0f)
            close()
            moveTo(15.0f, 8.0f)
            horizontalLineToRelative(7.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(-7.0f)
            close()
            moveTo(15.0f, 12.0f)
            horizontalLineToRelative(6.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(-6.0f)
            close()
            moveTo(3.0f, 18.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(6.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(13.0f, 8.0f)
            lineTo(3.0f, 8.0f)
            verticalLineToRelative(10.0f)
            close()
            moveTo(14.0f, 5.0f)
            horizontalLineToRelative(-3.0f)
            lineToRelative(-1.0f, -1.0f)
            lineTo(6.0f, 4.0f)
            lineTo(5.0f, 5.0f)
            lineTo(2.0f, 5.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(12.0f)
            close()
        }
    }.also { _filledDeleteSweep = it }

private var _filledDescription: ImageVector? = null
val Icons.Filled.Description: ImageVector
    get() = _filledDescription ?: ariaVectorIcon("Filled.Description") {
        solidPath {
            moveTo(14.0f, 2.0f)
            lineTo(6.0f, 2.0f)
            curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
            lineTo(4.0f, 20.0f)
            curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
            lineTo(18.0f, 22.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(20.0f, 8.0f)
            lineToRelative(-6.0f, -6.0f)
            close()
            moveTo(16.0f, 18.0f)
            lineTo(8.0f, 18.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(8.0f)
            verticalLineToRelative(2.0f)
            close()
            moveTo(16.0f, 14.0f)
            lineTo(8.0f, 14.0f)
            verticalLineToRelative(-2.0f)
            horizontalLineToRelative(8.0f)
            verticalLineToRelative(2.0f)
            close()
            moveTo(13.0f, 9.0f)
            lineTo(13.0f, 3.5f)
            lineTo(18.5f, 9.0f)
            lineTo(13.0f, 9.0f)
            close()
        }
    }.also { _filledDescription = it }

private var _filledErrorOutline: ImageVector? = null
val Icons.Filled.ErrorOutline: ImageVector
    get() = _filledErrorOutline ?: ariaVectorIcon("Filled.ErrorOutline") {
        solidPath {
            moveTo(11.0f, 15.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(-2.0f)
            close()
            moveTo(11.0f, 7.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(6.0f)
            horizontalLineToRelative(-2.0f)
            close()
            moveTo(11.99f, 2.0f)
            curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
            curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
            reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
            close()
            moveTo(12.0f, 20.0f)
            curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
            reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
            reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
            reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
            close()
        }
    }.also { _filledErrorOutline = it }

private var _filledEvent: ImageVector? = null
val Icons.Filled.Event: ImageVector
    get() = _filledEvent ?: ariaVectorIcon("Filled.Event") {
        solidPath {
            moveTo(17.0f, 12.0f)
            horizontalLineToRelative(-5.0f)
            verticalLineToRelative(5.0f)
            horizontalLineToRelative(5.0f)
            verticalLineToRelative(-5.0f)
            close()
            moveTo(16.0f, 1.0f)
            verticalLineToRelative(2.0f)
            lineTo(8.0f, 3.0f)
            lineTo(8.0f, 1.0f)
            lineTo(6.0f, 1.0f)
            verticalLineToRelative(2.0f)
            lineTo(5.0f, 3.0f)
            curveToRelative(-1.11f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
            lineTo(3.0f, 19.0f)
            curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(14.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(21.0f, 5.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            horizontalLineToRelative(-1.0f)
            lineTo(18.0f, 1.0f)
            horizontalLineToRelative(-2.0f)
            close()
            moveTo(19.0f, 19.0f)
            lineTo(5.0f, 19.0f)
            lineTo(5.0f, 8.0f)
            horizontalLineToRelative(14.0f)
            verticalLineToRelative(11.0f)
            close()
        }
    }.also { _filledEvent = it }

private var _filledEventAvailable: ImageVector? = null
val Icons.Filled.EventAvailable: ImageVector
    get() = _filledEventAvailable ?: ariaVectorIcon("Filled.EventAvailable") {
        solidPath {
            moveTo(16.53f, 11.06f)
            lineTo(15.47f, 10.0f)
            lineToRelative(-4.88f, 4.88f)
            lineToRelative(-2.12f, -2.12f)
            lineToRelative(-1.06f, 1.06f)
            lineTo(10.59f, 17.0f)
            lineToRelative(5.94f, -5.94f)
            close()
            moveTo(19.0f, 3.0f)
            horizontalLineToRelative(-1.0f)
            lineTo(18.0f, 1.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(2.0f)
            lineTo(8.0f, 3.0f)
            lineTo(8.0f, 1.0f)
            lineTo(6.0f, 1.0f)
            verticalLineToRelative(2.0f)
            lineTo(5.0f, 3.0f)
            curveToRelative(-1.11f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
            lineTo(3.0f, 19.0f)
            curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(14.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(21.0f, 5.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(19.0f, 19.0f)
            lineTo(5.0f, 19.0f)
            lineTo(5.0f, 8.0f)
            horizontalLineToRelative(14.0f)
            verticalLineToRelative(11.0f)
            close()
        }
    }.also { _filledEventAvailable = it }

private var _filledFlag: ImageVector? = null
val Icons.Filled.Flag: ImageVector
    get() = _filledFlag ?: ariaVectorIcon("Filled.Flag") {
        solidPath {
            moveTo(14.4f, 6.0f)
            lineTo(14.0f, 4.0f)
            horizontalLineTo(5.0f)
            verticalLineToRelative(17.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-7.0f)
            horizontalLineToRelative(5.6f)
            lineToRelative(0.4f, 2.0f)
            horizontalLineToRelative(7.0f)
            verticalLineTo(6.0f)
            close()
        }
    }.also { _filledFlag = it }

private var _filledGraphicEq: ImageVector? = null
val Icons.Filled.GraphicEq: ImageVector
    get() = _filledGraphicEq ?: ariaVectorIcon("Filled.GraphicEq") {
        solidPath {
            moveTo(7.0f, 18.0f)
            horizontalLineToRelative(2.0f)
            lineTo(9.0f, 6.0f)
            lineTo(7.0f, 6.0f)
            verticalLineToRelative(12.0f)
            close()
            moveTo(11.0f, 22.0f)
            horizontalLineToRelative(2.0f)
            lineTo(13.0f, 2.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(20.0f)
            close()
            moveTo(3.0f, 14.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-4.0f)
            lineTo(3.0f, 10.0f)
            verticalLineToRelative(4.0f)
            close()
            moveTo(15.0f, 18.0f)
            horizontalLineToRelative(2.0f)
            lineTo(17.0f, 6.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(12.0f)
            close()
            moveTo(19.0f, 10.0f)
            verticalLineToRelative(4.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-4.0f)
            horizontalLineToRelative(-2.0f)
            close()
        }
    }.also { _filledGraphicEq = it }

private var _filledHistory: ImageVector? = null
val Icons.Filled.History: ImageVector
    get() = _filledHistory ?: ariaVectorIcon("Filled.History") {
        solidPath {
            moveTo(13.0f, 3.0f)
            curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
            lineTo(1.0f, 12.0f)
            lineToRelative(3.89f, 3.89f)
            lineToRelative(0.07f, 0.14f)
            lineTo(9.0f, 12.0f)
            lineTo(6.0f, 12.0f)
            curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
            reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
            reflectiveCurveToRelative(-3.13f, 7.0f, -7.0f, 7.0f)
            curveToRelative(-1.93f, 0.0f, -3.68f, -0.79f, -4.94f, -2.06f)
            lineToRelative(-1.42f, 1.42f)
            curveTo(8.27f, 19.99f, 10.51f, 21.0f, 13.0f, 21.0f)
            curveToRelative(4.97f, 0.0f, 9.0f, -4.03f, 9.0f, -9.0f)
            reflectiveCurveToRelative(-4.03f, -9.0f, -9.0f, -9.0f)
            close()
            moveTo(12.0f, 8.0f)
            verticalLineToRelative(5.0f)
            lineToRelative(4.28f, 2.54f)
            lineToRelative(0.72f, -1.21f)
            lineToRelative(-3.5f, -2.08f)
            lineTo(13.5f, 8.0f)
            lineTo(12.0f, 8.0f)
            close()
        }
    }.also { _filledHistory = it }

private var _outlinedHistory: ImageVector? = null
val Icons.Outlined.History: ImageVector
    get() = _outlinedHistory ?: ariaVectorIcon("Outlined.History") {
        solidPath {
            moveTo(13.0f, 3.0f)
            curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
            lineTo(1.0f, 12.0f)
            lineToRelative(3.89f, 3.89f)
            lineToRelative(0.07f, 0.14f)
            lineTo(9.0f, 12.0f)
            lineTo(6.0f, 12.0f)
            curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
            reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
            reflectiveCurveToRelative(-3.13f, 7.0f, -7.0f, 7.0f)
            curveToRelative(-1.93f, 0.0f, -3.68f, -0.79f, -4.94f, -2.06f)
            lineToRelative(-1.42f, 1.42f)
            curveTo(8.27f, 19.99f, 10.51f, 21.0f, 13.0f, 21.0f)
            curveToRelative(4.97f, 0.0f, 9.0f, -4.03f, 9.0f, -9.0f)
            reflectiveCurveToRelative(-4.03f, -9.0f, -9.0f, -9.0f)
            close()
            moveTo(12.0f, 8.0f)
            verticalLineToRelative(5.0f)
            lineToRelative(4.25f, 2.52f)
            lineToRelative(0.77f, -1.28f)
            lineToRelative(-3.52f, -2.09f)
            lineTo(13.5f, 8.0f)
            close()
        }
    }.also { _outlinedHistory = it }

private var _filledLayers: ImageVector? = null
val Icons.Filled.Layers: ImageVector
    get() = _filledLayers ?: ariaVectorIcon("Filled.Layers") {
        solidPath {
            moveTo(11.99f, 18.54f)
            lineToRelative(-7.37f, -5.73f)
            lineTo(3.0f, 14.07f)
            lineToRelative(9.0f, 7.0f)
            lineToRelative(9.0f, -7.0f)
            lineToRelative(-1.63f, -1.27f)
            lineToRelative(-7.38f, 5.74f)
            close()
            moveTo(12.0f, 16.0f)
            lineToRelative(7.36f, -5.73f)
            lineTo(21.0f, 9.0f)
            lineToRelative(-9.0f, -7.0f)
            lineToRelative(-9.0f, 7.0f)
            lineToRelative(1.63f, 1.27f)
            lineTo(12.0f, 16.0f)
            close()
        }
    }.also { _filledLayers = it }

private var _filledLibraryMusic: ImageVector? = null
val Icons.Filled.LibraryMusic: ImageVector
    get() = _filledLibraryMusic ?: ariaVectorIcon("Filled.LibraryMusic") {
        solidPath {
            moveTo(20.0f, 2.0f)
            lineTo(8.0f, 2.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(12.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(12.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(22.0f, 4.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(18.0f, 7.0f)
            horizontalLineToRelative(-3.0f)
            verticalLineToRelative(5.5f)
            curveToRelative(0.0f, 1.38f, -1.12f, 2.5f, -2.5f, 2.5f)
            reflectiveCurveTo(10.0f, 13.88f, 10.0f, 12.5f)
            reflectiveCurveToRelative(1.12f, -2.5f, 2.5f, -2.5f)
            curveToRelative(0.57f, 0.0f, 1.08f, 0.19f, 1.5f, 0.51f)
            lineTo(14.0f, 5.0f)
            horizontalLineToRelative(4.0f)
            verticalLineToRelative(2.0f)
            close()
            moveTo(4.0f, 6.0f)
            lineTo(2.0f, 6.0f)
            verticalLineToRelative(14.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(14.0f)
            verticalLineToRelative(-2.0f)
            lineTo(4.0f, 20.0f)
            lineTo(4.0f, 6.0f)
            close()
        }
    }.also { _filledLibraryMusic = it }

private var _filledMic: ImageVector? = null
val Icons.Filled.Mic: ImageVector
    get() = _filledMic ?: ariaVectorIcon("Filled.Mic") {
        solidPath {
            moveTo(12.0f, 14.0f)
            curveToRelative(1.66f, 0.0f, 2.99f, -1.34f, 2.99f, -3.0f)
            lineTo(15.0f, 5.0f)
            curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
            reflectiveCurveTo(9.0f, 3.34f, 9.0f, 5.0f)
            verticalLineToRelative(6.0f)
            curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
            close()
            moveTo(17.3f, 11.0f)
            curveToRelative(0.0f, 3.0f, -2.54f, 5.1f, -5.3f, 5.1f)
            reflectiveCurveTo(6.7f, 14.0f, 6.7f, 11.0f)
            lineTo(5.0f, 11.0f)
            curveToRelative(0.0f, 3.41f, 2.72f, 6.23f, 6.0f, 6.72f)
            lineTo(11.0f, 21.0f)
            horizontalLineToRelative(2.0f)
            verticalLineToRelative(-3.28f)
            curveToRelative(3.28f, -0.48f, 6.0f, -3.3f, 6.0f, -6.72f)
            horizontalLineToRelative(-1.7f)
            close()
        }
    }.also { _filledMic = it }

private var _filledNotificationsActive: ImageVector? = null
val Icons.Filled.NotificationsActive: ImageVector
    get() = _filledNotificationsActive ?: ariaVectorIcon("Filled.NotificationsActive") {
        solidPath {
            moveTo(7.58f, 4.08f)
            lineTo(6.15f, 2.65f)
            curveTo(3.75f, 4.48f, 2.17f, 7.3f, 2.03f, 10.5f)
            horizontalLineToRelative(2.0f)
            curveToRelative(0.15f, -2.65f, 1.51f, -4.97f, 3.55f, -6.42f)
            close()
            moveTo(19.97f, 10.5f)
            horizontalLineToRelative(2.0f)
            curveToRelative(-0.15f, -3.2f, -1.73f, -6.02f, -4.12f, -7.85f)
            lineToRelative(-1.42f, 1.43f)
            curveToRelative(2.02f, 1.45f, 3.39f, 3.77f, 3.54f, 6.42f)
            close()
            moveTo(18.0f, 11.0f)
            curveToRelative(0.0f, -3.07f, -1.64f, -5.64f, -4.5f, -6.32f)
            lineTo(13.5f, 4.0f)
            curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
            reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
            verticalLineToRelative(0.68f)
            curveTo(7.63f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
            verticalLineToRelative(5.0f)
            lineToRelative(-2.0f, 2.0f)
            verticalLineToRelative(1.0f)
            horizontalLineToRelative(16.0f)
            verticalLineToRelative(-1.0f)
            lineToRelative(-2.0f, -2.0f)
            verticalLineToRelative(-5.0f)
            close()
            moveTo(12.0f, 22.0f)
            curveToRelative(0.14f, 0.0f, 0.27f, -0.01f, 0.4f, -0.04f)
            curveToRelative(0.65f, -0.14f, 1.18f, -0.58f, 1.44f, -1.18f)
            curveToRelative(0.1f, -0.24f, 0.15f, -0.5f, 0.15f, -0.78f)
            horizontalLineToRelative(-4.0f)
            curveToRelative(0.01f, 1.1f, 0.9f, 2.0f, 2.01f, 2.0f)
            close()
        }
    }.also { _filledNotificationsActive = it }

private var _filledNotificationsNone: ImageVector? = null
val Icons.Filled.NotificationsNone: ImageVector
    get() = _filledNotificationsNone ?: ariaVectorIcon("Filled.NotificationsNone") {
        solidPath {
            moveTo(12.0f, 22.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            horizontalLineToRelative(-4.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            close()
            moveTo(18.0f, 16.0f)
            verticalLineToRelative(-5.0f)
            curveToRelative(0.0f, -3.07f, -1.63f, -5.64f, -4.5f, -6.32f)
            lineTo(13.5f, 4.0f)
            curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
            reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
            verticalLineToRelative(0.68f)
            curveTo(7.64f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
            verticalLineToRelative(5.0f)
            lineToRelative(-2.0f, 2.0f)
            verticalLineToRelative(1.0f)
            horizontalLineToRelative(16.0f)
            verticalLineToRelative(-1.0f)
            lineToRelative(-2.0f, -2.0f)
            close()
            moveTo(16.0f, 17.0f)
            lineTo(8.0f, 17.0f)
            verticalLineToRelative(-6.0f)
            curveToRelative(0.0f, -2.48f, 1.51f, -4.5f, 4.0f, -4.5f)
            reflectiveCurveToRelative(4.0f, 2.02f, 4.0f, 4.5f)
            verticalLineToRelative(6.0f)
            close()
        }
    }.also { _filledNotificationsNone = it }

private var _filledPalette: ImageVector? = null
val Icons.Filled.Palette: ImageVector
    get() = _filledPalette ?: ariaVectorIcon("Filled.Palette") {
        solidPath {
            moveTo(12.0f, 2.0f)
            curveTo(6.49f, 2.0f, 2.0f, 6.49f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.49f, 10.0f, 10.0f, 10.0f)
            curveToRelative(1.38f, 0.0f, 2.5f, -1.12f, 2.5f, -2.5f)
            curveToRelative(0.0f, -0.61f, -0.23f, -1.2f, -0.64f, -1.67f)
            curveToRelative(-0.08f, -0.1f, -0.13f, -0.21f, -0.13f, -0.33f)
            curveToRelative(0.0f, -0.28f, 0.22f, -0.5f, 0.5f, -0.5f)
            horizontalLineTo(16.0f)
            curveToRelative(3.31f, 0.0f, 6.0f, -2.69f, 6.0f, -6.0f)
            curveTo(22.0f, 6.04f, 17.51f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(17.5f, 13.0f)
            curveToRelative(-0.83f, 0.0f, -1.5f, -0.67f, -1.5f, -1.5f)
            curveToRelative(0.0f, -0.83f, 0.67f, -1.5f, 1.5f, -1.5f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
            curveTo(19.0f, 12.33f, 18.33f, 13.0f, 17.5f, 13.0f)
            close()
            moveTo(14.5f, 9.0f)
            curveTo(13.67f, 9.0f, 13.0f, 8.33f, 13.0f, 7.5f)
            curveTo(13.0f, 6.67f, 13.67f, 6.0f, 14.5f, 6.0f)
            reflectiveCurveTo(16.0f, 6.67f, 16.0f, 7.5f)
            curveTo(16.0f, 8.33f, 15.33f, 9.0f, 14.5f, 9.0f)
            close()
            moveTo(5.0f, 11.5f)
            curveTo(5.0f, 10.67f, 5.67f, 10.0f, 6.5f, 10.0f)
            reflectiveCurveTo(8.0f, 10.67f, 8.0f, 11.5f)
            curveTo(8.0f, 12.33f, 7.33f, 13.0f, 6.5f, 13.0f)
            reflectiveCurveTo(5.0f, 12.33f, 5.0f, 11.5f)
            close()
            moveTo(11.0f, 7.5f)
            curveTo(11.0f, 8.33f, 10.33f, 9.0f, 9.5f, 9.0f)
            reflectiveCurveTo(8.0f, 8.33f, 8.0f, 7.5f)
            curveTo(8.0f, 6.67f, 8.67f, 6.0f, 9.5f, 6.0f)
            reflectiveCurveTo(11.0f, 6.67f, 11.0f, 7.5f)
            close()
        }
    }.also { _filledPalette = it }

private var _filledPauseCircle: ImageVector? = null
val Icons.Filled.PauseCircle: ImageVector
    get() = _filledPauseCircle ?: ariaVectorIcon("Filled.PauseCircle") {
        solidPath {
            moveTo(12.0f, 2.0f)
            curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
            reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
            reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(11.0f, 16.0f)
            horizontalLineTo(9.0f)
            verticalLineTo(8.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(16.0f)
            close()
            moveTo(15.0f, 16.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineTo(8.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(16.0f)
            close()
        }
    }.also { _filledPauseCircle = it }

private var _filledPlayCircle: ImageVector? = null
val Icons.Filled.PlayCircle: ImageVector
    get() = _filledPlayCircle ?: ariaVectorIcon("Filled.PlayCircle") {
        solidPath {
            moveTo(12.0f, 2.0f)
            curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
            reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
            reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(9.5f, 16.5f)
            verticalLineToRelative(-9.0f)
            lineToRelative(7.0f, 4.5f)
            lineTo(9.5f, 16.5f)
            close()
        }
    }.also { _filledPlayCircle = it }

private var _filledPsychology: ImageVector? = null
val Icons.Filled.Psychology: ImageVector
    get() = _filledPsychology ?: ariaVectorIcon("Filled.Psychology") {
        solidPath {
            moveTo(13.0f, 8.57f)
            curveToRelative(-0.79f, 0.0f, -1.43f, 0.64f, -1.43f, 1.43f)
            reflectiveCurveToRelative(0.64f, 1.43f, 1.43f, 1.43f)
            reflectiveCurveToRelative(1.43f, -0.64f, 1.43f, -1.43f)
            reflectiveCurveTo(13.79f, 8.57f, 13.0f, 8.57f)
            close()
        }
        solidPath {
            moveTo(13.0f, 3.0f)
            curveTo(9.25f, 3.0f, 6.2f, 5.94f, 6.02f, 9.64f)
            lineTo(4.1f, 12.2f)
            curveTo(3.85f, 12.53f, 4.09f, 13.0f, 4.5f, 13.0f)
            horizontalLineTo(6.0f)
            verticalLineToRelative(3.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(1.0f)
            verticalLineToRelative(3.0f)
            horizontalLineToRelative(7.0f)
            verticalLineToRelative(-4.68f)
            curveToRelative(2.36f, -1.12f, 4.0f, -3.53f, 4.0f, -6.32f)
            curveTo(20.0f, 6.13f, 16.87f, 3.0f, 13.0f, 3.0f)
            close()
            moveTo(16.0f, 10.0f)
            curveToRelative(0.0f, 0.13f, -0.01f, 0.26f, -0.02f, 0.39f)
            lineToRelative(0.83f, 0.66f)
            curveToRelative(0.08f, 0.06f, 0.1f, 0.16f, 0.05f, 0.25f)
            lineToRelative(-0.8f, 1.39f)
            curveToRelative(-0.05f, 0.09f, -0.16f, 0.12f, -0.24f, 0.09f)
            lineToRelative(-0.99f, -0.4f)
            curveToRelative(-0.21f, 0.16f, -0.43f, 0.29f, -0.67f, 0.39f)
            lineTo(14.0f, 13.83f)
            curveToRelative(-0.01f, 0.1f, -0.1f, 0.17f, -0.2f, 0.17f)
            horizontalLineToRelative(-1.6f)
            curveToRelative(-0.1f, 0.0f, -0.18f, -0.07f, -0.2f, -0.17f)
            lineToRelative(-0.15f, -1.06f)
            curveToRelative(-0.25f, -0.1f, -0.47f, -0.23f, -0.68f, -0.39f)
            lineToRelative(-0.99f, 0.4f)
            curveToRelative(-0.09f, 0.03f, -0.2f, 0.0f, -0.25f, -0.09f)
            lineToRelative(-0.8f, -1.39f)
            curveToRelative(-0.05f, -0.08f, -0.03f, -0.19f, 0.05f, -0.25f)
            lineToRelative(0.84f, -0.66f)
            curveTo(10.01f, 10.26f, 10.0f, 10.13f, 10.0f, 10.0f)
            curveToRelative(0.0f, -0.13f, 0.02f, -0.27f, 0.04f, -0.39f)
            lineTo(9.19f, 8.95f)
            curveToRelative(-0.08f, -0.06f, -0.1f, -0.16f, -0.05f, -0.26f)
            lineToRelative(0.8f, -1.38f)
            curveToRelative(0.05f, -0.09f, 0.15f, -0.12f, 0.24f, -0.09f)
            lineToRelative(1.0f, 0.4f)
            curveToRelative(0.2f, -0.15f, 0.43f, -0.29f, 0.67f, -0.39f)
            lineToRelative(0.15f, -1.06f)
            curveTo(12.02f, 6.07f, 12.1f, 6.0f, 12.2f, 6.0f)
            horizontalLineToRelative(1.6f)
            curveToRelative(0.1f, 0.0f, 0.18f, 0.07f, 0.2f, 0.17f)
            lineToRelative(0.15f, 1.06f)
            curveToRelative(0.24f, 0.1f, 0.46f, 0.23f, 0.67f, 0.39f)
            lineToRelative(1.0f, -0.4f)
            curveToRelative(0.09f, -0.03f, 0.2f, 0.0f, 0.24f, 0.09f)
            lineToRelative(0.8f, 1.38f)
            curveToRelative(0.05f, 0.09f, 0.03f, 0.2f, -0.05f, 0.26f)
            lineToRelative(-0.85f, 0.66f)
            curveTo(15.99f, 9.73f, 16.0f, 9.86f, 16.0f, 10.0f)
            close()
        }
    }.also { _filledPsychology = it }

private var _filledRadioButtonUnchecked: ImageVector? = null
val Icons.Filled.RadioButtonUnchecked: ImageVector
    get() = _filledRadioButtonUnchecked ?: ariaVectorIcon("Filled.RadioButtonUnchecked") {
        solidPath {
            moveTo(12.0f, 2.0f)
            curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
            reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
            reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
            close()
            moveTo(12.0f, 20.0f)
            curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
            reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
            reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
            reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
            close()
        }
    }.also { _filledRadioButtonUnchecked = it }

private var _filledRecordVoiceOver: ImageVector? = null
val Icons.Filled.RecordVoiceOver: ImageVector
    get() = _filledRecordVoiceOver ?: ariaVectorIcon("Filled.RecordVoiceOver") {
        solidPath {
            moveTo(9.0f, 9.0f)
            moveToRelative(-4.0f, 0.0f)
            arcToRelative(4.0f, 4.0f, 0.0f, isMoreThanHalf = true, isPositiveArc = true, 8.0f, 0.0f)
            arcToRelative(4.0f, 4.0f, 0.0f, isMoreThanHalf = true, isPositiveArc = true, -8.0f, 0.0f)
        }
        solidPath {
            moveTo(9.0f, 15.0f)
            curveToRelative(-2.67f, 0.0f, -8.0f, 1.34f, -8.0f, 4.0f)
            verticalLineToRelative(2.0f)
            horizontalLineToRelative(16.0f)
            verticalLineToRelative(-2.0f)
            curveToRelative(0.0f, -2.66f, -5.33f, -4.0f, -8.0f, -4.0f)
            close()
            moveTo(16.76f, 5.36f)
            lineToRelative(-1.68f, 1.69f)
            curveToRelative(0.84f, 1.18f, 0.84f, 2.71f, 0.0f, 3.89f)
            lineToRelative(1.68f, 1.69f)
            curveToRelative(2.02f, -2.02f, 2.02f, -5.07f, 0.0f, -7.27f)
            close()
            moveTo(20.07f, 2.0f)
            lineToRelative(-1.63f, 1.63f)
            curveToRelative(2.77f, 3.02f, 2.77f, 7.56f, 0.0f, 10.74f)
            lineTo(20.07f, 16.0f)
            curveToRelative(3.9f, -3.89f, 3.91f, -9.95f, 0.0f, -14.0f)
            close()
        }
    }.also { _filledRecordVoiceOver = it }

private var _filledSchedule: ImageVector? = null
val Icons.Filled.Schedule: ImageVector
    get() = _filledSchedule ?: ariaVectorIcon("Filled.Schedule") {
        solidPath {
            moveTo(11.99f, 2.0f)
            curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
            curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
            reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
            close()
            moveTo(12.0f, 20.0f)
            curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
            reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
            reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
            reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
            close()
        }
        solidPath {
            moveTo(12.5f, 7.0f)
            horizontalLineTo(11.0f)
            verticalLineToRelative(6.0f)
            lineToRelative(5.25f, 3.15f)
            lineToRelative(0.75f, -1.23f)
            lineToRelative(-4.5f, -2.67f)
            close()
        }
    }.also { _filledSchedule = it }

private var _filledSchool: ImageVector? = null
val Icons.Filled.School: ImageVector
    get() = _filledSchool ?: ariaVectorIcon("Filled.School") {
        solidPath {
            moveTo(5.0f, 13.18f)
            verticalLineToRelative(4.0f)
            lineTo(12.0f, 21.0f)
            lineToRelative(7.0f, -3.82f)
            verticalLineToRelative(-4.0f)
            lineTo(12.0f, 17.0f)
            lineToRelative(-7.0f, -3.82f)
            close()
            moveTo(12.0f, 3.0f)
            lineTo(1.0f, 9.0f)
            lineToRelative(11.0f, 6.0f)
            lineToRelative(9.0f, -4.91f)
            verticalLineTo(17.0f)
            horizontalLineToRelative(2.0f)
            verticalLineTo(9.0f)
            lineTo(12.0f, 3.0f)
            close()
        }
    }.also { _filledSchool = it }

private var _filledShield: ImageVector? = null
val Icons.Filled.Shield: ImageVector
    get() = _filledShield ?: ariaVectorIcon("Filled.Shield") {
        solidPath {
            moveTo(12.0f, 1.0f)
            lineTo(3.0f, 5.0f)
            verticalLineToRelative(6.0f)
            curveToRelative(0.0f, 5.55f, 3.84f, 10.74f, 9.0f, 12.0f)
            curveToRelative(5.16f, -1.26f, 9.0f, -6.45f, 9.0f, -12.0f)
            verticalLineTo(5.0f)
            lineToRelative(-9.0f, -4.0f)
            close()
        }
    }.also { _filledShield = it }

private var _filledStop: ImageVector? = null
val Icons.Filled.Stop: ImageVector
    get() = _filledStop ?: ariaVectorIcon("Filled.Stop") {
        solidPath {
            moveTo(6.0f, 6.0f)
            horizontalLineToRelative(12.0f)
            verticalLineToRelative(12.0f)
            horizontalLineTo(6.0f)
            close()
        }
    }.also { _filledStop = it }

private var _filledSync: ImageVector? = null
val Icons.Filled.Sync: ImageVector
    get() = _filledSync ?: ariaVectorIcon("Filled.Sync") {
        solidPath {
            moveTo(12.0f, 4.0f)
            lineTo(12.0f, 1.0f)
            lineTo(8.0f, 5.0f)
            lineToRelative(4.0f, 4.0f)
            lineTo(12.0f, 6.0f)
            curveToRelative(3.31f, 0.0f, 6.0f, 2.69f, 6.0f, 6.0f)
            curveToRelative(0.0f, 1.01f, -0.25f, 1.97f, -0.7f, 2.8f)
            lineToRelative(1.46f, 1.46f)
            curveTo(19.54f, 15.03f, 20.0f, 13.57f, 20.0f, 12.0f)
            curveToRelative(0.0f, -4.42f, -3.58f, -8.0f, -8.0f, -8.0f)
            close()
            moveTo(12.0f, 18.0f)
            curveToRelative(-3.31f, 0.0f, -6.0f, -2.69f, -6.0f, -6.0f)
            curveToRelative(0.0f, -1.01f, 0.25f, -1.97f, 0.7f, -2.8f)
            lineTo(5.24f, 7.74f)
            curveTo(4.46f, 8.97f, 4.0f, 10.43f, 4.0f, 12.0f)
            curveToRelative(0.0f, 4.42f, 3.58f, 8.0f, 8.0f, 8.0f)
            verticalLineToRelative(3.0f)
            lineToRelative(4.0f, -4.0f)
            lineToRelative(-4.0f, -4.0f)
            verticalLineToRelative(3.0f)
            close()
        }
    }.also { _filledSync = it }

private var _filledTableChart: ImageVector? = null
val Icons.Filled.TableChart: ImageVector
    get() = _filledTableChart ?: ariaVectorIcon("Filled.TableChart") {
        solidPath {
            moveTo(10.0f, 10.02f)
            horizontalLineToRelative(5.0f)
            lineTo(15.0f, 21.0f)
            horizontalLineToRelative(-5.0f)
            close()
            moveTo(17.0f, 21.0f)
            horizontalLineToRelative(3.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            verticalLineToRelative(-9.0f)
            horizontalLineToRelative(-5.0f)
            verticalLineToRelative(11.0f)
            close()
            moveTo(20.0f, 3.0f)
            lineTo(5.0f, 3.0f)
            curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
            verticalLineToRelative(3.0f)
            horizontalLineToRelative(19.0f)
            lineTo(22.0f, 5.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(3.0f, 19.0f)
            curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(3.0f)
            lineTo(8.0f, 10.0f)
            lineTo(3.0f, 10.0f)
            verticalLineToRelative(9.0f)
            close()
        }
    }.also { _filledTableChart = it }

private var _filledTaskAlt: ImageVector? = null
val Icons.Filled.TaskAlt: ImageVector
    get() = _filledTaskAlt ?: ariaVectorIcon("Filled.TaskAlt") {
        solidPath {
            moveTo(22.0f, 5.18f)
            lineTo(10.59f, 16.6f)
            lineToRelative(-4.24f, -4.24f)
            lineToRelative(1.41f, -1.41f)
            lineToRelative(2.83f, 2.83f)
            lineToRelative(10.0f, -10.0f)
            lineTo(22.0f, 5.18f)
            close()
            moveTo(19.79f, 10.22f)
            curveTo(19.92f, 10.79f, 20.0f, 11.39f, 20.0f, 12.0f)
            curveToRelative(0.0f, 4.42f, -3.58f, 8.0f, -8.0f, 8.0f)
            reflectiveCurveToRelative(-8.0f, -3.58f, -8.0f, -8.0f)
            curveToRelative(0.0f, -4.42f, 3.58f, -8.0f, 8.0f, -8.0f)
            curveToRelative(1.58f, 0.0f, 3.04f, 0.46f, 4.28f, 1.25f)
            lineToRelative(1.44f, -1.44f)
            curveTo(16.1f, 2.67f, 14.13f, 2.0f, 12.0f, 2.0f)
            curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
            curveToRelative(0.0f, 5.52f, 4.48f, 10.0f, 10.0f, 10.0f)
            reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
            curveToRelative(0.0f, -1.19f, -0.22f, -2.33f, -0.6f, -3.39f)
            lineTo(19.79f, 10.22f)
            close()
        }
    }.also { _filledTaskAlt = it }

private var _filledToday: ImageVector? = null
val Icons.Filled.Today: ImageVector
    get() = _filledToday ?: ariaVectorIcon("Filled.Today") {
        solidPath {
            moveTo(19.0f, 3.0f)
            horizontalLineToRelative(-1.0f)
            lineTo(18.0f, 1.0f)
            horizontalLineToRelative(-2.0f)
            verticalLineToRelative(2.0f)
            lineTo(8.0f, 3.0f)
            lineTo(8.0f, 1.0f)
            lineTo(6.0f, 1.0f)
            verticalLineToRelative(2.0f)
            lineTo(5.0f, 3.0f)
            curveToRelative(-1.11f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
            lineTo(3.0f, 19.0f)
            curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
            horizontalLineToRelative(14.0f)
            curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
            lineTo(21.0f, 5.0f)
            curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
            close()
            moveTo(19.0f, 19.0f)
            lineTo(5.0f, 19.0f)
            lineTo(5.0f, 8.0f)
            horizontalLineToRelative(14.0f)
            verticalLineToRelative(11.0f)
            close()
            moveTo(7.0f, 10.0f)
            horizontalLineToRelative(5.0f)
            verticalLineToRelative(5.0f)
            lineTo(7.0f, 15.0f)
            close()
        }
    }.also { _filledToday = it }

private var _filledVisibility: ImageVector? = null
val Icons.Filled.Visibility: ImageVector
    get() = _filledVisibility ?: ariaVectorIcon("Filled.Visibility") {
        solidPath {
            moveTo(12.0f, 4.5f)
            curveTo(7.0f, 4.5f, 2.73f, 7.61f, 1.0f, 12.0f)
            curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
            reflectiveCurveToRelative(9.27f, -3.11f, 11.0f, -7.5f)
            curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
            close()
            moveTo(12.0f, 17.0f)
            curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
            reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
            reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
            reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
            close()
            moveTo(12.0f, 9.0f)
            curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
            reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
            reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
            reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
            close()
        }
    }.also { _filledVisibility = it }

private var _filledVisibilityOff: ImageVector? = null
val Icons.Filled.VisibilityOff: ImageVector
    get() = _filledVisibilityOff ?: ariaVectorIcon("Filled.VisibilityOff") {
        solidPath {
            moveTo(12.0f, 7.0f)
            curveToRelative(2.76f, 0.0f, 5.0f, 2.24f, 5.0f, 5.0f)
            curveToRelative(0.0f, 0.65f, -0.13f, 1.26f, -0.36f, 1.83f)
            lineToRelative(2.92f, 2.92f)
            curveToRelative(1.51f, -1.26f, 2.7f, -2.89f, 3.43f, -4.75f)
            curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
            curveToRelative(-1.4f, 0.0f, -2.74f, 0.25f, -3.98f, 0.7f)
            lineToRelative(2.16f, 2.16f)
            curveTo(10.74f, 7.13f, 11.35f, 7.0f, 12.0f, 7.0f)
            close()
            moveTo(2.0f, 4.27f)
            lineToRelative(2.28f, 2.28f)
            lineToRelative(0.46f, 0.46f)
            curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1.0f, 12.0f)
            curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
            curveToRelative(1.55f, 0.0f, 3.03f, -0.3f, 4.38f, -0.84f)
            lineToRelative(0.42f, 0.42f)
            lineTo(19.73f, 22.0f)
            lineTo(21.0f, 20.73f)
            lineTo(3.27f, 3.0f)
            lineTo(2.0f, 4.27f)
            close()
            moveTo(7.53f, 9.8f)
            lineToRelative(1.55f, 1.55f)
            curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
            curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
            curveToRelative(0.22f, 0.0f, 0.44f, -0.03f, 0.65f, -0.08f)
            lineToRelative(1.55f, 1.55f)
            curveToRelative(-0.67f, 0.33f, -1.41f, 0.53f, -2.2f, 0.53f)
            curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
            curveToRelative(0.0f, -0.79f, 0.2f, -1.53f, 0.53f, -2.2f)
            close()
            moveTo(11.84f, 9.02f)
            lineToRelative(3.15f, 3.15f)
            lineToRelative(0.02f, -0.16f)
            curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
            lineToRelative(-0.17f, 0.01f)
            close()
        }
    }.also { _filledVisibilityOff = it }

private var _filledWarningAmber: ImageVector? = null
val Icons.Filled.WarningAmber: ImageVector
    get() = _filledWarningAmber ?: ariaVectorIcon("Filled.WarningAmber") {
        solidPath {
            moveTo(12.0f, 5.99f)
            lineTo(19.53f, 19.0f)
            horizontalLineTo(4.47f)
            lineTo(12.0f, 5.99f)
            moveTo(12.0f, 2.0f)
            lineTo(1.0f, 21.0f)
            horizontalLineToRelative(22.0f)
            lineTo(12.0f, 2.0f)
            lineTo(12.0f, 2.0f)
            close()
        }
        solidPath {
            moveTo(13.0f, 16.0f)
            lineToRelative(-2.0f, 0.0f)
            lineToRelative(0.0f, 2.0f)
            lineToRelative(2.0f, 0.0f)
            close()
        }
        solidPath {
            moveTo(13.0f, 10.0f)
            lineToRelative(-2.0f, 0.0f)
            lineToRelative(0.0f, 5.0f)
            lineToRelative(2.0f, 0.0f)
            close()
        }
    }.also { _filledWarningAmber = it }

package dev.daijro.honeydew.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight Material Symbols-style vector icons built without requiring
 * the multi-megabyte material-icons-extended artifact.
 */
object StudioIcons {
    val Play: ImageVector by lazy {
        vector("Play") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(8f, 5.14f)
                verticalLineTo(18.86f)
                curveTo(8f, 19.65f, 8.87f, 20.12f, 9.54f, 19.7f)
                lineTo(19.95f, 12.84f)
                curveTo(20.55f, 12.45f, 20.55f, 11.55f, 19.95f, 11.16f)
                lineTo(9.54f, 4.3f)
                curveTo(8.87f, 3.88f, 8f, 4.35f, 8f, 5.14f)
                close()
            }
        }
    }

    val Stop: ImageVector by lazy {
        vector("Stop") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 6f)
                horizontalLineTo(17f)
                curveTo(17.55f, 6f, 18f, 6.45f, 18f, 7f)
                verticalLineTo(17f)
                curveTo(18f, 17.55f, 17.55f, 18f, 17f, 18f)
                horizontalLineTo(7f)
                curveTo(6.45f, 18f, 6f, 17.55f, 6f, 17f)
                verticalLineTo(7f)
                curveTo(6f, 6.45f, 6.45f, 6f, 7f, 6f)
                close()
            }
        }
    }

    val SkipStart: ImageVector by lazy {
        vector("SkipStart") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 6f)
                horizontalLineTo(8f)
                verticalLineTo(18f)
                horizontalLineTo(6f)
                close()
                moveTo(9.5f, 12f)
                lineTo(18f, 18f)
                verticalLineTo(6f)
                close()
            }
        }
    }

    val Tracks: ImageVector by lazy {
        vector("Tracks") {
            strokePath {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(4f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17f); lineTo(20f, 17f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 5.5f); horizontalLineTo(12f); verticalLineTo(8.5f); horizontalLineTo(6f); close()
                moveTo(10f, 10.5f); horizontalLineTo(18f); verticalLineTo(13.5f); horizontalLineTo(10f); close()
                moveTo(7f, 15.5f); horizontalLineTo(14f); verticalLineTo(18.5f); horizontalLineTo(7f); close()
            }
        }
    }

    val Mixer: ImageVector by lazy {
        vector("Mixer") {
            strokePath {
                moveTo(6f, 5f); lineTo(6f, 19f)
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(18f, 5f); lineTo(18f, 19f)
                moveTo(4f, 10f); lineTo(8f, 10f)
                moveTo(10f, 15f); lineTo(14f, 15f)
                moveTo(16f, 8f); lineTo(20f, 8f)
            }
        }
    }

    val Rack: ImageVector by lazy {
        vector("Rack") {
            strokePath {
                moveTo(4f, 5f); horizontalLineTo(20f); verticalLineTo(10.5f); horizontalLineTo(4f); close()
                moveTo(4f, 13.5f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
            }
            path(fill = SolidColor(Color.Black)) {
                circle(8f, 7.75f, 1.3f)
                circle(12.5f, 7.75f, 1.3f)
                circle(8f, 16.25f, 1.3f)
                circle(16.5f, 16.25f, 1.3f)
            }
        }
    }

    val Editor: ImageVector by lazy {
        vector("Editor") {
            strokePath {
                moveTo(4f, 5f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
                moveTo(9f, 5f); lineTo(9f, 13f)
                moveTo(15f, 5f); lineTo(15f, 13f)
                moveTo(12f, 13f); lineTo(12f, 19f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(7.5f, 5f); horizontalLineTo(10.5f); verticalLineTo(12f); horizontalLineTo(7.5f); close()
                moveTo(13.5f, 5f); horizontalLineTo(16.5f); verticalLineTo(12f); horizontalLineTo(13.5f); close()
            }
        }
    }

    val Project: ImageVector by lazy {
        vector("Project") {
            strokePath {
                moveTo(4f, 7f)
                curveTo(4f, 5.9f, 4.9f, 5f, 6f, 5f)
                horizontalLineTo(9.5f)
                lineTo(11.5f, 7.5f)
                horizontalLineTo(18f)
                curveTo(19.1f, 7.5f, 20f, 8.4f, 20f, 9.5f)
                verticalLineTo(17f)
                curveTo(20f, 18.1f, 19.1f, 19f, 18f, 19f)
                horizontalLineTo(6f)
                curveTo(4.9f, 19f, 4f, 18.1f, 4f, 17f)
                close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        vector("Settings") {
            strokePath {
                circle(12f, 12f, 3.2f)
                moveTo(12f, 3f); lineTo(12f, 5.5f)
                moveTo(12f, 18.5f); lineTo(12f, 21f)
                moveTo(3f, 12f); lineTo(5.5f, 12f)
                moveTo(18.5f, 12f); lineTo(21f, 12f)
                moveTo(5.6f, 5.6f); lineTo(7.4f, 7.4f)
                moveTo(16.6f, 16.6f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(16.6f, 7.4f)
                moveTo(7.4f, 16.6f); lineTo(5.6f, 18.4f)
            }
        }
    }

    val Add: ImageVector by lazy {
        vector("Add") {
            strokePath {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val Remove: ImageVector by lazy {
        vector("Remove") {
            strokePath {
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val ZoomIn: ImageVector by lazy {
        vector("ZoomIn") {
            strokePath {
                circle(11f, 11f, 6.2f)
                moveTo(20f, 20f); lineTo(15.6f, 15.6f)
                moveTo(11f, 8.2f); lineTo(11f, 13.8f)
                moveTo(8.2f, 11f); lineTo(13.8f, 11f)
            }
        }
    }

    val ZoomOut: ImageVector by lazy {
        vector("ZoomOut") {
            strokePath {
                circle(11f, 11f, 6.2f)
                moveTo(20f, 20f); lineTo(15.6f, 15.6f)
                moveTo(8.2f, 11f); lineTo(13.8f, 11f)
            }
        }
    }

    val Delete: ImageVector by lazy {
        vector("Delete") {
            strokePath {
                moveTo(5f, 7f); lineTo(19f, 7f)
                moveTo(9f, 7f); verticalLineTo(5f); horizontalLineTo(15f); verticalLineTo(7f)
                moveTo(7f, 7f); lineTo(8f, 19f); horizontalLineTo(16f); lineTo(17f, 7f)
                moveTo(10f, 11f); lineTo(10f, 16f)
                moveTo(14f, 11f); lineTo(14f, 16f)
            }
        }
    }

    val Save: ImageVector by lazy {
        vector("Save") {
            strokePath {
                moveTo(5f, 5f); horizontalLineTo(16f); lineTo(19f, 8f); verticalLineTo(19f); horizontalLineTo(5f); close()
                moveTo(8f, 5f); verticalLineTo(9.5f); horizontalLineTo(14.5f); verticalLineTo(5f)
                moveTo(8f, 19f); verticalLineTo(14f); horizontalLineTo(16f); verticalLineTo(19f)
            }
        }
    }

    val FolderOpen: ImageVector by lazy {
        vector("FolderOpen") {
            strokePath {
                moveTo(4f, 18f); verticalLineTo(6f); horizontalLineTo(9f); lineTo(11f, 8.5f); horizontalLineTo(19f); verticalLineTo(11f)
                moveTo(4f, 18f); lineTo(6.5f, 11.5f); horizontalLineTo(21f); lineTo(18.5f, 18f); close()
            }
        }
    }

    val NoteAdd: ImageVector by lazy {
        vector("NoteAdd") {
            strokePath {
                moveTo(6f, 4f); horizontalLineTo(14f); lineTo(18f, 8f); verticalLineTo(20f); horizontalLineTo(6f); close()
                moveTo(12f, 10.5f); lineTo(12f, 16.5f)
                moveTo(9f, 13.5f); lineTo(15f, 13.5f)
            }
        }
    }

    val MusicNote: ImageVector by lazy {
        vector("MusicNote") {
            strokePath {
                moveTo(13f, 17f); verticalLineTo(5f); lineTo(19f, 7f); lineTo(19f, 9.5f); lineTo(13f, 7.5f)
            }
            path(fill = SolidColor(Color.Black)) {
                circle(10f, 17f, 3.2f)
            }
        }
    }

    val DrumPad: ImageVector by lazy {
        vector("DrumPad") {
            strokePath {
                moveTo(4f, 4f); horizontalLineTo(10.5f); verticalLineTo(10.5f); horizontalLineTo(4f); close()
                moveTo(13.5f, 4f); horizontalLineTo(20f); verticalLineTo(10.5f); horizontalLineTo(13.5f); close()
                moveTo(4f, 13.5f); horizontalLineTo(10.5f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(13.5f, 13.5f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(13.5f); close()
            }
            path(fill = SolidColor(Color.Black)) {
                circle(7.25f, 7.25f, 1.4f)
                circle(16.75f, 16.75f, 1.4f)
            }
        }
    }

    val AudioWave: ImageVector by lazy {
        vector("AudioWave") {
            strokePath {
                moveTo(4f, 12f); lineTo(4f, 12f)
                moveTo(6.5f, 9.5f); lineTo(6.5f, 14.5f)
                moveTo(9.5f, 6f); lineTo(9.5f, 18f)
                moveTo(12.5f, 8.5f); lineTo(12.5f, 15.5f)
                moveTo(15.5f, 5f); lineTo(15.5f, 19f)
                moveTo(18.5f, 10f); lineTo(18.5f, 14f)
            }
        }
    }

    val AutoCurve: ImageVector by lazy {
        vector("AutoCurve") {
            strokePath {
                moveTo(4f, 17f)
                curveTo(8f, 17f, 9f, 7f, 13f, 7f)
                curveTo(16f, 7f, 17f, 13f, 20f, 13f)
            }
            path(fill = SolidColor(Color.Black)) {
                circle(4.5f, 17f, 1.8f)
                circle(13f, 7f, 1.8f)
                circle(19.5f, 13f, 1.8f)
            }
        }
    }

    val Mic: ImageVector by lazy {
        vector("Mic") {
            strokePath {
                moveTo(9f, 7f)
                curveTo(9f, 5.3f, 10.3f, 4f, 12f, 4f)
                curveTo(13.7f, 4f, 15f, 5.3f, 15f, 7f)
                verticalLineTo(12f)
                curveTo(15f, 13.7f, 13.7f, 15f, 12f, 15f)
                curveTo(10.3f, 15f, 9f, 13.7f, 9f, 12f)
                close()
                moveTo(6.5f, 11.5f)
                curveTo(6.5f, 14.8f, 9f, 17.5f, 12f, 17.5f)
                curveTo(15f, 17.5f, 17.5f, 14.8f, 17.5f, 11.5f)
                moveTo(12f, 17.5f); lineTo(12f, 20.5f)
            }
        }
    }

    val OpenLegacy: ImageVector by lazy {
        vector("OpenLegacy") {
            strokePath {
                moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f)
                moveTo(20f, 4f); lineTo(11f, 13f)
                moveTo(18f, 14f); verticalLineTo(18f); curveTo(18f, 19.1f, 17.1f, 20f, 16f, 20f); horizontalLineTo(6f)
                curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f); verticalLineTo(8f)
                curveTo(4f, 6.9f, 4.9f, 6f, 6f, 6f); horizontalLineTo(10f)
            }
        }
    }

    val Close: ImageVector by lazy {
        vector("Close") {
            strokePath {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Check: ImageVector by lazy {
        vector("Check") {
            strokePath {
                moveTo(5f, 12.5f); lineTo(9.8f, 17.2f); lineTo(19f, 7f)
            }
        }
    }

    val ArrowDropDown: ImageVector by lazy {
        vector("ArrowDropDown") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f); close()
            }
        }
    }

    val Tune: ImageVector by lazy {
        vector("Tune") {
            strokePath {
                moveTo(4f, 7f); lineTo(10f, 7f)
                moveTo(14f, 7f); lineTo(20f, 7f)
                moveTo(4f, 12f); lineTo(14f, 12f)
                moveTo(18f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17f); lineTo(8f, 17f)
                moveTo(12f, 17f); lineTo(20f, 17f)
                circle(12f, 7f, 2f)
                circle(16f, 12f, 2f)
                circle(10f, 17f, 2f)
            }
        }
    }

    val SaveAs: ImageVector by lazy {
        vector("SaveAs") {
            strokePath {
                moveTo(5f, 5f); horizontalLineTo(15.5f); lineTo(18.5f, 8f); verticalLineTo(13f)
                moveTo(5f, 5f); verticalLineTo(19f); horizontalLineTo(12.5f)
                moveTo(8f, 5f); verticalLineTo(9.2f); horizontalLineTo(14f); verticalLineTo(5f)
                moveTo(15f, 18f); lineTo(19.5f, 13.5f); lineTo(21f, 15f); lineTo(16.5f, 19.5f); lineTo(14.5f, 20f); close()
            }
        }
    }

    private fun vector(name: String, build: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(build).build()
    }

    private fun ImageVector.Builder.strokePath(block: PathBuilder.() -> Unit) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = block,
        )
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx + r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx - r, cy)
        close()
    }

    fun forTrackKind(kind: String): ImageVector = when (kind) {
        "drums" -> DrumPad
        "audio" -> AudioWave
        "automation" -> AutoCurve
        "record" -> Mic
        else -> MusicNote
    }
}

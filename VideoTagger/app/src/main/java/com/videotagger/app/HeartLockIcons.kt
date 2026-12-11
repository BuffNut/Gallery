package com.videotagger.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Heart-shaped padlock, closed. Drawn as a 24dp vector so it takes the theme tint. */
val HeartLockLockedIcon: ImageVector by lazy {
    ImageVector.Builder(name = "HeartLockLocked", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f)
        .path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            // Heart body with the keyhole cut out.
            moveTo(12f, 21.5f)
            curveTo(12f, 21.5f, 3f, 16f, 3f, 10.5f)
            curveTo(3f, 7.5f, 5.3f, 5.5f, 8f, 5.5f)
            curveTo(9.7f, 5.5f, 11.2f, 6.4f, 12f, 7.8f)
            curveTo(12.8f, 6.4f, 14.3f, 5.5f, 16f, 5.5f)
            curveTo(18.7f, 5.5f, 21f, 7.5f, 21f, 10.5f)
            curveTo(21f, 16f, 12f, 21.5f, 12f, 21.5f)
            close()
            moveTo(12f, 12.2f)
            curveTo(13.3f, 12.2f, 13.9f, 13.1f, 13.6f, 14.2f)
            lineTo(13.2f, 16.8f)
            lineTo(10.8f, 16.8f)
            lineTo(10.4f, 14.2f)
            curveTo(10.1f, 13.1f, 10.7f, 12.2f, 12f, 12.2f)
            close()
        }
        .path(fill = SolidColor(Color.Black)) {
            // Closed shackle.
            moveTo(7f, 10f)
            verticalLineTo(7.5f)
            curveTo(7f, 4.5f, 9.2f, 2.5f, 12f, 2.5f)
            curveTo(14.8f, 2.5f, 17f, 4.5f, 17f, 7.5f)
            verticalLineTo(10f)
            horizontalLineTo(14.5f)
            verticalLineTo(7.5f)
            curveTo(14.5f, 6.1f, 13.4f, 5f, 12f, 5f)
            curveTo(10.6f, 5f, 9.5f, 6.1f, 9.5f, 7.5f)
            verticalLineTo(10f)
            close()
        }
        .build()
}

/** Heart-shaped padlock, open: the shackle is lifted off the right side, with small release marks. */
val HeartLockOpenIcon: ImageVector by lazy {
    ImageVector.Builder(name = "HeartLockOpen", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f)
        .path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            moveTo(12f, 21.5f)
            curveTo(12f, 21.5f, 3f, 16f, 3f, 10.5f)
            curveTo(3f, 7.5f, 5.3f, 5.5f, 8f, 5.5f)
            curveTo(9.7f, 5.5f, 11.2f, 6.4f, 12f, 7.8f)
            curveTo(12.8f, 6.4f, 14.3f, 5.5f, 16f, 5.5f)
            curveTo(18.7f, 5.5f, 21f, 7.5f, 21f, 10.5f)
            curveTo(21f, 16f, 12f, 21.5f, 12f, 21.5f)
            close()
            moveTo(12f, 12.2f)
            curveTo(13.3f, 12.2f, 13.9f, 13.1f, 13.6f, 14.2f)
            lineTo(13.2f, 16.8f)
            lineTo(10.8f, 16.8f)
            lineTo(10.4f, 14.2f)
            curveTo(10.1f, 13.1f, 10.7f, 12.2f, 12f, 12.2f)
            close()
        }
        .path(fill = SolidColor(Color.Black)) {
            // Left leg stays in the heart; the arch ends lifted, leaving a gap on the right.
            moveTo(7f, 10f)
            verticalLineTo(7.5f)
            curveTo(7f, 4.5f, 9.2f, 2.5f, 12f, 2.5f)
            curveTo(13.6f, 2.5f, 15f, 3.2f, 15.9f, 4.4f)
            lineTo(14.6f, 5.6f)
            curveTo(14.1f, 5.2f, 13.1f, 5f, 12f, 5f)
            curveTo(10.6f, 5f, 9.5f, 6.1f, 9.5f, 7.5f)
            verticalLineTo(10f)
            close()
            // Release marks.
            moveTo(17.2f, 4.4f); lineTo(18.5f, 3.6f); lineTo(18.9f, 4.2f); lineTo(17.6f, 5f); close()
            moveTo(17.6f, 7.2f); lineTo(19.3f, 7f); lineTo(19.3f, 7.9f); lineTo(17.6f, 8f); close()
            moveTo(17.2f, 9.9f); lineTo(18.5f, 10.7f); lineTo(18.1f, 11.3f); lineTo(16.9f, 10.5f); close()
        }
        .build()
}

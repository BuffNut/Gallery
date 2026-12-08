package com.videotagger.app.protection

/** Which model finds body parts. PuryFi is the only active option in this branch; EraX is kept for comparison. */
enum class BodyDetectorKind { PURYFI, ERAX }

/** Which model finds faces. ML Kit keeps its contour masks; PuryFi returns rectangles. */
enum class FaceDetectorKind { ML_KIT, PURYFI }

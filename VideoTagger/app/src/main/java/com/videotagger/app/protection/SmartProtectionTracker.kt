package com.videotagger.app.protection

/** Temporal smoothing and short-gap tracking shared by in-app and system capture pipelines. */
internal class SmartProtectionTracker(private val maxMissed: Int = 3) {
    private data class Track(var detection: SmartProtectionDetector.Detection, var dx: Float = 0f, var dy: Float = 0f, var missed: Int = 0)
    private val tracks = mutableListOf<Track>()
    fun clear() = tracks.clear()
    fun update(previous: List<SmartProtectionDetector.Detection>, current: List<SmartProtectionDetector.Detection>,
        startsTrack: (SmartProtectionDetector.Detection) -> Boolean): List<SmartProtectionDetector.Detection> {
        val filtered = current.map { d ->
            val old = previous.filter { it.label == d.label }.maxByOrNull { iou(it,d) }?.takeIf { iou(it,d) >= .12f }
            if (old == null || d.mask != null) d else d.copy(left=d.left*.72f+old.left*.28f, top=d.top*.72f+old.top*.28f,
                right=d.right*.72f+old.right*.28f, bottom=d.bottom*.72f+old.bottom*.28f)
        }
        val unmatched = filtered.toMutableList(); val next = mutableListOf<Track>()
        for (t in tracks) {
            val d = unmatched.filter { it.label == t.detection.label }.maxByOrNull { iou(t.detection,it) }
            if (d != null && iou(t.detection,d) >= .1f) {
                unmatched.remove(d); t.dx=(d.left+d.right-t.detection.left-t.detection.right)/2f
                t.dy=(d.top+d.bottom-t.detection.top-t.detection.bottom)/2f; t.detection=d; t.missed=0; next += t
            } else if (t.missed < maxMissed) {
                t.missed++; val old=t.detection; val w=old.right-old.left; val h=old.bottom-old.top
                val l=(old.left+t.dx).coerceIn(0f,1f-w); val top=(old.top+t.dy).coerceIn(0f,1f-h)
                t.detection=old.copy(left=l,top=top,right=l+w,bottom=top+h); next += t
            }
        }
        unmatched.filter(startsTrack).forEach { next += Track(it) }; tracks.clear(); tracks += next
        return next.map { it.detection }
    }
    private fun iou(a: SmartProtectionDetector.Detection,b: SmartProtectionDetector.Detection):Float {
        val overlap=maxOf(0f,minOf(a.right,b.right)-maxOf(a.left,b.left))*maxOf(0f,minOf(a.bottom,b.bottom)-maxOf(a.top,b.top))
        val aa=(a.right-a.left)*(a.bottom-a.top); val ab=(b.right-b.left)*(b.bottom-b.top)
        return overlap/(aa+ab-overlap).coerceAtLeast(1e-8f)
    }
}

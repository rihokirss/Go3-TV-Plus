package ee.local.go3tvplus.domain

enum class SubtitleColor { WHITE, YELLOW, CYAN }
enum class SubtitleBackground { NONE, TRANSLUCENT, BLACK }

data class SubtitleAppearance(
    val sizePercent: Int = 100,
    val color: SubtitleColor = SubtitleColor.WHITE,
    val background: SubtitleBackground = SubtitleBackground.NONE,
    val marginPercent: Float = 7.5f,
) {
    companion object {
        val sizes = listOf(75, 90, 100, 110, 125, 150)
        val margins = listOf(4f, 7.5f, 10f, 15f, 20f)
    }
}

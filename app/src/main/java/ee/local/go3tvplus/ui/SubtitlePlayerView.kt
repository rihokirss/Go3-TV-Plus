@file:androidx.media3.common.util.UnstableApi

package ee.local.go3tvplus.ui

import ee.local.go3tvplus.domain.SubtitleAppearance
import ee.local.go3tvplus.domain.SubtitleBackground
import ee.local.go3tvplus.domain.SubtitleColor
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.accessibility.CaptioningManager
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.ui.PlayerView

/** Leave PlayerView's video callbacks intact and format captions after its own cue update. */
internal class SubtitlePlayerView(context: Context) : PlayerView(context) {
    var appearance: SubtitleAppearance = SubtitleAppearance()
        set(value) {
            if (field == value) return
            field = value
            subtitleView?.applyAppearance(value)
            player?.takeIf { it.isCommandAvailable(Player.COMMAND_GET_TEXT) }?.let { captions.onCues(it.currentCues) }
        }

    init {
        subtitleView?.setApplyEmbeddedFontSizes(false)
        subtitleView?.applyAppearance(appearance)
    }

    private val captions = object : Player.Listener {
        override fun onCues(cueGroup: CueGroup) {
            subtitleView?.setCues(cueGroup.forDisplay(appearance.marginPercent).cues)
        }
    }

    override fun setPlayer(player: Player?) {
        if (this.player === player) return
        this.player?.removeListener(captions)
        super.setPlayer(player)
        if (player != null) {
            player.addListener(captions)
            if (player.isCommandAvailable(Player.COMMAND_GET_TEXT)) {
                captions.onCues(player.currentCues)
            }
        }
    }
}

internal fun SubtitleView.applyAppearance(value: SubtitleAppearance, preview: Boolean = false) {
    val scale = value.sizePercent / 100f
    if (preview) {
        setFixedTextSize(TypedValue.COMPLEX_UNIT_DIP, 24f * scale)
    } else {
        val captions = context.getSystemService(CaptioningManager::class.java)
        val systemScale = captions?.takeIf { it.isEnabled }?.fontScale ?: 1f
        setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * systemScale * scale)
    }
    val foreground = when (value.color) {
        SubtitleColor.WHITE -> Color.WHITE
        SubtitleColor.YELLOW -> Color.YELLOW
        SubtitleColor.CYAN -> Color.CYAN
    }
    val background = when (value.background) {
        SubtitleBackground.NONE -> Color.TRANSPARENT
        SubtitleBackground.TRANSLUCENT -> Color.argb(140, 0, 0, 0)
        SubtitleBackground.BLACK -> Color.BLACK
    }
    setStyle(CaptionStyleCompat(foreground, background, Color.TRANSPARENT,
        CaptionStyleCompat.EDGE_TYPE_OUTLINE, Color.BLACK, Typeface.SANS_SERIF))
}

internal fun CueGroup.forDisplay(marginPercent: Float = 7.5f): CueGroup {
    if (cues.isEmpty()) return this
    val result = mutableListOf<Cue>()
    val bottom = SpannableStringBuilder()
    for (cue in cues) {
        val text = cue.text
        when {
            text == null -> result.add(cue)
            cue.isUpperCaption() -> result.add(
                cue.buildUpon().setText(text.withEmphasis()).clearWindowColor().build(),
            )
            else -> {
                // Combine simultaneous captions so centering them cannot cause overlap.
                if (bottom.isNotEmpty()) bottom.append('\n')
                bottom.append(text.withEmphasis())
            }
        }
    }
    if (bottom.isNotEmpty()) {
        result.add(
            Cue.Builder()
                .setText(bottom)
                .setTextAlignment(Layout.Alignment.ALIGN_CENTER)
                .setPosition(0.5f)
                .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
                .setLine(1f - marginPercent / 100f, Cue.LINE_TYPE_FRACTION)
                .setLineAnchor(Cue.ANCHOR_TYPE_END)
                .build(),
        )
    }
    return CueGroup(result, presentationTimeUs)
}

private fun Cue.isUpperCaption(): Boolean = when (lineType) {
    Cue.LINE_TYPE_FRACTION -> line in 0f..<0.5f
    // Numbered lines start at zero at the top. Negative lines count from the bottom.
    Cue.LINE_TYPE_NUMBER -> line >= 0f
    else -> false
}

private fun CharSequence.withEmphasis(): CharSequence {
    if (this !is Spanned) return this
    val clean = SpannableStringBuilder(toString())
    for (span in getSpans(0, length, Any::class.java)) {
        val emphasis = when (span) {
            is StyleSpan -> StyleSpan(span.style)
            is UnderlineSpan -> UnderlineSpan()
            else -> continue
        }
        clean.setSpan(emphasis, getSpanStart(span), getSpanEnd(span), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return clean
}

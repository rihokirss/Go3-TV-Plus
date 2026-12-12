@file:androidx.media3.common.util.UnstableApi

package ee.local.go3tvplus.ui

import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import org.junit.Assert.*
import org.junit.Test

class SubtitleDeviceTest {
    @Test fun keepsEmphasisAndStacksBottomCaptionsWithoutChannelBackgrounds() {
        val text = SpannableString("Esimene").apply {
            setSpan(StyleSpan(Typeface.BOLD_ITALIC), 0, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(UnderlineSpan(), 3, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(BackgroundColorSpan(Color.RED), 0, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val first = Cue.Builder().setText(text).setWindowColor(Color.BLUE)
            .setLine(0.82f, Cue.LINE_TYPE_FRACTION).setPosition(0.2f).build()
        val second = Cue.Builder().setText("Teine").setLine(-1f, Cue.LINE_TYPE_NUMBER).build()
        val group = CueGroup(listOf(first, second), 42L).forDisplay()
        assertEquals(42L, group.presentationTimeUs)
        val cue = group.cues.single()
        assertFalse(cue.windowColorSet)
        assertEquals(0.5f, cue.position, 0f)
        assertEquals(0.925f, cue.line, 0f)
        assertEquals(Cue.ANCHOR_TYPE_END, cue.lineAnchor)
        val result = cue.text as Spanned
        assertEquals("Esimene\nTeine", result.toString())
        assertEquals(2, result.getSpans(0, result.length, Any::class.java).size)
        val style = result.getSpans(0, 3, StyleSpan::class.java).single()
        assertEquals(Typeface.BOLD_ITALIC, style.style)
        assertEquals(3, result.getSpanEnd(style))
        assertEquals(7, result.getSpanEnd(result.getSpans(3, 7, UnderlineSpan::class.java).single()))
    }

    @Test fun preservesExplicitUpperPositionAlongsideDefaultDialogue() {
        val top = Cue.Builder().setText("Üleval").setLine(0.1f, Cue.LINE_TYPE_FRACTION)
            .setPosition(0.25f).setWindowColor(Color.RED).build()
        val bottom = Cue.Builder().setText("All").build()
        val result = CueGroup(listOf(top, bottom), 0L).forDisplay().cues
        assertEquals(2, result.size)
        assertEquals(top.line, result[0].line, 0f)
        assertEquals(top.position, result[0].position, 0f)
        assertFalse(result[0].windowColorSet)
        assertEquals(0.925f, result[1].line, 0f)
        val raised = CueGroup(listOf(top, bottom), 0L).forDisplay(20f).cues
        assertEquals(top.line, raised[0].line, 0f)
        assertEquals(0.8f, raised[1].line, 0f)
    }
}

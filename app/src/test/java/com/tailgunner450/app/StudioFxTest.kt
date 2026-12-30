package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Structural contract for the live AGSL FX layer. Robolectric's native runtime cannot compile
 * `uniform shader` child-sampler programs (robolectric#9691), so program compilation is verified
 * on-device; these pure tests pin the uniform interface, unique choreography and support set.
 * Software-canvas fallback to the baked stages is covered by the renderer tests.
 */
class StudioFxTest {

    private val animatedIds = listOf(
        "cobaltcrest", "waspseason", "playanoir", "gildedember", "bronzepatina",
        "ashfall", "acidcanopy", "scarletapex", "apexnoir", "bluehour"
    )

    @Test
    fun supportsEveryStudioThemeAndBlueHourOnly() {
        for (id in animatedIds) assertTrue(id, StudioFx.supports(id))
        for (id in listOf("quicksilver", "madraschrome", "hypershift", "dropzone", "tonupcherry", "onethousand", "unknown")) {
            assertFalse("$id must not use StudioFx", StudioFx.supports(id))
        }
    }

    @Test
    fun everyAnimatedThemeDeclaresTheBaseSamplerInterface() {
        for (id in animatedIds) {
            val program = StudioFx.programFor(id)
            assertTrue("$id samples its baked stage", "uniform shader base;" in program)
            assertTrue("$id declares resolution", "uniform float2 iResolution;" in program)
            assertTrue("$id declares stage size", "uniform float2 uStageRes;" in program)
            assertTrue("$id declares time", "uniform float iTime;" in program)
            assertTrue("$id has an AGSL main", "half4 main(float2" in program)
            assertTrue("$id samples the base stage", "base.eval(" in program)
        }
    }

    @Test
    fun everyThemeProgramIsDistinct() {
        val programs = animatedIds.map { StudioFx.programFor(it) }
        assertEquals("each animated theme needs its own FX choreography", animatedIds.size, programs.toSet().size)
        for ((i, a) in programs.withIndex()) {
            for (j in i + 1 until programs.size) {
                assertFalse("${animatedIds[i]} and ${animatedIds[j]} must differ", a == programs[j])
            }
        }
    }

    @Test
    fun everyAnimatedThemeHasItsOwnMotionChip() {
        val labels = animatedIds.map { StudioFx.motionLabel(it) }
        assertEquals("each animated theme needs a distinct live-FX chip", animatedIds.size, labels.toSet().size)
        assertTrue(labels.all { it.isNotBlank() })
        assertEquals("Still", StudioFx.motionLabel("madraschrome"))
    }
}

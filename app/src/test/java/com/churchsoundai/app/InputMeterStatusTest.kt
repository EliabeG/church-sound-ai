package com.churchsoundai.app

import org.junit.Assert.assertEquals
import org.junit.Test

class InputMeterStatusTest {
    @Test fun clippingPeakOverridesLowRms() {
        assertEquals(InputMeterStatus.CLIPPING, inputMeterStatus(-36f, 0f, clippedSampleCount = 1))
        assertEquals(InputMeterStatus.NEAR_CLIP, inputMeterStatus(-20f, -.4f, clippedSampleCount = 0))
    }

    @Test fun statusSeparatesLowNominalAndNearClip() {
        assertEquals(InputMeterStatus.LOW, inputMeterStatus(-60f, -20f))
        assertEquals(InputMeterStatus.OK, inputMeterStatus(-24f, -8f))
        assertEquals(InputMeterStatus.NEAR_CLIP, inputMeterStatus(-20f, -3f))
    }
}

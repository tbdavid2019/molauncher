// molauncher contributors: unit tests for monochrome vs color panel detection, 2026-12-19. SPDX-License-Identifier: AGPL-3.0-or-later
package com.saranomy.nolauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DevicePanelProfileTest {
    @Test fun detectsColorViaRkcfaLib() {
        val res = PanelProfileRules.detect(
            model = "ME0701",
            hardware = "rk30board",
            fotaVersion = "MOMO_EPD108_A06_T111_V05",
            displayId = "",
            colorSaturation = "",
            colorLuminance = "",
            colorDepth = "",
            rkcfaContgain = "",
            waveformVersion = "",
            hasRkcfaLib = true,
            hasEbcSysfs = true
        )
        assertEquals(PanelType.COLOR, res.detected)
    }

    @Test fun detectsColorViaColorPropsAndWaveform() {
        val byProps = PanelProfileRules.detect(
            model = "momoBOOK",
            hardware = "rk30board",
            fotaVersion = "",
            displayId = "",
            colorSaturation = "80",
            colorLuminance = "60",
            colorDepth = "70",
            rkcfaContgain = "",
            waveformVersion = "",
            hasRkcfaLib = false,
            hasEbcSysfs = true
        )
        assertEquals(PanelType.COLOR, byProps.detected)

        val byWaveform = PanelProfileRules.detect(
            model = "momoBOOK",
            hardware = "rk30board",
            fotaVersion = "",
            displayId = "",
            colorSaturation = "",
            colorLuminance = "",
            colorDepth = "",
            rkcfaContgain = "",
            waveformVersion = "570_VSK061_HV2301_EC070KC1C1_SC",
            hasRkcfaLib = false,
            hasEbcSysfs = true
        )
        assertEquals(PanelType.COLOR, byWaveform.detected)
    }

    @Test fun detectsMonochromeViaA03OrEpd108WithoutCfa() {
        val byFota = PanelProfileRules.detect(
            model = "momoBOOK",
            hardware = "rk3566_eink",
            fotaVersion = "MOMO_EPD108_A03_T111_V05",
            displayId = "",
            colorSaturation = "",
            colorLuminance = "",
            colorDepth = "",
            rkcfaContgain = "",
            waveformVersion = "570_VSK061_ED070TC1",
            hasRkcfaLib = false,
            hasEbcSysfs = true
        )
        assertEquals(PanelType.MONOCHROME, byFota.detected)
    }

    @Test fun returnsNullWhenMomoHardwareLacksExplicitMonoOrColorMarkers() {
        val unclear = PanelProfileRules.detect(
            model = "momoBOOK",
            hardware = "rk30board",
            fotaVersion = "",
            displayId = "",
            colorSaturation = "",
            colorLuminance = "",
            colorDepth = "",
            rkcfaContgain = "",
            waveformVersion = "UNKNOWN_WF",
            hasRkcfaLib = false,
            hasEbcSysfs = true
        )
        assertNull(unclear.detected)
    }

    @Test fun returnsNullWhenHardwareIsAmbiguous() {
        val ambiguous = PanelProfileRules.detect(
            model = "Pixel 8",
            hardware = "shiba",
            fotaVersion = "",
            displayId = "UP1A.231005",
            colorSaturation = "",
            colorLuminance = "",
            colorDepth = "",
            rkcfaContgain = "",
            waveformVersion = "",
            hasRkcfaLib = false,
            hasEbcSysfs = false
        )
        assertNull(ambiguous.detected)
    }
}

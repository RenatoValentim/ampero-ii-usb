package com.renatovalentim.amperousb.data

import com.renatovalentim.amperousb.ui.chainPlaceholder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceSessionTest {
    @Test fun anotherPedalNeverReusesTheCachedPatches() {
        // regression: an Ampero Stomp kept showing the patches of the Ampero II imported before
        assertTrue(DeviceSession.namesKey("Ampero II") != DeviceSession.namesKey("Ampero II Stomp"))
        assertTrue(DeviceSession.isNewDevice("Ampero II", "Ampero II Stomp"))
        assertTrue(DeviceSession.isNewDevice(null, "Ampero II"))
        assertFalse(DeviceSession.isNewDevice("Ampero II", "Ampero II"))
    }

    @Test fun cacheKeyIsStableAndNeverTheLegacyOne() {
        assertEquals("names:Ampero II", DeviceSession.namesKey(" Ampero II "))
        assertEquals("names:?", DeviceSession.namesKey(null))
        assertEquals("names:?", DeviceSession.namesKey("  "))
        assertTrue(DeviceSession.namesKey("x") != DeviceSession.LEGACY_KEY)
    }

    @Test fun cachedNamesNeedTheFullList() {
        assertEquals(emptyList<String>(), DeviceSession.cachedNames(null, 300))
        assertEquals(emptyList<String>(), DeviceSession.cachedNames("a\nb", 300))
        assertEquals(300, DeviceSession.cachedNames(List(300) { "P$it" }.joinToString("\n"), 300).size)
    }

    @Test fun liftedBlockLeavesAnEmptySlotBehind() {
        // regression: the empty slot vanished from the original spot while a block was dragged
        assertEquals(3, chainPlaceholder(3, liftedIsEmpty = false))
        assertNull(chainPlaceholder(3, liftedIsEmpty = true))
        assertNull(chainPlaceholder(null, liftedIsEmpty = false))
    }
}

class CloudTabsTest {
    @Test fun eachModelKindHasItsOwnTab() {
        assertEquals(listOf("Patch", "Clone", "NAM", "IR", "My"), com.renatovalentim.amperousb.ui.CLOUD_TABS)
    }
}

class SettingsPagesTest {
    @Test fun settingsListFollowsTheStageApp() {
        assertEquals(listOf("FS Settings", "Quick Access Para", "EXP 1", "EXP 2", "EXP 3", "Patch MIDI"), com.renatovalentim.amperousb.ui.SETTINGS_PAGES)
    }
}

class EditorNavTest {
    @Test fun backFromASettingsPageLandsOnSettings() {
        // regression: the back arrow of FS/EXP settings returned to the Edit tab
        assertEquals(com.renatovalentim.amperousb.ui.EditorNav.SETTINGS, com.renatovalentim.amperousb.ui.EditorNav.afterOpeningSettings())
        assertTrue(com.renatovalentim.amperousb.ui.EditorNav.EDIT != com.renatovalentim.amperousb.ui.EditorNav.SETTINGS)
    }
}

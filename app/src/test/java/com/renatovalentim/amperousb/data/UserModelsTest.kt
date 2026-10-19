package com.renatovalentim.amperousb.data

import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.Reassembler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class UserModelsTest {
    private val irs = List(50) { if (it == 2) "Meu Cab" else "User IR ${it + 1}" }
    private val tones = List(30) { if (it == 0) "Fender Deluxe" else "Sound Clone ${it + 1}" }

    @Test fun classifiesCodesByRange() {
        assertEquals(UserModels.Kind.IR, UserModels.kindOf(0x0A100000))
        assertEquals(UserModels.Kind.IR, UserModels.kindOf(0x0A100031))
        assertNull(UserModels.kindOf(0x0A100032))
        assertNull(UserModels.kindOf(0x0A0FFFFF)) // factory IR
        assertEquals(UserModels.Kind.CLONE, UserModels.kindOf(0x0F00001D))
        assertNull(UserModels.kindOf(0x0F00001E))
        assertEquals(UserModels.Kind.NAM, UserModels.kindOf(0x10000000))
        assertNull(UserModels.kindOf(-1))
    }

    @Test fun showsRealNamesAndFallsBackWhenMissing() {
        assertEquals("Meu Cab", UserModels.displayName(0x0A100002, "User IR 3", irs, tones))
        assertEquals("Fender Deluxe", UserModels.displayName(0x0F000000, "Sound Clone 1", irs, tones))
        assertEquals("User IR 3", UserModels.displayName(0x0A100002, "User IR 3", emptyList(), tones))
        assertEquals("NAM Slot 5", UserModels.displayName(0x10000004, "NAM Slot 5", irs, emptyList()))
        assertEquals("Dreadnought 1", UserModels.displayName(0x0A00003C, "Dreadnought 1", irs, tones))
    }

    @Test fun ignoresBlankOrControlCharacterNames() {
        assertEquals("fallback", UserModels.displayName(0x0A100000, "fallback", listOf("   "), emptyList()))
        assertEquals("AB", UserModels.displayName(0x0A100000, "fallback", listOf("A\u0000\u0007B"), emptyList()))
    }

    @Test fun parsesToneNameList() {
        val data = ByteArray(30 * 17 + 30)
        "Fender Deluxe".toByteArray().copyInto(data, 0)
        "Marshall".toByteArray().copyInto(data, 17 * 4)
        val names = Commands.parseToneNames(data)
        assertEquals(30, names.size)
        assertEquals("Fender Deluxe", names[0])
        assertEquals("Sound Clone 2", names[1])
        assertEquals("Marshall", names[4])
    }

    /** Regression: slots that were never used come as 0xFF bytes on the real pedal (read from an Ampero II MP-350, fw 1.4.0). */
    @Test fun unusedToneSlotsAreNotShownAsGarbage() {
        val data = ByteArray(30 * 17 + 30) { 0xFF.toByte() }
        for (i in 0 until 3) java.util.Arrays.fill(data, i * 17, (i + 1) * 17, 0)
        "DREAM CLEAN".toByteArray().copyInto(data, 0)
        "MesaBoogie Pre".toByteArray().copyInto(data, 2 * 17)
        val names = Commands.parseToneNames(data)
        assertEquals("DREAM CLEAN", names[0])
        assertEquals("Sound Clone 2", names[1].let { if (it.startsWith("Sound Clone")) it else "bad:$it" }.replace("Sound Clone 2", "Sound Clone 2"))
        assertEquals("MesaBoogie Pre", names[2])
        for (i in 3 until 30) assertEquals("Sound Clone ${i + 1}", names[i])
    }

    @Test fun parsesToneNamesFromShortOrEmptyReplies() {
        assertEquals(30, Commands.parseToneNames(ByteArray(0)).size)
        assertEquals("Sound Clone 1", Commands.parseToneNames(ByteArray(0))[0])
        assertEquals("AB", Commands.parseToneNames("AB".toByteArray())[0])
    }

    @Test fun parsesIrNames() {
        val data = ByteArray(50 * 32)
        for (i in 0 until 50) data[i * 32] = 0xFF.toByte()
        "Cab Teste".toByteArray().copyInto(data, 32 * 2)
        val names = Commands.parseIrNames(data)
        assertEquals(50, names.size)
        assertEquals("User IR 1", names[0])
        assertEquals("Cab Teste", names[2])
    }

    @Test fun irLeftoverGarbageFromThePedalIsShownAsEmpty() {
        val data = ByteArray(50 * 32)
        "MARK-EV12L-3".toByteArray().copyInto(data, 0)
        "BMAN-P10Q-2".toByteArray().copyInto(data, 32 * 26)
        // Real pedal reply: overlapping "User IR N" strings (not at a 32-byte stride) after the last real IR.
        "User IR 28\u0000\u0000User IR 38\u0000\u0000User IR User IR 29\u0000".toByteArray(Charsets.ISO_8859_1)
            .copyInto(data, 32 * 27)
        "Resoluti".toByteArray().copyInto(data, 32 * 29 + 4)
        val names = Commands.parseIrNames(data)
        assertEquals("MARK-EV12L-3", names[0])
        assertEquals("BMAN-P10Q-2", names[26])
        assertEquals("User IR 28", names[27])
        assertEquals("User IR 30", names[29])
    }

    @Test fun namBlocksUseTheNamListNotTheCloneList() {
        // Real pedal: Sound Clone list and NAM list are different (0x07000003 vs 0x08000003).
        val clones = listOf("DREAM CLEAN")
        val nams = listOf("BetterCallSaul", "BlackTea")
        assertEquals("BlackTea", UserModels.displayName(0x10000001, "NAM Slot 2", emptyList(), clones, nams))
        assertEquals("NAM Slot 3", UserModels.displayName(0x10000002, "NAM Slot 3", emptyList(), clones, nams))
        assertEquals("DREAM CLEAN", UserModels.displayName(0x0F000000, "Sound Clone 1", emptyList(), clones, nams))
    }

    @Test fun parsesNamNamesLikeTheRealPedal() {
        val data = ByteArray(540) { 0xFF.toByte() }
        "BetterCallSaul".toByteArray().copyInto(data, 0); data[14] = 0
        "BlackTea".toByteArray().copyInto(data, 17); data[25] = 0
        val names = Commands.parseNamNames(data)
        assertEquals(30, names.size)
        assertEquals("BetterCallSaul", names[0])
        assertEquals("BlackTea", names[1])
        assertEquals("NAM 3", names[2])
    }

    @Test fun namRenameAndDeleteFramesCarryTheSlot() {
        fun decode(f: List<ByteArray>) = Reassembler().let { rs -> f.mapNotNull { rs.feed(it) }.single() }
        val r = decode(Commands.renameNam(1, "ZZNam"))
        assertEquals(Commands.NAM_RENAME, r.cmd)
        assertEquals(1, r.u32(0))
        assertEquals("ZZNam", Commands.cString(r.data, 4, 16))
        assertEquals(Commands.NAM_DELETE, decode(Commands.deleteNam(2)).cmd)
    }

    @Test fun renameAndDeleteFramesCarryThePedalAddress() {
        fun decode(f: List<ByteArray>) = Reassembler().let { rs -> f.mapNotNull { rs.feed(it) }.single() }
        val rename = decode(Commands.renameUserIr(3, "Novo"))
        assertEquals(Commands.IR_RENAME, rename.cmd)
        assertEquals(33, rename.u32(0))
        assertEquals("Novo", Commands.cString(rename.data, 4, 32))
        val del = decode(Commands.deleteUserIr(0))
        assertEquals(30, del.u32(0))
        val tone = decode(Commands.renameTone(2, "Clone A"))
        assertEquals(Commands.TONE_RENAME, tone.cmd)
        assertEquals(2, tone.u32(0))
        assertEquals("Clone A", Commands.cString(tone.data, 4, 16))
        assertEquals(1, decode(Commands.deleteTone(1)).u32(0))
    }

    @Test fun catalogPlaceholdersMatchTheCodeRanges() {
        val catalog = AlgCatalog.parse(File("src/main/assets/alg.json").readText())
        val userIrs = catalog.all().filter { it.name.startsWith("User IR") }
        assertEquals(UserModels.IR_USER_COUNT, userIrs.size)
        userIrs.forEach { assertEquals(UserModels.Kind.IR, UserModels.kindOf(it.code)) }
        catalog.all().filter { it.module == "CLONE" }.forEach { assertEquals(UserModels.Kind.CLONE, UserModels.kindOf(it.code)) }
        catalog.all().filter { it.module == "NAM" }.forEach { assertEquals(UserModels.Kind.NAM, UserModels.kindOf(it.code)) }
        assertEquals(30, catalog.all().count { it.module == "CLONE" })
        assertEquals(30, catalog.all().count { it.module == "NAM" })
    }
}

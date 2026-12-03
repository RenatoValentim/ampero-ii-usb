package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.domain.*
import com.renatovalentim.amperousb.data.AlgCatalog

/**
 * What the patch editor screens need from the app: data lookups and edit commands. AmperoViewModel is the
 * real one (it talks to the pedal); screenshot tests pass a fake, so the editor can be drawn without USB.
 */
interface EditorHost {
    val catalog: AlgCatalog
    fun nameOf(s: UiState, code: Int): String
    fun shownBpm(s: UiState): Int?
    fun toast(msg: String?)
    fun reconnect()
    fun next()
    fun previous()
    fun selectPatch(index: Int)
    fun savePatch(index: Int, name: String)
    fun renamePatch(index: Int, name: String)
    fun setStyle(index: Int, style: String)
    fun copyPatch(dst: Int, src: Int)
    fun deletePatch(index: Int)
    fun selectScene(scene: Int)
    fun renameScene(scene: Int, name: String)
    fun setPatchVolume(v: Int)
    fun setPatchBpm(v: Int)
    fun selectPos(pos: Int?)
    fun toggleSlot(slot: Int)
    fun setParam(slot: Int, id: Int, value: Float)
    fun clearPos(pos: Int)
    fun moveBlock(from: Int, to: Int)
    fun copyBlock(pos: Int)
    fun pasteBlock(pos: Int)
    fun applyTemplate(id: Int)
    fun requestTemplates(): Boolean
    fun saveUserTemplate(slot: Int, name: String)
    fun setRouteInput(chain: Int, source: Int)
    fun setRouteOutput(chain: Int, dest: Int)
    fun setRouteInputParam(chain: Int, param: Int, value: Float)
    fun setRouteOutputParam(chain: Int, param: Int, value: Float)
    fun setSplitNode(addr: Int)
    fun setMixNode(addr: Int)
    fun setSplitMode(mode: Int)
    fun setSplitParam(i: Int, v: Float)
    fun setMixParam(i: Int, v: Float)
}

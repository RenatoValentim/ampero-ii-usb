package com.renatovalentim.amperousb.domain

import com.renatovalentim.amperousb.cloud.Http
import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.protocol.PresetDump
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * The app core, wired: every use case over one shared [AppCore]. Plain Kotlin, built by the ViewModel with
 * the Android adapters and by the tests with fakes.
 */
class AmperoApp(
    pedal: PedalPort,
    main: Scheduler,
    worker: Worker,
    settings: Settings,
    catalog: AlgCatalog,
    http: Http,
    now: () -> Long = System::currentTimeMillis,
) {
    val core: AppCore = AppCore(pedal, main, worker, settings, catalog, now)
    val state: StateFlow<UiState> get() = core.state

    val patches: Patches = Patches(core)
    val editor: PatchEditor = PatchEditor(core)
    val controls: PatchControls = PatchControls(core)
    val routing: RoutingEditor = RoutingEditor(core)
    /** No user model is replaced or deleted under a block that is running it (that hangs the pedal). */
    val modelGuard: ModelSlotGuard = ModelSlotGuard(core)
    val models: UserModelLibrary = UserModelLibrary(core, modelGuard)
    val settings: DeviceSettings = DeviceSettings(core)
    val irAudition: IrAudition = IrAudition(core, models, modelGuard)
    val tone3000: Tone3000Flow = Tone3000Flow(core, models, editor, http, modelGuard, irAudition)
    /** Inbound port: the pedal connection reports here. */
    val session: PedalSession = PedalSession(core, patches, models, tone3000)

    /** Startup before any pedal: saved choices, language, and the empty patch to edit offline. */
    fun start(offlinePatch: PresetDump?) {
        core.settings.remove(com.renatovalentim.amperousb.data.DeviceSession.LEGACY_KEY) // old cache had no device
        core.state.update { it.copy(perBank = core.settings.getInt("perBank", 4)) }
        settings.refreshLang()
        core.state.update { it.copy(preset = offlinePatch) } // usable before any pedal is connected
    }

    /** Nothing runs or posts after this (pending delayed sends are dropped). */
    fun close() = core.close()
}

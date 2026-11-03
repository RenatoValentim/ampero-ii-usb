package com.renatovalentim.amperousb.i18n

import java.util.Locale

/** App languages. English is the fallback for any phone language other than Portuguese. */
enum class Lang(val tag: String, val label: String) { EN("en", "English"), PT("pt", "Português (Brasil)") }

/** User choice in the My screen: follow the phone, or force a language. */
enum class LangChoice { AUTO, EN, PT }

/**
 * Translations live here instead of strings.xml because many messages come from the protocol layer
 * (plain Kotlin, no Android Context). Android does not translate anything by itself: it only picks a
 * resource file by locale, so the texts must be written for each language either way.
 *
 * The source is written in Portuguese (gettext style: the Portuguese text is the key) and [EN] holds the
 * English text; a missing key falls back to the key itself, and a unit test checks that every
 * tr()/trf() literal in the source has an English entry.
 */
object I18n {
    @Volatile var lang: Lang = Lang.EN

    /** Language of the phone: Portuguese for any "pt" locale, English otherwise. */
    fun detect(locale: Locale): Lang = if (locale.language.equals("pt", ignoreCase = true)) Lang.PT else Lang.EN

    fun resolve(choice: LangChoice, phone: Locale): Lang = when (choice) {
        LangChoice.AUTO -> detect(phone)
        LangChoice.EN -> Lang.EN
        LangChoice.PT -> Lang.PT
    }

    fun text(pt: String, l: Lang = lang): String = if (l == Lang.PT) pt else EN[pt] ?: pt

    val EN: Map<String, String> = mapOf(
        "Resposta inválida do TONE3000" to "Invalid response from TONE3000",
        "Login no TONE3000 falhou" to "TONE3000 sign-in failed",
        "Esse tom não tem modelo A2 (a Ampero só roda o NAM leve do A2)" to "This tone has no A2 model (the Ampero only runs the light A2 NAM)",
        "Arquivo grande demais" to "File too large",
        "Login no TONE3000 falhou (%d)" to "TONE3000 sign-in failed (%d)",
        "Não foi possível listar os modelos (%d)" to "Could not list the models (%d)",
        "Download do modelo falhou (%d)" to "Model download failed (%d)",
        "Arquivo muito pequeno" to "File too small",
        "Não é um arquivo WAV" to "Not a WAV file",
        "Cabeçalho incompleto" to "Incomplete header",
        "Sem dados de áudio" to "No audio data",
        "Só PCM é suportado" to "Only PCM is supported",
        "Precisa ser 24 bits (é %d)" to "Must be 24-bit (it is %d)",
        "Canais inválidos" to "Invalid channels",
        "Arquivo sem amostras" to "File has no samples",
        "Arquivo NAM pequeno demais" to "NAM file too small",
        "Arquivo NAM grande demais para a pedaleira (use um modelo leve)" to "NAM file too large for the pedal (use a light model)",
        "Não é um modelo NAM da pedaleira (esperado .bman)" to "Not a pedal NAM model (.bman expected)",
        "Arquivo .nam inválido" to "Invalid .nam file",
        "Arquivo .nam sem configuração" to ".nam file has no configuration",
        "Arquivo .nam sem pesos" to ".nam file has no weights",
        "Modelo não suportado: a Ampero só aceita NAM leve (A2 do TONE3000)" to "Unsupported model: the Ampero only takes light NAM (TONE3000 A2)",
        "Taxa de amostragem inválida" to "Invalid sample rate",
        "Peso inválido no arquivo .nam" to "Invalid weight in the .nam file",
        "Arquivo .nam sem submodelos" to ".nam file has no submodels",
        "Arquivo pequeno demais para ser um Sound Clone" to "File too small to be a Sound Clone",
        "Não é um arquivo de Sound Clone" to "Not a Sound Clone file",
        "Arquivo de Sound Clone truncado" to "Truncated Sound Clone file",
        "Arquivo de Sound Clone corrompido (CRC)" to "Corrupted Sound Clone file (CRC)",
        "Tamanho do Sound Clone inconsistente" to "Inconsistent Sound Clone size",
        "Sound Clone de outra plataforma (grande demais)" to "Sound Clone from another platform (too large)",
        "Ampero desconectada" to "Ampero disconnected",
        "Erro ao enviar: %s" to "Send error: %s",
        "Abrindo %s…" to "Opening %s…",
        "Falha ao abrir o dispositivo" to "Could not open the device",
        "Portas MIDI indisponíveis (outro app usando a Ampero?)" to "MIDI ports unavailable (another app using the Ampero?)",
        "Conectado: %s" to "Connected: %s",
        "Patch salvo em %s" to "Patch saved to %s",
        "Troque de efeito na Cena 1" to "Change effects in Scene 1",
        "Máximo de 2 blocos IR/Clone por patch" to "Up to 2 IR/Clone blocks per patch",
        "Remova blocos na Cena 1" to "Remove blocks in Scene 1",
        "Bloco copiado" to "Block copied",
        "Cole blocos na Cena 1" to "Paste blocks in Scene 1",
        "Mude o routing na Cena 1" to "Change the routing in Scene 1",
        "Seleção no TONE3000 cancelada" to "TONE3000 selection canceled",
        "Ouvir capturas · slot NAM %d" to "Try captures · NAM slot %d",
        "Toque numa captura para carregar e tocar com ela. O patch atual usa o slot sem ser salvo." to "Tap a capture to load it and play through it. The current patch uses the slot without being saved.",
        "Usar esta" to "Use this one",
        "Slot NAM restaurado" to "NAM slot restored",
        "NAM \"%s\" salvo no slot %d" to "NAM \"%s\" saved to slot %d",
        "Abra um patch para ouvir a captura" to "Open a patch to hear the capture",
        "Sem posição livre no patch para um bloco NAM" to "No free position in the patch for a NAM block",
        "Não foi possível ler o NAM atual do slot; nada foi alterado" to "Could not read the slot's current NAM; nothing was changed",
        "Resposta do TONE3000 não confere; tente de novo" to "TONE3000 response does not match; try again",
        "nenhum tom escolhido" to "no tone selected",
        "Baixando do TONE3000…" to "Downloading from TONE3000…",
        "NAM \"%s\" enviado para o slot %d" to "NAM \"%s\" sent to slot %d",
        "Sem conexão com o TONE3000" to "No connection to TONE3000",
        "Arquivo inválido" to "Invalid file",
        "Pedaleira desconectada" to "Pedal disconnected",
        "Efeito 0x%08X" to "Effect 0x%08X",
        "Restaurando padrão de fábrica…" to "Restoring factory defaults…",
        "Cancelar" to "Cancel",
        "Até %d caracteres" to "Up to %d characters",
        "De %s a %s" to "From %s to %s",
        "Ampero não conectada — ligue o cabo OTG" to "Ampero not connected — plug in the OTG cable",
        "Procurar" to "Search",
        "Renomear" to "Rename",
        "Salvar como…" to "Save as…",
        "Copiar para…" to "Copy to…",
        "Estilo" to "Style",
        "Apagar patch" to "Delete patch",
        "Recarregar" to "Reload",
        "Renomear %s" to "Rename %s",
        "Copiar para" to "Copy to",
        "Apagar %s \"%s\"? Ele ficará vazio (Empty)." to "Delete %s \"%s\"? It will become empty (Empty).",
        "Apagar" to "Delete",
        "Isto substitui o patch que está nesse número." to "This replaces the patch at that number.",
        "Carregando patch…" to "Loading patch…",
        "Conecte a Ampero para ver a cadeia de efeitos." to "Connect the Ampero to see the effect chain.",
        "Scene %d — nome" to "Scene %d — name",
        "Salvar aqui" to "Save here",
        "Fechar" to "Close",
        "Salvar routing atual como modelo %d" to "Save current routing as template %d",
        "Desligar" to "Turn off",
        "Ligar" to "Turn on",
        "Copiar" to "Copy",
        "Colar" to "Paste",
        "Excluir" to "Delete",
        "Segure e arraste para mover" to "Hold and drag to move",
        "Sem parâmetros conhecidos para este efeito." to "No known parameters for this effect.",
        "%s vazio — escolher efeito" to "%s empty — choose effect",
        "Adicione efeitos na Cena 1" to "Add effects in Scene 1",
        "Adicionar Split (A → B)" to "Add Split (A → B)",
        "Posição do Split" to "Split position",
        "Remover Split" to "Remove Split",
        "Inverte a fase da cadeia B" to "Inverts the phase of chain B",
        "Posição do Mix" to "Mix position",
        "Remover Mix" to "Remove Mix",
        "Adicionar Mix (B → A)" to "Add Mix (B → A)",
        "Routing só pode ser editado na Cena 1." to "Routing can only be edited in Scene 1.",
        "antes de A1" to "before A1",
        "após A%d" to "after A%d",
        "Conecte a Ampero para ler e alterar as configurações." to "Connect the Ampero to read and change the settings.",
        "Phantom power para a entrada combo (microfone)" to "Phantom power for the combo input (microphone)",
        "Escolhe a caixa automaticamente ao trocar de amplificador" to "Picks the cab automatically when the amp changes",
        "Usa o mesmo BPM em todos os patches" to "Uses the same BPM in every patch",
        "Restaurar EQ padrão" to "Restore default EQ",
        "Voltar o EQ global para o padrão?" to "Reset the global EQ to default?",
        "Restaurar" to "Restore",
        "Nome" to "Name",
        "Volta as configurações globais ao padrão de fábrica." to "Resets the global settings to factory defaults.",
        "Substitui TODOS os patches pelos de fábrica. Os seus patches serão perdidos." to "Replaces ALL patches with the factory ones. Your patches will be lost.",
        "Apaga tudo (globais, patches, IRs, clones) e volta ao estado de fábrica." to "Erases everything (globals, patches, IRs, clones) and returns to factory state.",
        "Deseja continuar?" to "Continue?",
        "Continuar" to "Continue",
        "Tem certeza?" to "Are you sure?",
        "Esta ação não pode ser desfeita." to "This cannot be undone.",
        "Não foi possível ler o arquivo (ou é grande demais)" to "Could not read the file (or it is too large)",
        "Clone enviado para o slot %d" to "Clone sent to slot %d",
        "NAM enviado para o slot %d" to "NAM sent to slot %d",
        "IR enviado para o slot %d" to "IR sent to slot %d",
        "Arquivo salvo (%s)" to "File saved (%s)",
        "Não foi possível salvar o arquivo" to "Could not save the file",
        "Importe arquivos de Sound Clone (.clo / .tone) exportados pelo editor." to "Import Sound Clone files (.clo / .tone) exported by the editor.",
        "Carregando…" to "Loading…",
        "Conecte a Ampero." to "Connect the Ampero.",
        "Importar Sound Clone" to "Import Sound Clone",
        "Toque num slot para buscar um tom no TONE3000 ou importar um .nam (A2) do celular; o app converte para o modelo leve que a Ampero roda. Também aceita .bman exportado daqui." to "Tap a slot to find a tone on TONE3000 or import a .nam (A2) from the phone; the app converts it to the light model the Ampero runs. A .bman exported here also works.",
        "Chave pública do TONE3000" to "TONE3000 public key",
        "definir" to "set",
        "Importar NAM (.nam leve)" to "Import NAM (light .nam)",
        "Nenhum navegador instalado" to "No browser installed",
        "Importe arquivos WAV (mono, 44,1 kHz, 24 bits). Toque em um slot para enviar." to "Import WAV files (mono, 44.1 kHz, 24-bit). Tap a slot to send.",
        "Importar WAV" to "Import WAV",
        "Chave pública do TONE3000 (tone3000.com/settings)" to "TONE3000 public key (tone3000.com/settings)",
        "Renomear %s %d" to "Rename %s %d",
        "Apagar %s %d da pedaleira? Blocos que o usam ficarão mudos." to "Delete %s %d from the pedal? Blocks using it will go silent.",
        "Buscar no TONE3000" to "Find on TONE3000",
        "Exportar" to "Export",
        "Segure um efeito da lista para ver os detalhes" to "Hold an effect in the list to see its details",
        "Baseado em" to "Based on",
        "Controles" to "Controls",
        "liga/desliga" to "on/off",
        "%s a %s (padrão %s)" to "%s to %s (default %s)",
        "Nomes de fabricantes e produtos são marcas de seus respectivos donos e servem só para identificar o timbre de referência." to "Manufacturer and product names are trademarks of their owners and are used only to identify the reference tone.",
        "Atualizar" to "Refresh",
        "Carregando lista…" to "Loading list…",
        "Conecte a Ampero para ver os patches." to "Connect the Ampero to see the patches.",
        "Mover para…" to "Move to…",
        "Copiar \"%s\" para" to "Copy \"%s\" to",
        "Mover \"%s\" para" to "Move \"%s\" to",
        "Apagar %s \"%s\"?" to "Delete %s \"%s\"?",
        "Conta Hotone" to "Hotone account",
        "O acervo online da Hotone (download de patches da comunidade) usa a conta e os servidores deles e não está disponível neste app. Aqui você gerencia tudo o que já está na sua Ampero." to "Hotone's online library (community patch downloads) uses their account and servers and is not available in this app. Here you manage everything already on your Ampero.",
        "Dispositivo" to "Device",
        "não conectado" to "not connected",
        "Conexão" to "Connection",
        "Patches por banco" to "Patches per bank",
        "Procurar Ampero" to "Find Ampero",
        "Limpar log" to "Clear log",
        "Log de comunicação" to "Communication log",
        "Idioma" to "Language",
        "Sem pedaleira: as mudanças ficam só no app." to "No pedal: changes stay in the app only.",
        "Automático" to "Automatic",
        "Função" to "Function",
        "Para" to "To",
        "Para %d" to "To %d",
        "Mensagens enviadas ao carregar este patch" to "Messages sent when this patch loads",
        "Desliga o efeito com o pedal parado no início" to "Turns the effect off with the pedal resting at the start",
    )
}

/** Text in the current language; [pt] is the Portuguese original and the lookup key. */
fun tr(pt: String): String = I18n.text(pt)

/** Formatted text in the current language (String.format with Locale.ROOT so digits never change). */
fun trf(pt: String, vararg args: Any?): String = String.format(Locale.ROOT, I18n.text(pt), *args)

# Protocolo Hotone Ampero II: o que o APK revelou

Fonte: *Ampero II Stage APP for Android V1.2.2* (`com.hotoneaudio.amperostage`), analisado com jadx (Java), Blutter (Dart AOT, Dart 3.3.4) e desmontagem ARM64 de `lib5868USB.so`.
Status: **estrutura confirmada no binário; valores de cabeçalho e ordem exata dos bytes ainda precisam ser confirmados na captura USB da Ampero II (MP-350).**

## 1. Arquitetura do app

| Camada | Onde | O que faz |
|---|---|---|
| UI / modelo | Dart, `package:mp350/...` | Telas, presets, cenas, slots |
| Sessão / comandos | `bluetooth/commProcess.dart` | `requestData(cmd)` (leitura) e `sendData(cmd, data)` (escrita), fila com espera de resposta |
| Transporte | `bluetooth/trans.dart` | Monta o TLV, comprime com LZO, fragmenta em SysEx (`MSG_MIDI`), retransmite |
| Enlace | `flutter_blue` (BLE) | Serviço BLE-MIDI **padrão** `03B80E5A-…`, característica `7772E5DB-…` |
| Nativo | `lib5868USB.so` (JUCE 6.0.8) | No Android só é usado para compressão LZO, conversão NAM e bateria. Contém também a pilha MIDI do **editor de desktop** (`HTDevice`, `HTMIDIManager`) |

- O projeto Flutter se chama internamente **`mp350`** (o código da sua Ampero II), e há uma classe vazia `com.hotoneaudio.mp350.MainActivity`.
- **Por que o app não viu sua Ampero pelo USB:** o app Android só procura dispositivos BLE. Não existe caminho USB no código Dart. O transporte é MIDI puro, então trocar BLE por USB-MIDI (`android.media.midi`) é viável.

## 2. Framing A: `MSG_MIDI` (usado pelo app mobile)

```
F0 | 21 25 | 'M' 'P' | serId | resv | moduleCode | transType | lenL lenH | offL offH | nibbles… | F7
```

```python
@dataclass
class FrameA:
    ser_id: int       # identificador de sessão (valor a confirmar)
    resv: int         # sempre 0
    module_code: int  # vem do comando (cmd >> 16, a confirmar)
    trans_type: int   # dados / ACK / pedido de retransmissão (valores a confirmar)
    total_len: int    # lenL | lenH << 7: tamanho total do payload
    offset: int       # offL | offH << 7: posição deste fragmento
    chunk: bytes      # cada byte enviado como (nibble alto, nibble baixo)
```

No BLE, um byte `0x80` (timestamp BLE-MIDI) aparece antes do `F7`. Esse byte não existe no USB-MIDI.

### Payload (reunido pelos offsets): TLV

```python
cmd_code: int   # u32 little-endian
data_len: int   # u32 little-endian (tamanho de data, já comprimido)
data: bytes     # LZO1X-1 (minilzo)
```

Inteiros dentro de `data` são little-endian (`CoverIntToList`: `(v >> 8*i) & 0xFF`).

## 3. Framing B: `HTDevice` (nativo, mesma base de código do editor de desktop)

```
F0 | nibbles( crc8 | total | index | len | data[len ≤ 19] ) | F7
```
- `crc8`: polinômio 0x07, init 0, calculado com o byte de CRC zerado.
- Payload reunido: `[addr, cmd, data…]`; `data` comprimido com LZO quando o dispositivo pede (exceto cmd `0x30`).
- Heartbeat: um MIDI Clock (`F8`) avulso.
- A porta MIDI é aberta pelo **nome exato** (`equalsIgnoreCase`).

O decodificador entende os dois framings. A captura vai mostrar qual deles a MP-350 usa no USB.

## 4. Comandos (CmdCode, u32)

Formato: `módulo << 24 | grupo << 16 | operação`. Leituras usam `requestData`; escritas usam `sendData`.

| Código | Ação | Fase 1? |
|---|---|---|
| `0x01000000` | **Trocar patch** (dado = índice 0..299) | ✅ |
| `0x00090000` | Ler índice do patch atual | ✅ |
| `0x01080000` | Ler lista de presets (nomes) | ✅ |
| `0x03000001` | Trocar/ler cena atual | ✅ |
| `0x01090004` | **Ligar/desligar efeito** (estado do slot na cena, `int8Array`) | ✅ |
| `0x01040003` | **Mudar parâmetro** (giro de knob) | ✅ |
| `0x01040002` | Trocar algoritmo (modelo) de um slot | Fase 2 |
| `0x01040001` | Reordenar cadeia | Fase 2 |
| `0x01090001` / `0x01090002` | Volume / BPM do patch | Fase 2 |
| `0x01060002` / `0x01060003` | Pedal de expressão: alvo/parâmetro / faixa | Fase 2 |
| `0x05000000` / `0x05000001` / `0x05000004` | Salvar / apagar / reordenar preset | Fase 2 |
| `0x01000001` | Exportar/importar preset por índice | Fase 2 |
| `0x03000005` | Versão do firmware | ✅ |
| `0x04000000..03` | IRs: importar / apagar / renomear / listar | Fase 2 |
| `0x07000000..03` | Sound Clone: importar/exportar / apagar / renomear / listar | Fase 2 |
| `0x08000000..03` | NAM: importar / apagar / renomear / listar | Fase 2 |
| `0x0003000x` | EQ global | Fase 2 |
| `0x000A000x` | Bateria (sync, volume, BPM, estilo, play) | Fase 2 |

A tabela completa está em `ampero_proto/protocol.py`.

## 5. O que a captura USB precisa confirmar

1. Se a MP-350 aparece como **USB-MIDI padrão** e com que nome.
2. Qual framing (A ou B) o editor de desktop usa.
3. Valores reais de `serId`, `moduleCode` e `transType`, e o formato do ACK.
4. Tamanho do índice em `0x01000000` (2 ou 4 bytes) e o layout de `0x01040003` (slot, parâmetro, valor).
5. Sequência de conexão (handshake inicial e leitura de firmware).

## 6. Confirmado na captura USB (17/10/2026, Ampero II MP-350, editor de desktop)

- Porta USB-MIDI padrão: `Ampero II MIDI 0` (entrada) e `Ampero II MIDI 1` (saída).
- Usa o **framing A** (`F0 21 25 'M' 'P' …`). O framing B não aparece.
- Cabeçalho real: `ser=00 resv=00 | byte6 | trans | lenL lenH offL offH`
  - `trans`: `0x11` = pedido (a pedaleira responde com o mesmo CmdCode), `0x12` = set/notificação.
  - `byte6` (PC → pedaleira) = **soma dos nibbles & 0x7F** (checksum). A pedaleira manda 0, 1 ou 3.
- O montador `build_frame_a` reproduz **byte a byte** os quadros do editor.

| Ação | Mensagem |
|---|---|
| Trocar patch (PC) | `0x00090000` trans 0x12, `u32 índice` (149 = "RUBY CRUNCH WP"); o editor depois pede `0x01000000` trans 0x11 com o índice e recebe o preset completo (~6,4 KB) |
| Trocar patch (pedaleira/Chocolate) | a pedaleira **empurra** `0x01000000` com o preset completo |
| Mudar parâmetro | `0x01040003` trans 0x12, `u16 slot, u16 param, f32 valor` (gain do slot 0 = param 0, de 0 a 100; chaves = 0.0/1.0) |
| Knob girado na pedaleira | a pedaleira empurra `0x01040003` com o mesmo layout |
| Footswitch de efeito na pedaleira | a pedaleira empurra `0x01090004` (estados dos slots na cena) |
| Reordenar presets | `0x05000004` `u32 de, u32 para` |

Chocolate (CC no canal 1, chegando pela USB da Ampero): CC26 = patch −1, CC27 = patch +1, CC13 → `0x01090008` + `0x01060001`, CC28 → `0x00080003`.

# Ampero II USB

App Android para controlar a Hotone Ampero II (MP-350) por cabo USB-C direto (o celular vira host USB; sem Bluetooth).

- Conecta sozinho quando a Ampero é plugada (USB MIDI classe padrão via `android.media.midi`).
- Lista os 300 patches com nome, troca de patch (anterior/próximo ou tocando na lista).
- Controles: gire um knob na Ampero e ele vira um slider no app; mova o slider e a pedaleira acompanha.
- Log com todas as mensagens decodificadas.

Protocolo: veja `PROTOCOL.md`. Camadas: `protocol/` (Kotlin puro, testado contra capturas reais), `transport/` (USB MIDI), `ui/` (Compose).

Build: GitHub Actions gera o APK a cada push (aba Releases).

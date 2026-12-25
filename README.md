# Controle LG — controle remoto Android para TVs LG webOS

App nativo Android (Kotlin + Jetpack Compose) que transforma qualquer celular da família em controle remoto da Smart TV LG (webOS). **Sem servidor, sem contas, sem digitar MAC** — o celular descobre a TV na rede, pareia uma vez e controla tudo direto.

## Recursos

- **Ligar a TV pelo celular** (Wake-on-LAN automático — o MAC é aprendido da própria TV no pareamento)
- **Touchpad mágico**: arraste move o cursor na TV, toque clica, dois dedos rolam (estilo Magic Remote)
- **Controle completo**: direcionais, OK, Back, Home, QMENU, INFO, INPUT, EXIT
- **Volume ao vivo**: slider sincronizado com a TV + mute (os botões físicos do celular também funcionam com o app aberto)
- **Canais**: lista com busca, toque sintoniza
- **Apps da TV**: grid com ícones oficiais (Netflix, YouTube, Prime…), um toque lança
- **Teclado na tela**: digite no celular e o texto aparece na TV (busca do YouTube/Netflix fica rápida demais)
- **Botões coloridos** e teclas de mídia
- **Vibração** sutil nos toques
- **Atalho "Digitar na TV"**: segure o ícone do app no celular

## Como instalar (cada celular da família)

1. Copie o APK (`app/build/outputs/apk/release/controle-lg-<versão>.apk`) por WhatsApp/Drive/USB
2. No celular, abra o APK e permita "instalar de fontes desconhecidas" (Android pedirá uma vez)
3. Abra o app — ele procura a TV na rede Wi-Fi automaticamente
4. Toque na TV encontrada → **um diálogo aparece na tela da TV → aceite ("Sim")**
5. Pronto. Nas próximas vezes conecta sozinho, sem diálogo

> Importante: celular e TV precisam estar na **mesma rede Wi-Fi**.

## Para a TV LIGAR pelo celular (importante!)

O webOS só aceita acordar pela rede se o modo de espera mantiver a rede ativa:

- Na TV: **Configurações → Geral → Sistema → Configurações adicionais → Inicialização rápida (Quick Start+) = Ativado**
- Se sua TV tiver a opção **"Mobile TV On" / "Ligar via Wi-Fi"** (2017+): ative também (Configurações → Geral → Dispositivos externos / Rede, varia por modelo; em 2025+: Suporte → Configuração de controle IP → Wake on LAN)
- TV via **cabo de rede (ethernet)** acorda com mais confiabilidade que Wi-Fi

Em "desligamento profundo" (deep sleep, ex.: após ficar muito tempo sem energia) nenhuma app consegue ligar a TV pela rede — é limitação do aparelho, não do app.

## Estrutura do projeto

```
app/src/main/java/com/michelloliveira/controlelg/
  MainActivity.kt          → teclas de volume físicas + atalho do teclado
  AppViewModel.kt          → estado e ações (liga TV, comanda, descoberta)
  tv/TvClient.kt           → protocolo SSAP: WebSocket (wss:3001/ws:3000),
                             pareamento com client-key, comandos, inscrições
  tv/PointerClient.kt      → socket de ponteiro (move/click/scroll/botões)
  tv/Ssdp.kt               → descoberta da TV na rede (SSDP)
  tv/Wol.kt                → Wake-on-LAN (magic packet)
  data/TvRepository.kt     → IP, chave de pareamento, MAC (SharedPreferences)
  ui/…                     → telas Compose (Controle, Apps, Canais, Ajustes)
app/src/main/assets/pairing.json → manifest de pareamento assinado (lgtv2)
```

## Como compilar

Requisitos: JDK 17+, Android SDK (platform 35 + build-tools 35), Gradle 8.9 (use o wrapper incluído).

```bat
gradlew.bat assembleDebug
```

APK gerado em `app/build/outputs/apk/release/controle-lg-<versão>.apk`.

## Notas técnicas

- TVs 2023+ aceitam somente `wss://:3001` (TLS com certificado self-signed — o app confia); TVs antigas usam `ws://:3000`. O app tenta os dois e lembra qual funcionou.
- O pareamento usa o manifest assinado do lgtv2 (mesmo usado pelo Home Assistant). Se a TV recusar o certificado, o app pode ser ajustado para o manifest sem assinatura.
- Comandos principais: `ssap://audio/*`, `ssap://tv/*`, `ssap://media.controls/*`, `ssap://com.webos.applicationManager/*`, `ssap://com.webos.service.ime/*` (teclado), socket de ponteiro via `getPointerInputSocket`.
- Sem limite de celulares: cada um pareia uma vez e guarda sua própria chave.

## Referências

- [aiowebostv](https://github.com/home-assistant-libs/aiowebostv) (protocolo usado pelo Home Assistant)
- [lgtv2](https://github.com/hobbyquaker/lgtv2) (manifest de pareamento)
- [LG-WebOS-Remote-Control](./LG-WebOS-Remote-Control-master/) (card Home Assistant — referência visual/funcional)

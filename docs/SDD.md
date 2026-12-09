# SDD — Bluetooth Controller para iPad (MVP)

| Campo | Valor |
|---|---|
| Versão | 0.5 (MVP) |
| Data | 2026-12-09 |
| Status | Em implementação (M1–M3 implementados, M4–M5 pendentes) |

### Histórico de versões

| Versão | Mudança |
|---|---|
| 0.3 | Rascunho inicial: setas + touchpad, iPadOS 13.4+. |
| 0.4 | O iPad-alvo roda **iOS 12**, que não tem ponteiro de mouse. O touchpad saiu do MVP e foi para o backlog, e o **botão Play/Pause** (tecla de mídia) entrou no lugar dele. O descriptor ganhou a coleção Consumer Control (Report ID 3). A estrutura do projeto foi alinhada ao código. |
| 0.5 | O iPad é controlado por um **site aberto no Safari**, que só recebe eventos de teclado (`keydown`/`keyup`). A tecla de mídia não chega à página, então o botão Play/Pause passa a enviar a tecla **Espaço** pelo teclado (Report ID 1). A coleção Consumer (Report ID 3) foi removida, e o descriptor volta a ter só teclado + mouse. |

---

## 1. Visão geral

App **Android** que transforma o celular em um **controle Bluetooth para iPad**, com duas funções:

1. **Setas direcionais**: Up, Down, Left, Right.
2. **Botão Play/Pause**: envia a tecla **Espaço**, que o site de controle aberto no Safari usa para pausar e retomar.

O uso principal é controlar um **site aberto no Safari do iPad**. O site escuta eventos de teclado (`keydown`/`keyup`) e reage às setas e ao Espaço.

### 1.1 Princípio técnico

O iPad **não aceita apps de terceiros que o controlem remotamente**, mas aceita nativamente **teclados Bluetooth (perfil HID)**. Por isso, o app se apresenta ao iPad como um **dispositivo HID combinado** (teclado + mouse):

- Setas → teclas de seta do teclado HID.
- Play/Pause → tecla Espaço do teclado HID.

Para a página, o celular é indistinguível de um teclado físico: ela recebe `keydown` ao pressionar e `keyup` ao soltar.

```
┌──────────────────┐   Bluetooth Classic – perfil HID   ┌──────────────────────┐
│  Android app     │ ─────────────────────────────────► │ iPad (iOS 12+)       │
│  (teclado)       │                                    │ Safari → site        │
└──────────────────┘                                    └──────────────────────┘
```

Nada é instalado no iPad e não há hardware extra.

> **Por que não há touchpad:** o ponteiro de mouse só existe a partir do iPadOS 13.4. O iPad-alvo está travado no iOS 12, que não exibe ponteiro. O descriptor mantém a coleção de mouse (Report ID 2) reservada para um touchpad futuro, mas o app não a usa (§2.2).

### 1.2 Decisão de plataforma

| Opção | Viável? | Motivo |
|---|---|---|
| **Android (Kotlin)** | ✅ **Escolhida** | A API pública `BluetoothHidDevice` (Android 9 / API 28+) permite emular um teclado sem hardware extra. |
| iPhone (iOS) sozinho | ❌ | O iOS bloqueia apps de anunciar o serviço HID. |
| iPhone + ponte ESP32 | ⚠️ Descartada no MVP | Funciona, mas exige hardware e firmware. Fica como plano B (§10). |
| Web / PWA | ❌ | Web Bluetooth só atua como central, não como periférico. |

---

## 2. Escopo

### 2.1 Dentro do MVP

- Registrar o app como dispositivo HID (teclado + mouse) e parear com o iPad.
- Tela de conexão: status, botão "Tornar visível", lista de dispositivos pareados, reconectar.
- Tela de controle com:
  - D-pad com 4 setas (pressionar e segurar repete, e a repetição é feita pelo próprio iPad).
  - Botão Play/Pause (tecla Espaço).
- Reconexão automática ao último iPad ao abrir o app.

### 2.2 Fora do MVP (backlog)

- **Touchpad** (mover o ponteiro + toque = clique), com ajuste de sensibilidade. Exige iPadOS 13.4+. A implementação de v0.3 (`MouseController`, acumulação de deltas, throttle de 8 ms, detecção de tap) está no histórico do git (commit `a50fa44`).
- Teclas de mídia do sistema (Play/Pause ⏯, próxima/anterior, volume). Exigem uma coleção *Consumer Control* no descriptor (Usage Page `0x0C`, Play/Pause = `0xCD`) e não chegam a páginas web.
- Escolher no app qual tecla o botão Play envia.
- Scroll com dois dedos, clique direito, arrastar (drag & drop).
- Teclado de texto completo, atalhos (Cmd+Tab, Home).
- Suporte a múltiplos iPads.
- Versão iPhone (com ponte ESP32).

---

## 3. Requisitos

### 3.1 Funcionais

| ID | Requisito |
|---|---|
| RF-01 | O app deve verificar se o aparelho suporta o perfil HID Device e avisar caso não suporte. |
| RF-02 | O app deve solicitar as permissões Bluetooth necessárias. |
| RF-03 | O app deve se registrar como dispositivo HID combinado (teclado + mouse). |
| RF-04 | O app deve poder ficar visível para que o iPad o encontre em *Ajustes > Bluetooth*. |
| RF-05 | O app deve exibir o estado da conexão (desconectado, conectando, conectado a *nome*). |
| RF-06 | Ao pressionar uma seta, o app envia *key down*; ao soltar, *key up*. |
| ~~RF-07~~ | *Removido em v0.4* (movimento do touchpad; ver §2.2). |
| ~~RF-08~~ | *Removido em v0.4* (tap no touchpad = clique; ver §2.2). |
| RF-09 | O app deve tentar reconectar ao último iPad conhecido ao iniciar. |
| ~~RF-10~~ | *Removido em v0.4* (persistir a sensibilidade do touchpad). |
| RF-11 | Ao desconectar ou fechar o app, ele deve enviar *release* de todas as teclas. |
| RF-12 | Ao pressionar o botão Play/Pause, o app envia *key down* da tecla Espaço (`0x2C`); ao soltar, *key up*. |

### 3.2 Não funcionais

| ID | Requisito |
|---|---|
| RNF-01 | Latência percebida entre o toque e a reação no iPad < 50 ms. |
| ~~RNF-02~~ | *Removido em v0.4* (throttle dos relatórios de mouse; volta junto com o touchpad). |
| RNF-03 | A conexão se mantém com o app minimizado (Foreground Service). |
| RNF-04 | Mínimo Android 9 (API 28); alvo na API mais recente. No iPad, mínimo iOS 12. |
| RNF-05 | Interface utilizável com uma mão, botões ≥ 64 dp, feedback háptico nas setas e no Play/Pause. |
| RNF-06 | Tela não apaga enquanto o controle estiver aberto (`FLAG_KEEP_SCREEN_ON`). |

---

## 4. Arquitetura

```
┌──────────────────────── Android App ────────────────────────┐
│                                                              │
│  UI (Jetpack Compose)                                        │
│  ┌──────────────────┐   ┌─────────────────────────────────┐  │
│  │ ConnectionScreen │   │ ControllerScreen                │  │
│  │                  │   │  ├─ DPad (↑ ↓ ← →)              │  │
│  └────────┬─────────┘   │  └─ Play/Pause (⏯ = Espaço)     │  │
│           │             └───────────────┬─────────────────┘  │
│           ▼                             ▼                    │
│  ControllerViewModel  ──────────►  KeyboardController        │
│     (StateFlow de estado)                                    │
│           │                             │                    │
│           ▼                             ▼                    │
│  HidManager → HidService (Foreground Service, M4)            │
│     ├─ BluetoothHidDevice proxy  (registerApp/connect)       │
│     ├─ HidDescriptor (report descriptor)                     │
│     └─ sendReport                                            │
│                                                              │
└──────────────────────────────────────────────────────────────┘
```

### 4.1 Componentes

| Componente | Responsabilidade |
|---|---|
| `MainActivity` | Host do Compose, pedido de permissões, navegação entre telas. |
| `ConnectionScreen` | Status, botão "Tornar visível", lista de pareados, botão conectar. |
| `ControllerScreen` | D-pad + botão Play/Pause. |
| `ControllerViewModel` | Expõe `connectionState: StateFlow` e repassa os eventos de UI aos controllers. |
| `HidManager` | Obtém o proxy `BluetoothProfile.HID_DEVICE`, registra o app, gerencia conexão e callbacks, envia relatórios. No M4 passa a rodar dentro do `HidService` (Foreground Service). |
| `HidDescriptor` | Constante com o report descriptor (§5.2) e os formatos dos relatórios (§5.3). |
| `KeyboardController` | Traduz `Key.UP/DOWN/LEFT/RIGHT/SPACE` em relatórios de teclado, uma tecla por vez. |
| `HoldButton` | Botão que mantém a tecla pressionada enquanto o dedo está nele, com vibração curta. Usado pelo D-pad e pelo Play/Pause. |
| `SettingsStore` | DataStore com o endereço do último iPad (M4). |

### 4.2 Stack

- Kotlin, Jetpack Compose, Coroutines/Flow.
- `android.bluetooth.BluetoothHidDevice`.
- Jetpack DataStore (preferências).
- Gradle (Kotlin DSL), minSdk 28.

### 4.3 Estrutura do projeto

Pacote: `dev.ipadcontroller`.

```
bluetooth-controller/
├── app/
│   └── src/
│       ├── main/java/dev/ipadcontroller/
│       │   ├── MainActivity.kt
│       │   ├── ControllerViewModel.kt
│       │   ├── ui/
│       │   │   ├── ConnectionScreen.kt
│       │   │   ├── ControllerScreen.kt
│       │   │   └── components/
│       │   │       ├── DPad.kt
│       │   │       └── HoldButton.kt
│       │   ├── hid/
│       │   │   ├── HidManager.kt          (vira HidService.kt no M4)
│       │   │   ├── HidDescriptor.kt
│       │   │   └── KeyboardController.kt
│       │   └── data/SettingsStore.kt      (M4)
│       └── test/java/dev/ipadcontroller/hid/
│           └── KeyboardControllerTest.kt
├── docs/SDD.md
└── README.md
```

---

## 5. Protocolo HID

### 5.1 Configuração SDP e registro

```kotlin
val sdp = BluetoothHidDeviceAppSdpSettings(
    "iPad Controller",              // nome exibido no iPad
    "Arrows + Play",
    "bluetooth-controller",
    BluetoothHidDevice.SUBCLASS1_COMBO,
    HidDescriptor.BYTES
)
hidDevice.registerApp(sdp, null, null, executor, callback)
```

### 5.2 Report Descriptor (teclado ID 1 + mouse ID 2)

```
// ---- Teclado (Report ID 1) ----
0x05, 0x01,       // Usage Page (Generic Desktop)
0x09, 0x06,       // Usage (Keyboard)
0xA1, 0x01,       // Collection (Application)
0x85, 0x01,       //   Report ID (1)
0x05, 0x07,       //   Usage Page (Keyboard/Keypad)
0x19, 0xE0,       //   Usage Minimum (Left Control)
0x29, 0xE7,       //   Usage Maximum (Right GUI)
0x15, 0x00,       //   Logical Minimum (0)
0x25, 0x01,       //   Logical Maximum (1)
0x75, 0x01,       //   Report Size (1)
0x95, 0x08,       //   Report Count (8)
0x81, 0x02,       //   Input (Data,Var,Abs)   -> byte de modificadores
0x95, 0x01,       //   Report Count (1)
0x75, 0x08,       //   Report Size (8)
0x81, 0x01,       //   Input (Const)          -> byte reservado
0x95, 0x06,       //   Report Count (6)
0x75, 0x08,       //   Report Size (8)
0x15, 0x00,       //   Logical Minimum (0)
0x25, 0x65,       //   Logical Maximum (101)
0x05, 0x07,       //   Usage Page (Keyboard/Keypad)
0x19, 0x00,       //   Usage Minimum (0)
0x29, 0x65,       //   Usage Maximum (101)
0x81, 0x00,       //   Input (Data,Array)     -> até 6 teclas
0xC0,             // End Collection

// ---- Mouse (Report ID 2) — reservado para o touchpad (backlog) ----
0x05, 0x01,       // Usage Page (Generic Desktop)
0x09, 0x02,       // Usage (Mouse)
0xA1, 0x01,       // Collection (Application)
0x85, 0x02,       //   Report ID (2)
0x09, 0x01,       //   Usage (Pointer)
0xA1, 0x00,       //   Collection (Physical)
0x05, 0x09,       //     Usage Page (Buttons)
0x19, 0x01,       //     Usage Minimum (1)
0x29, 0x03,       //     Usage Maximum (3)
0x15, 0x00,       //     Logical Minimum (0)
0x25, 0x01,       //     Logical Maximum (1)
0x95, 0x03,       //     Report Count (3)
0x75, 0x01,       //     Report Size (1)
0x81, 0x02,       //     Input (Data,Var,Abs)  -> 3 botões
0x95, 0x01,       //     Report Count (1)
0x75, 0x05,       //     Report Size (5)
0x81, 0x01,       //     Input (Const)         -> padding
0x05, 0x01,       //     Usage Page (Generic Desktop)
0x09, 0x30,       //     Usage (X)
0x09, 0x31,       //     Usage (Y)
0x09, 0x38,       //     Usage (Wheel)
0x15, 0x81,       //     Logical Minimum (-127)
0x25, 0x7F,       //     Logical Maximum (127)
0x75, 0x08,       //     Report Size (8)
0x95, 0x03,       //     Report Count (3)
0x81, 0x06,       //     Input (Data,Var,Rel)
0xC0,             //   End Collection
0xC0              // End Collection
```

> O iPad guarda o descriptor no pareamento. **Qualquer mudança neste descriptor exige esquecer o dispositivo no iPad e parear de novo.**

### 5.3 Formato dos relatórios

`hidDevice.sendReport(device, reportId, data)`: o `data` **não** inclui o Report ID.

**Teclado (ID 1, 8 bytes):** `[modificadores, 0x00, k1, k2, k3, k4, k5, k6]`

| Tecla | HID Usage |
|---|---|
| → Right | `0x4F` |
| ← Left | `0x50` |
| ↓ Down | `0x51` |
| ↑ Up | `0x52` |
| ⏯ Play/Pause → Espaço | `0x2C` |

- Pressionar ↑: `[0,0,0x52,0,0,0,0,0]`
- Pressionar ⏯: `[0,0,0x2C,0,0,0,0,0]`
- Soltar: `[0,0,0,0,0,0,0,0]`

No navegador, essas teclas chegam como:

| Botão | `event.key` | `event.code` | `event.keyCode` (legado) |
|---|---|---|---|
| → | `ArrowRight` | `ArrowRight` | 39 |
| ← | `ArrowLeft` | `ArrowLeft` | 37 |
| ↓ | `ArrowDown` | `ArrowDown` | 40 |
| ↑ | `ArrowUp` | `ArrowUp` | 38 |
| ⏯ | `" "` | `Space` | 32 |

**Mouse (ID 2, 4 bytes):** `[botões, dx, dy, wheel]`. Reservado; não é enviado no MVP.

---

## 6. Comportamento das funcionalidades

### 6.1 Setas

- `ACTION_DOWN` no botão → envia *key down* + vibração curta.
- `ACTION_UP` / `ACTION_CANCEL` → envia *key up*.
- Segurar o botão mantém a tecla pressionada; **a repetição é feita pelo iPad**, não pelo app.
- Uma tecla por vez no MVP (setas e Espaço): uma nova tecla substitui a anterior, e soltar uma tecla já substituída não envia nada.

### 6.2 Play/Pause

- `ACTION_DOWN` → envia *key down* de Espaço (`0x2C`) + vibração curta.
- `ACTION_UP` / `ACTION_CANCEL` → envia *key up*.
- Segurar o botão mantém Espaço pressionado, e o iPad repete a tecla. Para play/pause, um toque curto basta.
- O site recebe `keydown`/`keyup` com `key === " "` / `code === "Space"`. Ele deve chamar `preventDefault()` no Espaço; sem isso, o Safari também rola a página.
- A tecla vai para a página que estiver com o foco. Se um campo de texto ou a barra de endereço estiver focado, o Espaço vira um caractere digitado.

---

## 7. Fluxos

### 7.1 Primeiro pareamento

1. O usuário abre o app → o app pede permissões (`BLUETOOTH_CONNECT` e `BLUETOOTH_ADVERTISE` no Android 12+) e, se preciso, que o Bluetooth seja ligado.
2. O app obtém o proxy HID e chama `registerApp` → status "Pronto".
3. O usuário toca em **"Tornar visível"** → `ACTION_REQUEST_DISCOVERABLE` (120 s).
4. No iPad: *Ajustes > Bluetooth* → tocar em "iPad Controller".
5. `onConnectionStateChanged(CONNECTED)` → o app abre a tela de controle (e, a partir do M4, salva o endereço do iPad).

### 7.2 Reconexão (M4)

1. O app inicia → registra o HID → `onAppStatusChanged(registered = true)`.
2. Se houver um endereço salvo e o dispositivo estiver pareado → `hidDevice.connect(device)`.
3. Se falhar → mostra a tela de conexão com o botão "Reconectar".

### 7.3 Estados de conexão

```
UNSUPPORTED      (aparelho sem HID Device)
NO_PERMISSION
REGISTERING  →  READY  →  CONNECTING  →  CONNECTED
                  ▲                          │
                  └──────── DISCONNECTED ◄───┘
```

- `DISCONNECTED` é a transição de volta para `READY`, não um estado exibido.
- Bluetooth desligado e registro HID recusado (por exemplo, outro app usando o perfil) ficam em `REGISTERING` com uma mensagem explicando.
- Se o proxy HID não responder em 5 s, o estado vira `UNSUPPORTED`. Alguns fabricantes aceitam o pedido mas nunca ligam o serviço.

---

## 8. Interface (wireframe)

```
┌───────────────────────────────┐
│ ● Conectado: iPad de Ana      │
├───────────────────────────────┤
│                               │
│             [ ↑ ]             │
│       [ ← ]       [ → ]       │
│             [ ↓ ]             │
│                               │
│             ( ⏯ )             │
│                               │
└───────────────────────────────┘
```

Orientação retrato. Teclas do D-pad com 88 dp e botão Play/Pause redondo com 96 dp, centralizados na tela.

---

## 9. Permissões e manifesto

```xml
<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30"/>
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30"/>
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT"/>
<uses-permission android:name="android.permission.BLUETOOTH_ADVERTISE"/>
<uses-permission android:name="android.permission.VIBRATE"/>
<!-- M4 -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE"/>
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-feature android:name="android.hardware.bluetooth" android:required="true"/>

<!-- M4 -->
<service android:name=".hid.HidService"
         android:foregroundServiceType="connectedDevice"
         android:exported="false"/>
```

---

## 10. Riscos e mitigações

| Risco | Impacto | Mitigação |
|---|---|---|
| Alguns fabricantes Android desabilitam o perfil HID Device. | O app não funciona no aparelho. | Checar `getProfileProxy(HID_DEVICE)` no início e exibir o estado `UNSUPPORTED`. Validar no M1 com o aparelho-alvo; testar Samsung, Motorola, Xiaomi e Pixel. Plano B: ponte ESP32 (BLE HID). |
| O iPad-alvo roda iOS 12, sem ponteiro de mouse. | Touchpad inviável. | Touchpad removido do MVP (§2.2); Play/Pause no lugar. Rever se o iPad for atualizado para iPadOS 13.4+. |
| O site não recebe as teclas (foco em outro elemento, campo de texto ou barra de endereço). | Setas e Play "não fazem nada" no site. | Tocar na área do site antes de usar o controle. O site deve escutar `keydown` em `window`/`document` e não depender de um elemento focado. |
| Espaço e setas também rolam a página no Safari. | A página pula junto com o comando. | O site deve chamar `preventDefault()` nessas teclas. |
| Mudanças no report descriptor não são vistas pelo iPad já pareado. | Teclas novas "não fazem nada". | Documentar: esquecer "iPad Controller" no iPad (e o iPad no Android) e parear de novo após mudar o §5.2. |
| As setas não navegam na interface do iOS fora de apps com suporte a teclado. | As setas "não fazem nada" em algumas telas. | Documentar. No iOS 12 não existe *Acesso Total ao Teclado* (chegou no iOS 13.4), então as setas funcionam só em campos de texto e apps com suporte a teclado. |
| O iPad oculta o teclado virtual ao detectar um teclado físico. | O usuário não consegue digitar no iPad. | Documentar; botão "Desconectar" bem visível no app. |
| A conexão cai com o app em segundo plano. | O controle para de responder. | Foreground Service com notificação persistente (M4). |
| Tecla "presa" se o app fechar com uma tecla pressionada. | Repetição infinita no iPad. | RF-11: enviar *release all* em `onStop` e ao desconectar. |

---

## 11. Plano de entrega

| Marco | Entrega | Critério de pronto | Situação |
|---|---|---|---|
| M1: Spike HID | App mínimo que registra o HID e pareia com o iPad; um botão envia "seta ↓". | O iPad lista o dispositivo e a seta funciona em um app (ex.: Notas). | Implementado; teste no iPad pendente. |
| M2: Setas | D-pad completo com press/release e háptico. | As 4 setas funcionam; segurar repete. | Implementado; teste no iPad pendente. |
| M3: Play/Pause | Botão Play/Pause (envia Espaço) com háptico. Substitui o touchpad de v0.3. | No site aberto no Safari, o botão pausa e retoma. | Implementado; teste no iPad pendente. |
| M4: Conexão | Tela de conexão, estados, reconexão automática, foreground service. | Ao reabrir, o app reconecta sem passar pelos Ajustes do iPad. | Pendente. |
| M5: Polimento | Tratamento de erros, mensagem de aparelho não suportado, ícone, README, compileSdk/targetSdk na API mais recente. | Checklist (§12) passando. | Pendente. |

---

## 12. Critérios de aceite / testes manuais

- [ ] Em um aparelho sem suporte, o app exibe "Aparelho não suportado".
- [ ] O iPad encontra "iPad Controller" em *Ajustes > Bluetooth* e pareia.
- [ ] Cada seta move o cursor de texto no app Notas na direção correta.
- [ ] Segurar ↓ repete continuamente.
- [ ] No site aberto no Safari, as setas chegam como `ArrowUp/Down/Left/Right`.
- [ ] No site, ⏯ chega como `keydown`/`keyup` de `Space` e pausa/retoma.
- [ ] Fechar e reabrir o app reconecta automaticamente.
- [ ] Minimizar o app por 1 minuto não derruba a conexão.
- [ ] Fechar o app com uma seta ou ⏯ pressionado não deixa a tecla presa no iPad.

**Testes unitários:** `KeyboardController` (bytes gerados para cada tecla, inclusive Espaço; substituição de tecla; release).

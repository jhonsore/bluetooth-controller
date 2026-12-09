# SDD — Bluetooth Controller para iPad (MVP)

| Campo | Valor |
|---|---|
| Versão | 0.3 (MVP) |
| Data | 2026-12-09 |
| Status | Rascunho |

---

## 1. Visão geral

App **Android** que transforma o celular em um **controle Bluetooth para iPad**, com duas funções:

1. **Setas direcionais**: Up, Down, Left, Right.
2. **Touchpad**: uma área onde o usuário arrasta o dedo para mover o ponteiro do iPad e toca para clicar.

### 1.1 Princípio técnico

O iPad **não aceita apps de terceiros que o controlem remotamente**, mas aceita nativamente **teclados e mouses Bluetooth (perfil HID)**. Por isso, o app se apresenta ao iPad como um **dispositivo HID combinado (teclado + mouse)**:

- Setas → teclas de seta de um teclado HID.
- Touchpad → movimentos relativos e cliques de um mouse HID (o iPadOS 13.4+ exibe o ponteiro nativamente).

```
┌──────────────────┐   Bluetooth Classic – perfil HID   ┌──────────────────────┐
│  Android app     │ ─────────────────────────────────► │ iPad (iPadOS 13.4+)  │
│  (teclado+mouse) │                                    │ vê: teclado + mouse  │
└──────────────────┘                                    └──────────────────────┘
```

Nada é instalado no iPad e não há hardware extra.

### 1.2 Decisão de plataforma

| Opção | Viável? | Motivo |
|---|---|---|
| **Android (Kotlin)** | ✅ **Escolhida** | A API pública `BluetoothHidDevice` (Android 9 / API 28+) permite emular teclado/mouse sem hardware extra. |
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
  - Área de touchpad: mover o ponteiro + toque = clique esquerdo.
- Ajuste de sensibilidade do touchpad (slider).
- Reconexão automática ao último iPad ao abrir o app.

### 2.2 Fora do MVP (backlog)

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
| RF-07 | Ao arrastar o dedo no touchpad, o app envia movimento relativo do mouse, proporcional ao deslocamento × sensibilidade. |
| RF-08 | Um toque rápido no touchpad (tap) envia clique esquerdo (press + release). |
| RF-09 | O app deve tentar reconectar ao último iPad conhecido ao iniciar. |
| RF-10 | A sensibilidade do touchpad deve ser persistida localmente. |
| RF-11 | Ao desconectar ou fechar o app, ele deve enviar *release* de todas as teclas e botões. |

### 3.2 Não funcionais

| ID | Requisito |
|---|---|
| RNF-01 | Latência percebida entre o toque e o movimento do ponteiro < 50 ms. |
| RNF-02 | Relatórios de mouse limitados a ~125 Hz (1 a cada 8 ms), com deltas acumulados, para não saturar o canal. |
| RNF-03 | A conexão se mantém com o app minimizado (Foreground Service). |
| RNF-04 | Mínimo Android 9 (API 28); alvo na API mais recente. |
| RNF-05 | Interface utilizável com uma mão, botões ≥ 64 dp, feedback háptico nas setas. |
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
│  └────────┬─────────┘   │  └─ Touchpad (move + tap)       │  │
│           │             └───────────────┬─────────────────┘  │
│           ▼                             ▼                    │
│  ControllerViewModel  ──────────►  KeyboardController        │
│     (StateFlow de estado)          MouseController           │
│           │                             │                    │
│           ▼                             ▼                    │
│  HidService (Foreground Service)                             │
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
| `ControllerScreen` | D-pad + touchpad + slider de sensibilidade. |
| `ControllerViewModel` | Expõe `connectionState: StateFlow` e repassa os eventos de UI aos controllers. |
| `HidService` | Foreground service: obtém o proxy `BluetoothProfile.HID_DEVICE`, registra o app, gerencia conexão e callbacks. |
| `HidDescriptor` | Constante com o report descriptor (§5.2). |
| `KeyboardController` | Traduz `Arrow.UP/DOWN/LEFT/RIGHT` em relatórios de teclado. |
| `MouseController` | Acumula deltas, aplica sensibilidade, limita a ±127, envia com throttle e detecta tap. |
| `SettingsStore` | DataStore com a sensibilidade e o endereço do último iPad. |

### 4.2 Stack

- Kotlin, Jetpack Compose, Coroutines/Flow.
- `android.bluetooth.BluetoothHidDevice`.
- Jetpack DataStore (preferências).
- Gradle (Kotlin DSL), minSdk 28.

### 4.3 Estrutura do projeto

```
bluetooth-controller/
├── app/
│   └── src/main/java/<pacote>/
│       ├── MainActivity.kt
│       ├── ui/
│       │   ├── ConnectionScreen.kt
│       │   ├── ControllerScreen.kt
│       │   ├── components/DPad.kt
│       │   └── components/Touchpad.kt
│       ├── ControllerViewModel.kt
│       ├── hid/
│       │   ├── HidService.kt
│       │   ├── HidDescriptor.kt
│       │   ├── KeyboardController.kt
│       │   └── MouseController.kt
│       └── data/SettingsStore.kt
├── docs/SDD.md
└── README.md
```

---

## 5. Protocolo HID

### 5.1 Configuração SDP e registro

```kotlin
val sdp = BluetoothHidDeviceAppSdpSettings(
    "iPad Controller",              // nome exibido no iPad
    "Arrows + Touchpad",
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

// ---- Mouse (Report ID 2) ----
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

### 5.3 Formato dos relatórios

`hidDevice.sendReport(device, reportId, data)`: o `data` **não** inclui o Report ID.

**Teclado (ID 1, 8 bytes):** `[modificadores, 0x00, k1, k2, k3, k4, k5, k6]`

| Tecla | HID Usage |
|---|---|
| → Right | `0x4F` |
| ← Left | `0x50` |
| ↓ Down | `0x51` |
| ↑ Up | `0x52` |

- Pressionar ↑: `[0,0,0x52,0,0,0,0,0]`
- Soltar: `[0,0,0,0,0,0,0,0]`

**Mouse (ID 2, 4 bytes):** `[botões, dx, dy, wheel]`. Em `botões`, o bit0 é o botão esquerdo; `dx`, `dy` e `wheel` são int8 (−127..127).

- Mover 10 px à direita: `[0x00, 0x0A, 0x00, 0x00]`
- Clique: `[0x01,0,0,0]` seguido de `[0x00,0,0,0]`

---

## 6. Comportamento das funcionalidades

### 6.1 Setas

- `ACTION_DOWN` no botão → envia *key down* + vibração curta.
- `ACTION_UP` / `ACTION_CANCEL` → envia *key up*.
- Segurar o botão mantém a tecla pressionada; **a repetição é feita pelo iPad**, não pelo app.
- Uma seta por vez no MVP (uma nova seta substitui a anterior).

### 6.2 Touchpad

```
onPointerDown(p):   start = p, last = p, t0 = now, moved = false
onPointerMove(p):   acumulador += (p - last) * sensibilidade
                    se |p - start| > 10 px: moved = true
                    last = p
a cada 8 ms (tick): se acumulador != 0:
                       enviar em pedaços de no máx ±127 por eixo
                       manter o resto fracionário no acumulador
onPointerUp(p):     se !moved e (now - t0) < 200 ms: clique esquerdo
```

- Sensibilidade padrão 1.5, faixa 0.5–4.0.
- Movimento **relativo** (como o trackpad de um notebook), não absoluto.

---

## 7. Fluxos

### 7.1 Primeiro pareamento

1. O usuário abre o app → o app pede permissões (`BLUETOOTH_CONNECT` e `BLUETOOTH_ADVERTISE` no Android 12+).
2. O app obtém o proxy HID e chama `registerApp` → status "Pronto".
3. O usuário toca em **"Tornar visível"** → `ACTION_REQUEST_DISCOVERABLE` (120 s).
4. No iPad: *Ajustes > Bluetooth* → tocar em "iPad Controller".
5. `onConnectionStateChanged(CONNECTED)` → o app salva o endereço do iPad e abre a tela de controle.

### 7.2 Reconexão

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

---

## 8. Interface (wireframe)

```
┌───────────────────────────────┐
│ ● Conectado: iPad de Ana   ⚙  │
├───────────────────────────────┤
│                               │
│          TOUCHPAD             │
│   (arraste = mover ponteiro)  │
│   (toque = clique)            │
│                               │
│                               │
├───────────────────────────────┤
│             [ ↑ ]             │
│       [ ← ]       [ → ]       │
│             [ ↓ ]             │
├───────────────────────────────┤
│ Sensibilidade  ──●──────      │
└───────────────────────────────┘
```

Orientação retrato; o touchpad ocupa ~55% da altura.

---

## 9. Permissões e manifesto

```xml
<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30"/>
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30"/>
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT"/>
<uses-permission android:name="android.permission.BLUETOOTH_ADVERTISE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE"/>
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-permission android:name="android.permission.VIBRATE"/>
<uses-feature android:name="android.hardware.bluetooth" android:required="true"/>

<service android:name=".hid.HidService"
         android:foregroundServiceType="connectedDevice"
         android:exported="false"/>
```

---

## 10. Riscos e mitigações

| Risco | Impacto | Mitigação |
|---|---|---|
| Alguns fabricantes Android desabilitam o perfil HID Device. | O app não funciona no aparelho. | Checar `getProfileProxy(HID_DEVICE)` no início e exibir o estado `UNSUPPORTED`. Validar no M1 com o aparelho-alvo; testar Samsung, Motorola, Xiaomi e Pixel. Plano B: ponte ESP32 (BLE HID). |
| As setas não navegam na interface do iPadOS fora de apps com suporte a teclado. | As setas "não fazem nada" em algumas telas. | Documentar: ativar *Ajustes > Acessibilidade > Teclados > Acesso Total ao Teclado* para navegar no sistema todo. |
| O iPad oculta o teclado virtual ao detectar um teclado físico. | O usuário não consegue digitar no iPad. | Documentar; botão "Desconectar" bem visível no app. |
| A conexão cai com o app em segundo plano. | O controle para de responder. | Foreground Service com notificação persistente. |
| Saturação do canal com muitos relatórios de mouse. | Ponteiro travando. | Throttle de 8 ms + acumulação de deltas. |
| Tecla "presa" se o app fechar com uma seta pressionada. | Repetição infinita no iPad. | RF-11: enviar *release all* em `onStop` e ao desconectar. |

---

## 11. Plano de entrega

| Marco | Entrega | Critério de pronto |
|---|---|---|
| M1: Spike HID | App mínimo que registra o HID e pareia com o iPad; um botão envia "seta ↓". | O iPad lista o dispositivo e a seta funciona em um app (ex.: Notas). |
| M2: Setas | D-pad completo com press/release e háptico. | As 4 setas funcionam; segurar repete. |
| M3: Touchpad | Touchpad com movimento, tap-clique e slider de sensibilidade. | O ponteiro se move suavemente e o clique abre apps na tela inicial. |
| M4: Conexão | Tela de conexão, estados, reconexão automática, foreground service. | Ao reabrir, o app reconecta sem passar pelos Ajustes do iPad. |
| M5: Polimento | Tratamento de erros, mensagem de aparelho não suportado, README. | Checklist (§12) passando. |

---

## 12. Critérios de aceite / testes manuais

- [ ] Em um aparelho sem suporte, o app exibe "Aparelho não suportado".
- [ ] O iPad encontra "iPad Controller" em *Ajustes > Bluetooth* e pareia.
- [ ] Cada seta move o cursor de texto no app Notas na direção correta.
- [ ] Segurar ↓ repete continuamente.
- [ ] Arrastar no touchpad move o ponteiro do iPad na direção do dedo.
- [ ] Um toque rápido no touchpad clica (abre um app na tela inicial).
- [ ] Arrastar sem soltar não gera clique.
- [ ] Alterar a sensibilidade muda a velocidade do ponteiro e persiste após reiniciar.
- [ ] Fechar e reabrir o app reconecta automaticamente.
- [ ] Minimizar o app por 1 minuto não derruba a conexão.
- [ ] Fechar o app com uma seta pressionada não deixa a tecla presa no iPad.

**Testes unitários:** `MouseController` (divisão de deltas > 127, acumulação fracionária, detecção de tap) e `KeyboardController` (bytes gerados para cada seta).

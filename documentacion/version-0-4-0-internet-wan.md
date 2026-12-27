# 0.4.0 — Sección 2: Internet/WAN y tarjetas sin 0 falso

Método sección por sección: la sección 1 (fibra) pasó en el módem
real de Josué con **RX −16.6 dBm** confirmado en la tarjeta
(26-dic-2026). Esta versión construye la sección 2, Internet/WAN, y
corrige las tarjetas que Josué reportó mal: Internet decía «sin
conexión» y WiFi 2.4/5 GHz y Dispositivos marcaban 0, aunque el
diagnóstico de la misma lectura decía **WAN Connected**.

## Hallazgo: la tarjeta no usaba la misma lectura que el diagnóstico

- El diagnóstico imprimía `WAN Connected` desde `wanJs()`, pero
  `tablero()` calculaba `internetOk` dejando que un falso negativo
  ganara: el texto completo del panel incluye literales de scripts
  como `Disconnected`/`sin conexión`, y `salud()` marcaba
  `internetOk=false` por su sola presencia. Ese `false` pisaba el
  estado WAN real.
- Corrección: manda la variable. Prioridad de `internetOk`:
  1. `uplink_status.ConnectionStat` / token de estado de `wan_conns`.
  2. Etiquetas exactas verificadas («Estado de Internet» = On,
     «Estado del Servicio WAN» = Activo).
  3. Respaldo genérico solo si afirma conexión, nunca para negarla.
- Regla que queda: **WAN Connected nunca se muestra «sin conexión»**,
  y «sin conexión» solo aparece con estado negativo explícito
  (`Disconnected`, `Off`, `0`, `false`).

## Parser WAN desde variables JS

Evidencia del diagnóstico real: `wan_conns:arreglo[147]` posicional,
`uplink_status:objeto{ConnectionStat}`, `bras_info:arreglo[0]`.

- `ConnectionStat` manda: `Connected/Activo/On/Up/1/true` →
  Conectado; `Disconnected/Off/Down/0/false` → Sin conexión.
- Sin `ConnectionStat`, se busca un token de estado inequívoco en el
  arreglo posicional y luego campos con nombre (respaldo 0.3.3).
- Tipo: token/campo `PPPoE` o `DHCP`. Tiempo de actividad: campo con
  nombre o token con horas/minutos o `hh:mm:ss`.
- IP pública: campo con nombre o primer token IP no privada del
  arreglo. Solo se muestra en la pantalla de detalle Internet, en el
  teléfono de Josué; nunca en documentación, fixtures ni diagnóstico.
- **Gateway y DNS solo con campo nombrado.** Sin evidencia de
  posiciones concretas en el arreglo de 147, no se asignan por
  posición: sería inventar. Si faltan, la pantalla dice «sin dato».
  Para afinarlos hace falta la misma evidencia de consola que dio la
  fibra exacta en la 0.3.4.

## Dispositivos y WiFi: conteo seguro o «en construcción»

Vars reales de `lan_status.cgi?wlan` según el diagnóstico:
`devicelist`, `wlan_ssid`, `device_cfg`, `ethnum`, `wlnum`; la
página usa `e.DeviceName`, `e.IPAddress`, `e.MACAddress`.

- `dispositivosJs()` reconoce `devicelist` como lista de objetos con
  `DeviceName`/`IPAddress` y clasifica banda por interfaz
  (`wlan0`/`ssid1` = 2.4 GHz, `wlan1`/`ssid5` = 5 GHz, `eth*` =
  Cable).
- Conteo por banda solo si todas las bandas clasifican. Si la lista
  no llega, su formato no se reconoce o la banda no clasifica, las
  tarjetas muestran «—» y **«en construcción» con el motivo**, nunca
  un 0 falso. La tarjeta Dispositivos hace lo mismo.
- El diagnóstico de estructura ahora incluye nombre:tipo de
  `devicelist`, `wlan_ssid`, `device_cfg`, `ethnum` y `wlnum`, sin
  nombres de dispositivos, IP, MAC ni SSID.

## Pantalla Internet

La tarjeta Internet ahora es tocable y abre su sección: estado,
tipo (PPPoE), tiempo de actividad, IP pública, puerta de enlace y
DNS, con hora de lectura y botón Actualizar, igual que Fibra.

## Pruebas

`./build.sh`: **156 pruebas locales OK** (140 anteriores + 16
nuevas). Fixtures sin datos sensibles: IP de documentación
RFC 5737, dispositivos de ejemplo sin MAC. Incluye la regresión
exacta del reporte: arreglo posicional + `ConnectionStat: Connected`
con literales `Disconnected` en la página → tarjeta Conectado, y
formato de dispositivos desconocido → conteo `null` con motivo.

APK firmado v2/v3, misma firma de desarrollo (instala encima de
0.3.4), SHA-256 en `releases/Configurar-Modem-Telmex-0.4.0.apk.sha256`.

## Prueba pendiente de Josué

En su WiFi: actualizar a 0.4.0, conectar y verificar tarjeta
Internet en «Conectado» con PPPoE, detalle al tocarla, y tarjetas
WiFi/Dispositivos con conteo real o «en construcción» con motivo
(nunca 0 falso). Si algo sigue sin dato, el diagnóstico trae los
tipos de variables para afinar con evidencia de consola, como en
fibra.

— Lalo, Developer

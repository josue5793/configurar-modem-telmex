# Configurar Módem Telmex

![Logo](res/drawable-nodpi/logo.png)

App Android para administrar el módem Telmex **Nokia G-1425G-A**
(Infinitum) y la red local desde el teléfono: salud de la fibra,
dispositivos conectados, WiFi y mantenimiento por fases. Antes se llamó
Navaja Suiza; Josué la renombró el 26-dic-2026 y el repo es
[`josue5793/configurar-modem-telmex`](https://github.com/josue5793/configurar-modem-telmex).
El logo (módem azul oscuro con WiFi turquesa/verde y palomita) lo eligió
Josué ese mismo día.

## Estado real

- **0.5.3 reinicio integrado (X-SID + jar de cookies):** una sola
  0.5.3 con ambas correcciones aprobadas por Josué: diagnóstico de
  reinicio en slot separado con botón propio en Mantenimiento,
  `X-SID` del login reenviado como cabecera, captura sanitizada de
  `reboot.cgi` (rama de Richard `7ecf49b`) y jar propio de cookies
  tal cual (`SesionCookies`, sin re-codificar ni duplicar `sid`),
  contra el «Bad request for invalid parameter in the coookie» de
  la 0.5.2. Firmada aquí con el keystore original: certificado
  SHA-256 `e56ad33a…`, v2/v3, `versionCode=19`,
  `versionName=0.5.3`, 222 pruebas OK, APK SHA-256 `504731924e67e50a705cfd797f6ae7e54dcd48a0420d5d0fcafa4e4c9ab820fb`.
  Pendiente: publicar Release v0.5.3 + APK en `releases/` y prueba
  real de Josué instalando encima de 0.5.2. Detalle en
  `documentacion/version-0-5-3-reinicio-xsid.md` y
  `documentacion/version-0-5-3-cookie-sesion.md`.

- **0.5.2 diagnóstico de la respuesta del reinicio:** Josué probó
  la 0.5.1 y el módem no se reinició: el `POST /reboot.cgi?reboot`
  devolvió HTTP 200 con 113 bytes, sin `msg`, y el panel nunca
  cayó. La 0.5.2 manda el envío como AJAX jQuery
  (`X-Requested-With`, `Accept`, `Referer` de `reboot.cgi`,
  `Origin`, Content-Type de formulario), un solo envío tras
  confirmación en dos pasos, y captura la respuesta sanitizada
  en el diagnóstico (claves, valores cortos seguros, extracto
  redactado y cabeceras relevantes) para ver qué contestó el
  módem. Detalle en
  `documentacion/version-0-5-2-diagnostico-reinicio.md`.

- **0.5.1 reinicio exacto:** Josué probó la 0.5.0 y el módem no se
  reinició: `reboot.cgi` no tiene formulario. Su evidencia de
  consola mostró botón `INPUT#do_reboot` sin `onclick` y listener
  jQuery con `POST` a `pathname+"?reboot"` y cuerpo `data`,
  respuesta JSON `data.msg` (`qtnupgrading` = placa WiFi
  actualizando, esperar 2 min). La 0.5.1 replica ese envío exacto
  una sola vez tras confirmación en dos pasos, parsea `msg`,
  verifica caída y regreso del panel y diagnostica sanitizado.
  Detalle en `documentacion/version-0-5-1-reinicio-exacto.md`.

- **0.5.0 sección 3, Dispositivos/WiFi + reinicio:** el diagnóstico
  completo 0.4.3 de Josué mostró que `devicelist` es una expresión
  vacía y la lista real es `device_cfg` (arreglo de hosts con
  `HostName`, `IPAddress`, `Active`, `InterfaceType`). Parser
  exacto: activos por `Active`, banda por `InterfaceType`
  (`wlan0`=2.4, `wlan1`=5, `eth`=cable; lo demás «Sin banda», nunca
  inventado), SSID 2.4/5 desde `wlan_ssid` (8 objetos) y pantalla
  propia «Dispositivos y WiFi» con la lista. Nombre/IP/SSID solo en
  el teléfono; el diagnóstico trae conteos y claves conocidas, sin
  fragmentos IPv6. En la misma entrega, a petición de Josué, el
  **reinicio en Mantenimiento**: confirmación reforzada en dos
  pasos, formulario de `reboot.cgi` capturado y enviado una sola
  vez, verificación de que el panel cae y vuelve, diagnóstico
  sanitizado del intento. Riesgo: primera escritura, no probada
  contra el módem real desde el entorno de Lalo. Detalle y ruta
  sección por sección en
  `documentacion/version-0-5-0-dispositivos-wifi-reinicio.md`.

- **0.4.3 diagnóstico completo persistido:** Josué copió en la 0.4.2
  solo el encabezado y «Lectura guardada en caché local» (`Líneas:
  1`): la caché no guardaba el diagnóstico y al reconstruirla se
  inventaba esa línea, que el botón copiaba. Ahora el diagnóstico
  completo sanitizado se guarda dentro de la misma caché cifrada con
  la fecha de la lectura y aparte cifrado con fecha (también tras
  error o reinicio); el botón siempre copia el último completo, con
  fecha de guardado y líneas físicas reales. Sin lectura guardada lo
  dice claro y ofrece conectar; la caché vieja 0.4.2 no inventa
  resumen. Detalle en
  `documentacion/version-0-4-3-diagnostico-persistido.md`.

- **0.4.2 diagnóstico completo y orden de lectura:** fibra e
  Internet ya salen en el módem real; WiFi/dispositivos no, porque
  `overview.cgi` tardó ~27 s y `lan_status.cgi?wlan` murió por
  timeout detrás de él (el panel atiende en serie). Ahora la lectura
  es secuencial prioritaria: fibra → Internet → dispositivos →
  overview opcional al final. El botón «Copiar diagnóstico para
  Lalo» reporta versión real instalada, cada página pedida con
  código/ms/motivo, estado por tarjeta y estructura profunda
  sanitizada de `devicelist`/`wan_conns` (conteos, claves, tipos,
  interfaces; sin nombres, IP, MAC ni SSID), con redacción final.
  Parser de dispositivos tolerante a objetos, objeto-mapa, arreglos
  posicionales y cadenas. Detalle en
  `documentacion/version-0-4-2-diagnostico-completo.md`.

- **Login cifrado probado en el módem de Josué** (26-dic-2026): el panel
  cifra con AES-CBC + RSA PKCS#1 v1.5 hacia `/login.cgi`; la app replica
  la receta exacta del diagnóstico y obtuvo **299 + X-SID**, con las
  páginas de estado en 200. Un solo intento por toque.
- **Método sección por sección** (desde la 0.3.1): se construye una
  sección, Josué la prueba en su WiFi y, si pasa, se agrega la
  siguiente. Dashboard en tarjetas identificables aprobado.
- **0.4.1 corrección del actualizador:** la versión mostrada/comparada
  se lee del paquete instalado, no de una constante (la 0.4.0 se veía
  0.3.4). Detalle en `documentacion/version-0-4-1-actualizador.md`.
- **0.4.0 sección 2, Internet/WAN:** la sección 1 (fibra) pasó en el
  módem real con RX −16.6 dBm. Internet ahora manda desde
  `uplink_status.ConnectionStat`/`wan_conns` (la misma lectura del
  diagnóstico): WAN Connected nunca se muestra «sin conexión».
  Pantalla Internet tocable con tipo PPPoE, tiempo de actividad e IP
  pública solo en el teléfono; gateway/DNS solo con campo nombrado,
  sin adivinar posiciones del arreglo. WiFi/Dispositivos cuentan solo
  con parseo seguro de `devicelist`; si no, «en construcción» con
  motivo, nunca 0 falso. Detalle en
  `documentacion/version-0-4-0-internet-wan.md`.
- **0.3.4 fibra exacta con evidencia de consola:** no hay API; el
  panel es un marco con iframe, las etiquetas las pinta
  `translate.js`/`web-spa.json`, la sesión se revisa con
  `check_expire.cgi` y los valores viven en variables JS. Josué leyó
  en DevTools el objeto real `gpon_status` y el parser ahora usa sus
  campos exactos: `RXPower`/`TXPower` en centésimas de µW a dBm,
  `TransceiverTemperature`/256, `BiasCurrent`×2 µA,
  `SupplyVottage`×100 µV, umbrales en dBm, `Status` y errores
  FEC/HEC de `stats`. `rxsignal`/`txsignal` son longitudes de onda
  (1490/1310 nm), no potencias. Conversiones verificadas contra la
  tabla renderizada. Detalle y método para futuras secciones en
  `documentacion/version-0-3-4-fibra-consola.md`.
- **0.3.3 variables JS:** el HTML crudo del panel no trae las
  etiquetas en español (las pinta `translate.js`); los valores viven
  en variables JS. El parser ahora lee `gpon_status`/`rxsignal`/
  `txsignal`/`rxPowLow`/`rxPowUp` para la fibra y
  `wan_conns`/`uplink_status` para WAN, en objeto, arreglo o cadena,
  sin inventar valores si el formato no se reconoce. Diagnóstico con
  nombre:tipo de las variables clave, sin valores. Detalle en
  `documentacion/version-0-3-3-variables-js.md`.
- **0.3.2 corrección de sesión:** 299 + X-SID = sesión abierta sin
  sonda bloqueante; «rechazó el acceso» solo si el login no da 299.
  Timeouts acordes al panel lento y reintento de lectura sin
  re-login. Detalle en `documentacion/version-0-3-2-sesion.md`.
- **0.3.1 sección 1, fibra óptica:** tarjeta y pantalla de fibra con
  datos reales parseados por las etiquetas exactas de
  `wan_status.cgi?gpon` («Nivel de Señal Óptica en Recepción Usando
  1490 nm» = RX, transmisión 1310 nm = TX, umbrales del propio módem
  para el semáforo, temperatura, corriente y voltaje). Corregido el
  falso «sin conexión» reconociendo «Estado de Internet» = On y
  «Estado del Servicio WAN» = Activo. Las demás tarjetas muestran lo
  ya leído o «en construcción».
- **0.3.0:** entrada con **huella** como desbloqueo principal (PIN y
  clave del módem de respaldo, interruptor en Ajustes), **dashboard
  organizado** por tarjetas (Resumen, Fibra, Internet/WAN, WiFi, Equipo,
  Dispositivos) y **reinicio del módem** en Mantenimiento con
  confirmación reforzada, un solo envío tras capturar el formulario
  real de `reboot.cgi` y verificación de que el panel vuelve. El
  reinicio no se probó contra el módem real desde el entorno de
  construcción; la prueba es de Josué en su teléfono.

Detalle en `documentacion/version-0-4-0-internet-wan.md`,
`documentacion/version-0-3-4-fibra-consola.md`,
`documentacion/version-0-3-3-variables-js.md`,
`documentacion/version-0-3-2-sesion.md`,
`documentacion/version-0-3-1-fibra.md`,
`documentacion/version-0-3-0.md`,
`documentacion/fase-2-lectura-0-2-0.md` y
`documentacion/login-cifrado-0-1-3.md`. Mapa completo del panel en
`documentacion/mapa-interfaz-modem.md`, diseño en
`documentacion/diseno-app.md` y pantallas/decisiones en
`documentacion/pantallas-y-decisiones.md`.

## Instalación y actualización

El APK se publica en
[GitHub Releases](https://github.com/josue5793/configurar-modem-telmex/releases)
como latest y también dentro del repo en `releases/`. Misma firma de
desarrollo en todas las versiones: cada una se instala encima de la
anterior. Android puede pedir permitir instalar aplicaciones
desconocidas la primera vez.

La app se actualiza sola: al abrir consulta el último Release de este
repo público, descarga el APK en segundo plano, verifica tamaño y
SHA-256 y avisa para instalar con un toque (Android no permite
instalación silenciosa fuera de la tienda). También hay botón «Buscar
actualización».

Solo funciona dentro de la red local del módem (perfil Casa,
`192.168.1.254` precargado). Fuera de casa muestra la última lectura
guardada con su fecha.

## Issues

- [#8 Fase 2: lectura completa](https://github.com/josue5793/configurar-modem-telmex/issues/8)
- [#12 Fase 6: mantenimiento y reinicio](https://github.com/josue5793/configurar-modem-telmex/issues/12)
- [#9 escrituras WiFi](https://github.com/josue5793/configurar-modem-telmex/issues/9) ·
  [#10 dispositivos y control parental](https://github.com/josue5793/configurar-modem-telmex/issues/10) ·
  [#11 puertos y aplicaciones](https://github.com/josue5793/configurar-modem-telmex/issues/11)

## Compilar

Requisitos: JDK 17, Kotlin compiler y Android SDK 34 en
`~/workspace/.tools`. `./build.sh` corre las pruebas locales y genera
`build/Configurar-Modem-Telmex-<versión>.apk` firmado.

## Seguridad

Las credenciales del módem se guardan cifradas con Android Keystore y
nunca salen del teléfono ni entran al repo. Entrada con huella y PIN
opcional. Diagnósticos sanitizados: sin contraseñas, tokens, IP, MAC ni
SSID. Ninguna escritura al módem ocurre sin toque y confirmación de
Josué; el reinicio captura el formulario real y se envía una sola vez.

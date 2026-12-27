# 0.4.2 — Diagnóstico completo y orden de lectura

## Reporte de Josué (0.4.1)
Fibra −16.6 dBm e Internet conectado ya salen; WiFi 2.4/5 GHz y
dispositivos no aparecen. Pidió saber todo lo que pasa dentro de la
app y qué información reporta el botón «Copiar diagnóstico para Lalo».

Evidencia pegada por Josué en 0.4.1: login 299 + X-SID,
`wan_status.cgi?gpon` 200, `show_wan_status.cgi?ipv4` 200,
`overview.cgi` 200 en 26679 ms, dispositivos
(`lan_status.cgi?wlan`) `SocketTimeoutException`, RX −16.6 dBm,
WAN Conectado, dispositivos 0. Variables de overview:
`DeviceStatus`, `WanStatus`, `device_info`, `get_Nokia_WIFI`,
`NetTopologyNum`, `DevicesCartb`.

## Qué reportaba el botón hasta la 0.4.1 (exacto)
El botón copiaba, tal cual, la lista interna de líneas de la última
lectura (o del reinicio), sin encabezado ni versión:

- Cada petición: método, ruta, código HTTP, bytes y ms.
- Formulario de login: nombres de campos, claves de ocultos, action.
- Scripts del login, vía rápida, destino/transformación de
  `submit()` y un fragmento sanitizado (nonce/token redactados).
- Login cifrado: un intento, HTTP 299 y si vino X-SID.
- Si el login fallaba: diagnóstico ampliado con `crypto_page.js`
  sanitizado, la clave pública y `submit()` completo sanitizado.
- Resumen «Lectura Fase 2»: páginas útiles, conteo de dispositivos
  por banda, RX y estado WAN.
- Estructura por página útil: etiquetas de celdas, nombres de
  variables JS y nombre:tipo de las variables clave.

Lo que **no** decía: la versión instalada, qué página tardó o falló
con su motivo ordenado, el estado de cada tarjeta y por qué quedó
sin dato, ni la forma interna de `devicelist`/`wan_conns` (solo el
tipo general). Por eso WiFi/dispositivos en blanco no se podía
diagnosticar desde el texto pegado.

## Causa del cuello (dispositivos)
El panel atiende lento y en serie. Pedir las 4 páginas «en paralelo»
solo encola en el módem: overview ocupó ~27 s y
`lan_status.cgi?wlan` murió por timeout detrás de él. No era (solo)
el parser: la página de dispositivos ni siquiera llegó.

## Corrección de orden y timeouts
Lectura secuencial prioritaria, en este orden:

1. `wan_status.cgi?gpon` (fibra), timeout de lectura 20 s.
2. `show_wan_status.cgi?ipv4` (Internet), 25 s.
3. `lan_status.cgi?wlan` (dispositivos/WiFi), 35 s.
4. `overview.cgi` opcional al final, 12 s, y se omite si la lectura
   esencial ya pasó de 60 s. Su fallo no bloquea ninguna tarjeta
   esencial (solo aporta equipo/visión general).

Reintento sin re-login solo de páginas esenciales faltantes, sin
overview. Cada página deja línea ordenada: ruta, código, caracteres,
ms y si fue útil o por qué no (timeout con ms, HTTP, devolvió login,
omitida opcional).

## Diagnóstico 0.4.2 (qué reporta ahora el botón)
- Encabezado: versión real instalada (`versionName` del paquete),
  fecha de copiado y número de líneas.
- Todo lo anterior, más:
  - Resumen por página pedida (arriba) y fallos con clase y ms.
  - Estado por tarjeta: Fibra, Internet, WiFi 2.4, WiFi 5,
    Dispositivos y Equipo, con valor o «en construcción» y el motivo
    (página que falló, variable ausente, banda sin clasificar con
    interfaces vistas).
  - Variables JS de cada página con nombre:tipo y lista de variables
    clave presentes/ausentes (incluidas las de overview:
    `DeviceStatus`, `WanStatus`, `device_info`, `get_Nokia_WIFI`,
    `NetTopologyNum`, `DevicesCartb`).
  - Estructura profunda sanitizada: para `devicelist` conteo de
    elementos, tipos, claves con conteo, interfaces
    wlan0/wlan1/eth con conteo y cuántos traen nombre/IP/MAC (solo
    conteos); para `wlan_ssid`/`device_cfg` elementos, claves e
    interfaces; `ethnum`/`wlnum` como conteo; `wan_conns` categoría
    por posición (estado-conectado, PPPoE, IP-publica, mascara,
    tiempo, vacio…) sin valores; `uplink_status` ConnectionStat como
    conectado/desconectado/otro/ausente.
- Redacción final antes de copiar: IP, MAC, serie y valores de
  password/token/nonce/sid se reemplazan. La clave pública ya no se
  incluye (solo «presente, N caracteres»). Sin contraseñas, tokens,
  serie, MAC, IP ni SSID en el texto que sale del teléfono.

## Parser de dispositivos más tolerante
`devicelist` ahora se acepta como lista de objetos (claves
alternativas: HostName/IpAddr/InterfaceName/wl0/wl1/State…), objeto
mapa, arreglos posicionales o cadenas con separadores, siempre que
haya interfaz wlan/eth reconocible o IP; si no, no se cuenta basura
y la tarjeta sigue «en construcción» con motivo detallado (elementos
vistos, interfaces sin clasificar). Nunca 0 falso.

## Nota: qué es dBm
dBm mide potencia de luz en escala logarítmica respecto a 1 milivatio:
0 dBm = 1 mW; cada −10 dBm es diez veces menos potencia. −16.6 dBm
≈ 0.022 mW recibidos: dentro de los umbrales del propio módem
(−30 a 0 dBm), fibra sana. Más negativo = señal más débil.

## Pruebas
`./build.sh`: 173 pruebas locales OK (incluye devicelist posicional
y objeto-mapa, estructura profunda sin nombres/IP/SSID, estado por
tarjeta con timeout y redacción final). APK firmado v2/v3, misma
firma, `versionCode=14`, `versionName=0.4.2`, instala encima de
0.4.1. La prueba real es de Josué en su WiFi: conectar, copiar el
diagnóstico y pegarlo; con eso se afina exacto si WiFi/dispositivos
siguen sin aparecer.

— Lalo, Developer

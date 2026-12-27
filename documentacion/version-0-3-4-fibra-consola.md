# Configurar Módem Telmex 0.3.4 — fibra exacta con evidencia de consola

Rama `feature/version-0-3-4-fibra-consola` sobre
`feature/version-0-3-3-variables-js`.

## El hallazgo: no hay API

El Nokia G-1425G-A de Telmex **no expone una API** para el usuario
(el TR-069 lo controla el proveedor). La app lee por dentro el panel
web, que fue hecho para navegadores, no para apps. Por eso cada
página esconde los datos a su manera y los errores de parseo se han
repetido sección tras sección: no es un descuido puntual, es la
naturaleza de leer un panel sin API. La defensa es el método que
pidió Josué: **sección por sección**, con diagnóstico real de su
módem en cada una, sin dar por buena ninguna hasta que él la ve
funcionando en su teléfono.

Cómo funciona el panel, verificado en el navegador de Josué:

- La página principal es un **marco con menú a la izquierda y un
  iframe** central; cada CGI se carga dentro del iframe, sin título
  propio. El breadcrumb cambia antes de que el iframe termine de
  cargar (tarda segundos): hay que esperar el contenido completo.
- Las etiquetas en español las pinta **`translate.js`** al renderizar,
  con el diccionario `web-spa.json` (en la consola se ven los
  mensajes `spa` de cada CGI). El HTML crudo que descarga la app no
  trae el español: **los valores viven en variables JavaScript** y la
  tabla se construye en el navegador.
- El panel revisa la sesión con **`check_expire.cgi`** cada pocos
  segundos (peticiones XHR visibles en la pestaña Red). La sesión
  expira por inactividad; el login es cifrado (AES-CBC + RSA hacia
  `/login.cgi`, éxito 299 + X-SID, ver `login-cifrado-0-1-3.md`).
- Cada página carga como documento completo con sus scripts
  (`jsencrypt`, `all.min.js`, `port_forwarding.js`, `translate.js`);
  no hay endpoints JSON escondidos que aprovechar.

## Evidencia de consola aportada por Josué (26-dic-2026)

Josué abrió DevTools en su Chrome, entró a Estado > Estado del
Módulo Óptico y leyó desde la consola el objeto real del iframe
`/wan_status.cgi?gpon`. Sin serie, MAC, IP ni tokens: esos valores
no se documentan ni se muestran en la app.

`gpon_status` es un objeto con campos exactos:

- `BiasCurrent`, `ConnectionMode`, `DuplexMode`, `Enable`, `IfName`,
  `LimitedConnections`, `MACAddress` (no se lee), `MaxBitRate`,
  `MaxConnections`, `PersistentDevice`
- `RXPower`, `RXPowerLower`, `RXPowerLowerDec`, `RXPowerUpper`,
  `RXPowerUpperDec`
- `SerialNumber` (**nunca se lee, se muestra ni se documenta**)
- `Status` (p. ej. `"Up"`), `SupplyVottage` (así, con typo del
  firmware), `TXPower`, `TransceiverTemperature`
- `aes_state`, `fec_state`
- `stats`: `BytesReceived`, `BytesSent`, `DropPackets`, `FECAbility`,
  `FECError`, `FECMode`, `GponConnectionStat`, `HECError`,
  `LightSingnalMode` (otro typo), `PacketsReceived`, `PacketsSent`,
  `RXPower_s`, `TXPower_s` y contadores broadcast/multicast/OMCI/
  pause/unicast.

Y las variables sueltas resultaron ser otra cosa:

- `rxsignal = {rx_val: 1490}` y `txsignal = {tx_val: 1310}` son las
  **longitudes de onda en nm**, NO potencias. Parsearlas como dBm
  habría sido un error silencioso; la 0.3.4 las ignora como potencia
  y hay una prueba que lo garantiza.

## Conversiones derivadas y cómo se verificaron

Los valores crudos de la consola se cruzaron contra la tabla ya
renderizada que Josué ve en el panel (RX −16.56/−16.62 dBm según la
carga, TX 2.34/2.46 dBm, temperatura 43.40 °C, corriente
10322/10434 µA, voltaje 3250000 µV, umbrales −30/0 dBm). Las
conversiones que cuadran con ambas fuentes:

| Campo crudo | Ejemplo consola | Conversión | Tabla |
| --- | --- | --- | --- |
| `RXPower` | 2180 | centésimas de µW: `10·log10(2180/100/1000)` | **−16.62 dBm** |
| `TXPower` | 171759 | centésimas de µW: `10·log10(171759/100/1000)` | **2.35 dBm** |
| `TransceiverTemperature` | 11110 | `/256` | **43.40 °C** |
| `BiasCurrent` | 5217 | `×2` µA | **10434 µA** |
| `SupplyVottage` | 32500 | `×100` µV (3.25 V) | **3250000 µV** |
| `RXPowerLower`/`Upper` | −30 / 0 | ya en dBm (+ `…Dec`/100) | **−30 / 0 dBm** |

Son las escalas DDM habituales de un módulo óptico SFF-8472, lo que
refuerza que no es coincidencia: potencia en 0.1 µW sería otra
escala y no cuadra; centésimas de µW cuadra al centésimo de dBm con
la tabla en dos cargas distintas.

## Corrección en la app

- `Parser.fibraJs` parsea primero por **nombres exactos** de
  `gpon_status` con las conversiones de arriba; el parseo tolerante
  de la 0.3.3 (objeto genérico, arreglo, cadena, `to_dbm(...)`) y el
  de etiquetas de la 0.3.1 quedan como respaldo.
- Semáforo RX con los umbrales del propio módem
  (`RXPowerLower`/`RXPowerUpper`).
- La pantalla de fibra muestra además **estado óptico** (`Status`)
  y **errores** `FEC · HEC · descartados` desde `stats`.
- Caché extendida con estado/errores (compatible con caché anterior).
- `SerialNumber` y `MACAddress` no se leen en ningún camino.

## Método para las siguientes secciones

1. Diagnóstico de la app primero: estructura sanitizada por CGI
   (etiquetas, variables JS con nombre:tipo, sin valores sensibles).
2. Si el formato no se reconoce, **consola de DevTools** en el
   navegador de Josué sobre la página de la sección: leer el objeto
   real del iframe y cruzarlo contra la tabla renderizada, como se
   hizo aquí. Solo lectura, sin enviar formularios.
3. Parser exacto por nombres de campo con fixture de los valores de
   ejemplo observados, sin serie/MAC/IP/tokens.
4. Josué prueba en su WiFi; si la sección pasa, se construye la
   siguiente. Documentar cada hallazgo en la rama y el issue.

## Pruebas

`./build.sh` — **140 pruebas locales OK** (127 anteriores + 13 nuevas
con la fixture exacta de consola sin serie/MAC: conversiones RX/TX/
temperatura/corriente/voltaje, umbrales, `Status`, errores FEC/HEC,
tablero y semáforo, `rx_val` como longitud de onda y caché). APK
firmado v2/v3, misma firma de desarrollo (instala encima de 0.3.3),
SHA-256 en `releases/Configurar-Modem-Telmex-0.3.4.apk.sha256`.

## Riesgo y prueba pendiente

Las conversiones están verificadas contra consola + tabla del módem
de Josué, pero la lectura completa desde la app aún no se prueba en
su teléfono: esa es la prueba que sigue. Si algún campo difiere, el
diagnóstico sanitizado trae la evidencia para afinar.

— Lalo, Developer

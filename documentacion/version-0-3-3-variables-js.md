# Configurar Módem Telmex 0.3.3 — los valores viven en variables JS

Rama `feature/version-0-3-3-variables-js` sobre
`feature/version-0-3-2-sesion`.

## Diagnóstico real de Josué en 0.3.2 (26-dic-2026)

- Login cifrado confirmado: POST `/login.cgi` → 299 + X-SID.
- `GET /wan_status.cgi?gpon` → 200 (14054 bytes) y
  `GET /show_wan_status.cgi?ipv4` → 200, pero RX sin dato y WAN sin
  dato. `overview.cgi` dio timeout y se siguió con lo demás.
- Estructura gpon: **etiquetas vacías**; variables JS `gpon_status`,
  `rxsignal`, `txsignal`, `to_dbm`, `to_V`, `to_A`, `to_T`,
  `rxPowLow`, `rxPowUp`.
- Estructura WAN: solo etiquetas BRAS (`BRAS MACAddress`,
  `BRAS Status`); variables JS `wan_conns`, `uplink_status`,
  `bras_info`.

## Causa raíz

Las etiquetas en español verificadas en el navegador («Nivel de
Señal Óptica en Recepción Usando 1490 nm», «Estado del Servicio WAN»)
las pinta `translate.js` al renderizar. El HTML crudo que descarga la
app no las trae: los valores viven en variables JavaScript. Por eso el
parser por etiquetas (0.3.1) no encontraba nada aunque las páginas
respondieran 200.

## Corrección

- `Parser.asignacionJs`: extrae el valor crudo asignado a una variable
  JS respetando comillas y llaves/arreglos anidados.
- `Parser.fibraJs`: RX/TX desde `rxsignal`/`txsignal` o desde
  `gpon_status` como objeto (claves tipo `rxPower`), arreglo posicional
  en el orden de la tabla verificada (serie, corriente, voltaje,
  temperatura, RX, TX, umbrales; la serie no se muestra) o cadena con
  separadores. Umbrales desde `rxPowLow`/`rxPowUp`. Temperatura,
  corriente del láser y voltaje con escalado de crudos DDM cuando la
  magnitud lo indica.
- `Parser.wanJs`: estado, tipo (PPPoE/DHCP), IP, gateway, DNS y tiempo
  de actividad desde `wan_conns`/`uplink_status` como objeto, arreglo o
  cadena.
- Conversiones solo cuando la expresión lo dice (`to_dbm(...)`,
  `to_T`, `to_V`, `to_A`) o el valor ya viene en rango óptico. Si el
  formato no se reconoce, el campo queda «sin dato»: no se inventan
  valores.
- Diagnóstico de estructura ampliado: nombre:tipo de las variables
  clave (`gpon_status:objeto{...}`, `rxPowLow:numero`, etc.), sin
  valores sensibles, para afinar con evidencia si algo sigue vacío.
- El parseo por etiquetas exactas de la 0.3.1 se conserva como primera
  vía; las variables JS son el respaldo que faltaba.

## Pruebas

`./build.sh` — **127 pruebas locales OK** (106 anteriores + 21 nuevas
con fixtures variadas: objeto, arreglo posicional, cadena con
separadores, variables sueltas, `to_dbm(...)`, formato desconocido que
no inventa RX, WAN objeto/cadena, tablero completo solo con variables
JS y diagnóstico de tipos sin filtrar valores). APK firmado v2/v3,
misma firma de desarrollo (instala encima de 0.3.2), SHA-256 en
`releases/Configurar-Modem-Telmex-0.3.3.apk.sha256`.

## Riesgo y prueba pendiente

El formato exacto de `gpon_status`/`wan_conns` en el módem de Josué
aún no se ha visto: el parser cubre las formas probables y el
diagnóstico ahora reporta nombre:tipo de cada variable clave. La
prueba real es de Josué en su WiFi: conectar y ver la tarjeta de fibra
con su RX real; si algún campo sigue sin dato, pegar el diagnóstico
sanitizado y se afina sobre esa evidencia.

— Lalo, Developer

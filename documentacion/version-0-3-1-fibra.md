# Configurar Módem Telmex 0.3.1 — sección 1: fibra óptica

Método nuevo pedido por Josué el 26-dic-2026: **sección por sección**;
se construye una, Josué la prueba en su WiFi y, si pasa, se agrega la
siguiente. Dashboard en tarjetas identificables aprobado ese día
(estado, fibra, Internet, WiFi por banda, dispositivos, accesos).
Rama `feature/version-0-3-1-fibra` sobre
`feature/version-0-3-0-huella-dashboard-reinicio`. Issue #8.

## Estructura real verificada (solo lectura, sin valores sensibles)

La fibra vive **solo** en `/wan_status.cgi?gpon`, tabla de 2 columnas,
con estas etiquetas exactas (no existe «Rx» ni «Potencia»):

- «Número de Serie» — no se muestra ni se guarda.
- «Corriente del Láser del Módulo Óptico:» entero uA.
- «Voltaje del Módulo Óptico:» entero uV.
- «Temperatura del Módulo Óptico:» decimal °C.
- «Nivel de Señal Óptica en Recepción Usando 1490 nm:» decimal dBm = RX.
- «Nivel de Señal Óptica en Transmisión Usando 1310 nm:» decimal dBm = TX.
- «Valor Inferior del Umbral de Señal Óptica:» dBm.
- «Valor Superior del Umbral de Señal Óptica:» dBm.
- No hay fila de errores: se quitó de la interfaz.

Internet: `overview.cgi` «Estado de Internet» = On;
`show_wan_status.cgi?ipv4` «Estado del Servicio WAN» = Activo,
«Modo de Conexión» PPPoE, «Tiempo de actividad», «Gateway»,
«DNS Primario/Secundario». «Conectado» solo aparece en el pie del
marco; su ausencia causaba el falso «sin conexión» de la 0.3.0.
Corregido reconociendo On/Activo.

`reboot.cgi` tiene solo el botón «Reiniciar», sin etiquetas ni campos
visibles; action/método no verificados en DOM. **No se tocó en esta
sección**; queda para su propia sección con captura verificada.

## Qué trae la 0.3.1

- Dashboard en tarjetas como la maqueta aprobada: Fibra e Internet
  arriba, WiFi 2.4/5 GHz con conteo, Dispositivos, accesos
  WiFi/Control/Reiniciar.
- Solo la tarjeta/pantalla de **Fibra** con datos reales parseados por
  etiquetas exactas: RX grande con semáforo según los umbrales del
  propio módem (dentro = sana, hasta 2 dB fuera = justa, más =
  débil/fuera de umbral), TX, temperatura, corriente y voltaje como
  detalle, hora de lectura y botón Actualizar.
- Las demás tarjetas muestran lo ya leído (Internet On/Activo, conteos
  por banda) o «en construcción», sin inventar datos.
- Caché cifrada extendida con umbrales/corriente/voltaje; misma firma
  y actualizador desde Releases.

## Pruebas

`./build.sh`: **104 pruebas locales OK**, incluidas fixtures con las
etiquetas exactas del panel real (RX/TX, umbrales, temperatura sin
cruce, corriente/voltaje, On/Activo contra el falso «sin conexión»,
semáforo por umbrales y caché). APK firmado v2/v3, misma firma
(instala encima de 0.3.0).

Pendiente: prueba real de Josué en su WiFi — entrar, ver la tarjeta
Fibra con su RX real, tocarla y ver el detalle. Si pasa, la siguiente
sección se construye encima; si no, diagnóstico sanitizado y corrección
sobre esa evidencia.

— Lalo, Developer

# 0.4.3 — Diagnóstico completo persistido con la caché

## Reporte de Josué (0.4.2)
Al copiar el diagnóstico pegó solo el encabezado y una línea:

- `Configurar Módem Telmex v0.4.2 · diagnóstico sanitizado · copiado
  26/12/2026 23:09`
- `Sin contraseñas, tokens, serie, MAC, IP ni SSID. Líneas: 1`
- `Lectura guardada en caché local.`

El diagnóstico completo de la 0.4.2 no llegó al chat.

## Causa raíz
La lectura fresca sí traía el diagnóstico completo en memoria, pero
`CacheLectura.codificar()` no lo guardaba: solo persistía salud y
dispositivos. Al reconstruir la caché, `CacheLectura.decodificar()`
inventaba `listOf("Lectura guardada en caché local.")` como
diagnóstico, y `mostrar()` lo asignaba como diagnóstico actual. Al
abrir la app (o al mostrar la caché mientras conectaba), el botón
«Copiar diagnóstico para Lalo» copiaba ese resumen de una línea, no
la lectura. Por eso `Líneas: 1` era «correcto» para lo que había en
memoria y falso para el diagnóstico que Josué necesitaba pegar.

## Corrección
- **Dentro de la caché cifrada:** `CacheLectura` ahora serializa el
  diagnóstico completo sanitizado junto a salud y dispositivos, con
  la misma fecha de la lectura (`fechaEpochMs`). Cada línea va
  URL-codificada tras un marcador, para conservar saltos internos sin
  confundirlos con dispositivos. Caché y diagnóstico ya no se
  separan.
- **Aparte cifrado con fecha:** el último diagnóstico completo
  también se guarda en `cache_diagnostico` (SecureStore, AES-GCM con
  Android Keystore), para que un error de conexión o un reinicio sin
  lectura buena también deje su diagnóstico persistido.
- **El botón siempre copia el último completo:** en cada copia se
  relee la persistencia y se elige el diagnóstico más reciente entre
  el guardado aparte y el de la caché. Mostrar la caché o el modo
  demostración ya no pisa el diagnóstico guardado.
- **Encabezado honesto:** versión real instalada, fecha de copiado,
  fecha en que se guardó el diagnóstico y `Líneas:` con el conteo
  físico real del texto completo que sale del teléfono, encabezado
  incluido.
- **Sin lectura, claro y con salida:** si aún no hay diagnóstico
  completo guardado (por ejemplo, caché vieja de la 0.4.2, que nunca
  lo persistió), el texto copiado lo dice sin inventar un resumen y
  la app ofrece «Conectar y revisar» en un diálogo. La primera
  lectura con la 0.4.3 ya deja el diagnóstico completo guardado.
- **Sanitizado antes de persistir y antes de copiar:** la redacción
  final de la 0.4.2 (IP, MAC, serie, password/token/nonce/sid) se
  aplica al guardar y otra vez al copiar. Sin contraseñas, tokens,
  serie, MAC, IP ni SSID en lo persistido ni en lo copiado.

## Compatibilidad
La caché de la 0.4.2 se sigue leyendo (salud y dispositivos), pero su
diagnóstico queda vacío honesto: nunca se persistió y no se inventa.
En cuanto Josué conecte una vez con la 0.4.3, el botón copiará el
diagnóstico completo de esa lectura aunque cierre y reabra la app.

## Pruebas
`./build.sh`: **185 pruebas locales OK** (173 + 12 nuevas), con con regresión exacta del reporte —
diagnóstico completo ida y vuelta dentro de la caché con su fecha,
sin la línea única «Lectura guardada en caché local», sanitizado al
persistir; caché vieja sin diagnóstico no inventa resumen;
diagnóstico aparte persiste con fecha; la copia trae el último
completo con `Líneas:` igual al conteo físico real; sin lectura el
texto lo dice claro y ofrece conectar; se elige el diagnóstico más
reciente. APK firmado v2/v3, misma firma, `versionCode=15`,
`versionName=0.4.3`, instala encima de 0.4.2.

La prueba real es de Josué en su WiFi: actualizar, conectar una vez,
copiar el diagnóstico y pegarlo completo; cerrar y reabrir la app y
volver a copiar sin conectar: debe salir el mismo diagnóstico
completo con su fecha.

— Lalo, Developer

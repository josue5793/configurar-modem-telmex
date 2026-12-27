# Configurar Módem Telmex 0.1.3 — login cifrado exacto

Antes Navaja Suiza; repo renombrado a josue5793/configurar-modem-telmex.
Nombre visible: Configurar Módem Telmex. Logo elegido por Josué (módem
azul oscuro, WiFi turquesa/verde y palomita), recortado sin margen blanco
en mipmaps mdpi–xxxhdpi y en la bienvenida.

## Protocolo (diagnóstico de Josué, 26-dic-2026)
- GET / entrega nonce, token y pubkey en vivo; se leen de la página, no se fijan.
- postdata = &username=U&password=encodeURIComponent(P)&csrf_token=T&nonce=N
  &enckey=escape(dec_key)&enciv=escape(dec_iv), dec_* = 16 bytes aleatorios base64.
- encrypt_post_data: AES-CBC PKCS#7 (SJCL) con aeskey/iv aleatorios, ct base64url
  sin padding; aesinfo = base64(aeskey)+' '+base64(iv); ck = RSA PKCS#1 v1.5
  con la pubkey del módem, base64 con escape +->-, /->_, =->.
- POST /login.cgi cuerpo encrypted=1&ct=…&ck=…; éxito HTTP 299 + X-SID.
  dec_key/dec_iv descifran respuestas cifradas (aes_decrypt).
- crypto_page.js trae también login_page.submit (SHA-256 userhash/response),
  pero la página de este firmware usa username/password cifrados; se implementó ese.
- Un solo intento por toque, sin reintentos en ráfaga; diagnóstico sanitizado.
- Tras login se verifica sesión con overview.cgi y se leen las CGI de estado.

## Actualizador
Al abrir consulta Releases de josue5793/configurar-modem-telmex; si hay versión
nueva la descarga sola en segundo plano, verifica tamaño/SHA-256 y muestra
«Instalar actualización» de un toque (Android no permite instalación silenciosa).

## Pruebas
Vectores locales: base64url_escape, encodeURIComponent, AES-CBC ida/vuelta,
ck RSA descifrable con la privada de prueba, parseo nonce/token/pubkey con
fixture sanitizada, aes_decrypt de respuesta. TODAS LAS PRUEBAS PASARON.
No probado contra el módem real desde el entorno de desarrollo: la prueba es
de Josué en su WiFi, un toque en «Conectar y revisar».

— Lalo, Developer

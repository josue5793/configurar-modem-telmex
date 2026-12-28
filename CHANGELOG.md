# Changelog

## 0.5.3 — 27 dic 2026
- Diagnósticos lectura/reinicio en slots separados; la lectura ya no
  sobrescribe el diagnóstico del reinicio.
- X-SID del login reenviado como cabecera en peticiones siguientes.
- Captura sanitizada de reboot.cgi: scripts, marcas de
  cifrado/sesión, fragmento AJAX y estructura.
- Redacción de secretos entre comillas reforzada.
- Restaurados ApkProvider y recursos faltantes en el repo.
- versionCode 19. 214 pruebas OK.
- Pendiente: firmar con keystore original y publicar release;
  prueba real de reinicio de Josué.
Detalle: documentacion/version-0-5-3-reinicio-xsid.md

## 0.5.2
- Diagnóstico de la respuesta del reinicio, envío AJAX jQuery.

# Changelog

## 0.5.3 — 27/28 dic 2026 (integrada)
- Diagnósticos lectura/reinicio en slots separados; la lectura ya no
  sobrescribe el diagnóstico del reinicio.
- X-SID del login reenviado como cabecera en peticiones siguientes.
- Captura sanitizada de reboot.cgi: scripts, marcas de
  cifrado/sesión, fragmento AJAX y estructura.
- Jar propio de cookies tal cual (SesionCookies): sin re-codificar,
  combinadas sin perder, sid sin duplicar, sesión limpia al empezar.
- Redacción de secretos entre comillas reforzada.
- Restaurados ApkProvider y recursos faltantes en el repo.
- Firmada con keystore original, certificado e56ad33a…, v2/v3,
  versionCode 19, versionName 0.5.3, 222 pruebas OK,
  APK SHA-256 504731924e67e50a705cfd797f6ae7e54dcd48a0420d5d0fcafa4e4c9ab820fb.
- Pendiente: publicar Release v0.5.3 + APK en releases/ y prueba
  real de reinicio de Josué instalando encima de 0.5.2.
Detalle: documentacion/version-0-5-3-reinicio-xsid.md y
documentacion/version-0-5-3-cookie-sesion.md

## 0.5.2
- Diagnóstico de la respuesta del reinicio, envío AJAX jQuery.

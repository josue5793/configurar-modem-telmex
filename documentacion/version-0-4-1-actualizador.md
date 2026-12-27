# 0.4.1 — Corrección del actualizador / versión mostrada

## Reporte
Josué: el instalador descarga e instala, pero la versión seguía diciendo 0.3.4 tras publicar 0.4.0.

## Causa raíz
El APK 0.4.0 sí era correcto (`versionCode=12`, `versionName=0.4.0`, verificado con aapt2; 0.3.4 era code 11). El fallo era de interfaz/comparación: `Actualizacion.VERSION_ACTUAL` quedó fija en `"0.3.4"` al construir 0.4.0, y la UI y el actualizador usaban esa constante para mostrar «tienes la v…» y decidir si un release era nuevo. Por eso, aun instalado el 0.4.0, la app se seguía viendo 0.3.4 y podía reofrecer la misma actualización.

## Corrección
- `versionCode=13`, `versionName=0.4.1`.
- La UI y el actualizador leen la versión real instalada con `packageManager.getPackageInfo(...).versionName`; la constante queda solo como respaldo y actualizada a 0.4.1.
- El actualizador compara tag del release contra la versión instalada real; descarga con verificación de tamaño y SHA-256 (digest de la API) antes de abrir el instalador, como ya hacía.
- Pruebas de regresión de comparación de versiones (0.4.1 sobre 0.4.0/0.3.4, misma versión no se reinstala, versión vieja no baja).

— Lalo, Developer

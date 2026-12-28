package com.josue.navajasuiza

import android.app.Activity
import android.app.AlertDialog
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var store: SecureStore
    private lateinit var raiz: LinearLayout
    private var diagnosticoGuardado: DiagnosticoPersistente.Guardado? = null
    private var contenedorActualizacion: LinearLayout? = null
    private var releasePendiente: Actualizacion.Release? = null
    private var autoConectar = false

    private val fondo = Color.parseColor("#0B2A3A")
    private val tarjeta = Color.parseColor("#11445C")
    private val texto = Color.WHITE
    private val suave = Color.parseColor("#94A3B8")
    private val acento = Color.parseColor("#F2B705")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SecureStore(this)
        val scroll = ScrollView(this)
        raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 48)
            setBackgroundColor(fondo)
        }
        scroll.addView(raiz)
        setContentView(scroll)
        when {
            store.huellaActivada() && !store.leer("usuario").isNullOrBlank() -> pantallaBloqueo()
            store.tienePin() -> pantallaPin()
            store.leer("usuario").isNullOrBlank() -> pantallaBienvenida()
            else -> pantallaPrincipal()
        }
    }

    private fun titulo(t: String, tam: Float = 26f): TextView = TextView(this).apply {
        text = t; textSize = tam; setTextColor(texto); typeface = Typeface.DEFAULT_BOLD
        setPadding(0, 8, 0, 8)
    }

    private fun texto(t: String, color: Int = texto, tam: Float = 16f): TextView = TextView(this).apply {
        text = t; textSize = tam; setTextColor(color); setPadding(0, 4, 0, 4)
    }

    private fun boton(t: String, accion: () -> Unit): Button = Button(this).apply {
        text = t; textSize = 16f
        setBackgroundColor(acento); setTextColor(Color.parseColor("#082F49"))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 12, 0, 12) }
        setOnClickListener { accion() }
    }

    private fun campo(hint: String, valor: String = "", clave: Boolean = false): EditText = EditText(this).apply {
        this.hint = hint; setText(valor); setTextColor(texto); setHintTextColor(suave)
        setBackgroundColor(tarjeta); setPadding(28, 24, 28, 24)
        if (clave) inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 8, 0, 8) }
    }

    private fun tarjeta(vistas: List<View>): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(tarjeta); setPadding(32, 24, 32, 24)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 12, 0, 12) }
        vistas.forEach { addView(it) }
    }

    private fun fila(vararg vistas: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(-1, -2)
        vistas.forEach { v ->
            v.layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(6, 6, 6, 6) }
            addView(v)
        }
    }

    private fun pantallaBienvenida() {
        raiz.removeAllViews()
        val logo = ImageView(this).apply {
            setImageResource(resources.getIdentifier("logo", "drawable", packageName))
            layoutParams = LinearLayout.LayoutParams(360, 360).apply {
                gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, 12, 0, 12)
            }
        }
        raiz.addView(logo)
        raiz.addView(titulo("Configurar Módem Telmex", 30f))
        raiz.addView(texto("Tu red, bajo control desde el teléfono.", suave))
        raiz.addView(tarjeta(listOf(
            texto("● Fibra e Internet en un vistazo"),
            texto("● Dispositivos conectados por banda"),
            texto("● WiFi 2.4 y 5 GHz activos"))))
        raiz.addView(boton("Conectar con mi módem") { pantallaPrincipal() })
        raiz.addView(texto("Solo funciona dentro de tu red local.", suave, 13f))
    }


    private fun huellaDisponible(): Boolean =
        Build.VERSION.SDK_INT >= 29 && runCatching {
            getSystemService(BiometricManager::class.java)
                ?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)

    private fun pedirHuella(alEntrar: () -> Unit, alFallar: (String) -> Unit) {
        if (!huellaDisponible()) { alFallar("Este teléfono no tiene huella disponible o no está registrada."); return }
        val prompt = BiometricPrompt.Builder(this)
            .setTitle("Configurar Módem Telmex")
            .setSubtitle("Desbloquea con tu huella")
            .setNegativeButton("Usar PIN o clave", mainExecutor) { _, _ -> alFallar("cancelada") }
            .build()
        prompt.authenticate(CancellationSignal(), mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = alEntrar()
                override fun onAuthenticationError(code: Int, msg: CharSequence?) {
                    if (code != 13 && code != 10) // botón negativo / cancelado por el usuario
                        alFallar(msg?.toString() ?: "Huella no reconocida")
                    else alFallar("cancelada")
                }
                override fun onAuthenticationFailed() { /* el sistema permite reintentar */ }
            })
    }

    private fun pantallaBloqueo() {
        raiz.removeAllViews()
        val logo = ImageView(this).apply {
            setImageResource(resources.getIdentifier("logo", "drawable", packageName))
            layoutParams = LinearLayout.LayoutParams(320, 320).apply {
                gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, 12, 0, 12) }
        }
        raiz.addView(logo)
        raiz.addView(titulo("Configurar Módem Telmex"))
        raiz.addView(texto("Desbloquea con tu huella para entrar.", suave))
        val error = texto("", Color.parseColor("#F87171")); raiz.addView(error)
        raiz.addView(boton("Entrar con huella") {
            pedirHuella({ pantallaPrincipal() }, { if (it != "cancelada") error.text = it })
        })
        if (store.tienePin()) raiz.addView(boton("Usar PIN") { pantallaPin() })
        raiz.addView(boton("Usar clave del módem") { pantallaPrincipal() })
        pedirHuella({ pantallaPrincipal() }, { if (it != "cancelada") error.text = it })
    }

    private fun pantallaPin() {
        raiz.removeAllViews()
        raiz.addView(titulo("Configurar Módem Telmex"))
        raiz.addView(texto("Escribe tu PIN para entrar.", suave))
        val pin = campo("PIN", clave = true).apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD }
        raiz.addView(pin)
        val error = texto("", Color.parseColor("#F87171"))
        raiz.addView(error)
        raiz.addView(boton("Entrar") {
            if (store.pinCorrecto(pin.text.toString())) pantallaPrincipal()
            else error.text = "PIN incorrecto."
        })
    }

    private fun pantallaPrincipal() {
        raiz.removeAllViews()
        raiz.addView(titulo("Configurar Módem Telmex"))
        raiz.addView(texto("Perfil Casa · Nokia G-1425G-A · v${versionInstalada()}", suave, 14f))

        val act = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contenedorActualizacion = act
        raiz.addView(act)
        raiz.addView(boton("Buscar actualización") { buscarActualizacion(manual = true) })
        buscarActualizacion(manual = false)

        val host = campo("Dirección del módem", store.leer("host") ?: "192.168.1.254")
        val usuario = campo("Usuario del panel", store.leer("usuario") ?: "")
        val contrasena = campo("Contraseña del panel", store.leer("contrasena") ?: "", clave = true)
        raiz.addView(tarjeta(listOf(texto("Acceso al módem", acento), host, usuario, contrasena,
            texto("Se guarda cifrado en este teléfono. No es la clave WiFi.", suave, 13f))))

        val estado = texto("", suave)
        raiz.addView(estado)
        val resultados = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var generacion = 0
        var adaptadorActual: NokiaG1425GAdapter? = null
        lateinit var conectar: () -> Unit
        val botonConectar = boton("Conectar y revisar") { conectar() }
        raiz.addView(botonConectar)
        lateinit var botonCancelar: Button
        fun visibilityCancelar(v: Boolean) { botonCancelar.visibility = if (v) View.VISIBLE else View.GONE }
        botonCancelar = boton("Cancelar") {
            generacion++
            adaptadorActual?.cancelado = true
            estado.text = "Cancelado. Tu última lectura guardada sigue abajo si existe."
            botonConectar.isEnabled = true
            visibilityCancelar(false)
        }
        botonCancelar.visibility = View.GONE
        raiz.addView(botonCancelar)
        conectar = {
            store.guardar("host", host.text.toString().trim())
            store.guardar("usuario", usuario.text.toString().trim())
            store.guardar("contrasena", contrasena.text.toString())
            val miGen = ++generacion
            botonConectar.isEnabled = false
            visibilityCancelar(true)
            estado.text = "Conectando con el módem…"
            // Caché inmediata mientras actualiza (no borrarla al conectar).
            if (resultados.childCount == 0)
                CacheLectura.decodificar(store.leer("cache_lectura"))?.let {
                    mostrar(resultados, it, demo = false) { conectar() }
                }
            val adaptador = NokiaG1425GAdapter()
            adaptadorActual = adaptador
            val t0 = System.currentTimeMillis()
            adaptador.progreso = { paso ->
                runOnUiThread {
                    if (miGen == generacion) estado.text =
                        "$paso  (${(System.currentTimeMillis() - t0) / 1000} s)"
                }
            }
            thread {
                val r = adaptador.leer(
                    host.text.toString().trim(), usuario.text.toString().trim(), contrasena.text.toString()
                )
                runOnUiThread {
                    if (miGen != generacion) return@runOnUiThread
                    botonConectar.isEnabled = true
                    visibilityCancelar(false)
                    when (r) {
                        is Resultado.Ok -> { estado.text = ""; resultados.removeAllViews(); mostrar(resultados, r.lectura, demo = false) { conectar() } }
                        is Resultado.Error -> {
                            guardarDiagnostico(r.diagnostico)
                            estado.text = "⚠️ " + r.mensaje
                            resultados.removeAllViews()
                            resultados.addView(boton("Reintentar") { conectar() })
                            resultados.addView(boton("Copiar diagnóstico para Lalo") { copiarDiagnostico() })
                            resultados.addView(texto(
                                "El diagnóstico va sanitizado, sin contraseñas ni tokens.",
                                suave, 13f))
                            CacheLectura.decodificar(store.leer("cache_lectura"))?.let { cache ->
                                mostrar(resultados, cache, demo = false, conservarDiagnostico = true) { conectar() }
                            }
                        }
                    }
                }
            }
        }
        if (autoConectar) { autoConectar = false; conectar() }
        raiz.addView(boton("Ver modo demostración") {
            estado.text = ""; mostrar(resultados, Demo.lectura(), demo = true)
        })
        raiz.addView(resultados)
        // Caché con fecha: última lectura buena si el módem no responde.
        CacheLectura.decodificar(store.leer("cache_lectura"))?.let { cache ->
            mostrar(resultados, cache, demo = false) { conectar() }
        }

        val pinNuevo = campo("PIN nuevo de 4 dígitos (opcional)", clave = true).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val interruptorHuella = Switch(this).apply {
            text = "Entrar con huella"; setTextColor(texto); textSize = 16f
            isChecked = store.huellaActivada()
            setOnCheckedChangeListener { _, activada ->
                if (activada) {
                    if (!huellaDisponible()) {
                        isChecked = false
                        Toast.makeText(this@MainActivity, "Registra primero tu huella en Ajustes del teléfono", Toast.LENGTH_LONG).show()
                    } else pedirHuella({
                        store.guardarHuella(true)
                        Toast.makeText(this@MainActivity, "Huella activada como entrada principal", Toast.LENGTH_SHORT).show()
                    }, { isChecked = false; if (it != "cancelada") Toast.makeText(this@MainActivity, it, Toast.LENGTH_LONG).show() })
                } else store.guardarHuella(false)
            }
        }
        raiz.addView(tarjeta(listOf(texto("Ajustes · Bloqueo de la app", acento),
            texto("La huella es la entrada principal; el PIN y la clave del módem quedan de respaldo.", suave, 14f),
            interruptorHuella, pinNuevo,
            boton("Guardar PIN") {
                val p = pinNuevo.text.toString()
                if (p.length >= 4) { store.guardarPin(p); Toast.makeText(this, "PIN guardado", Toast.LENGTH_SHORT).show() }
                else Toast.makeText(this, "El PIN debe tener al menos 4 dígitos", Toast.LENGTH_SHORT).show()
            })))


        // Sección 11 · Mantenimiento: reinicio con confirmación reforzada
        val estadoReinicio = texto("", suave, 14f)
        lateinit var botonReiniciar: Button
        botonReiniciar = boton("Reiniciar el módem") {
            val h = host.text.toString().trim(); val u = usuario.text.toString().trim(); val c = contrasena.text.toString()
            if (u.isBlank() || c.isBlank()) {
                estadoReinicio.text = "Primero escribe usuario y contraseña del panel arriba."
                return@boton
            }
            AlertDialog.Builder(this)
                .setTitle("¿Reiniciar el módem?")
                .setMessage("Se cortará el Internet y el WiFi de toda la casa por unos minutos. " +
                    "No se borra ninguna configuración. Solo se envía un reinicio.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Continuar") { _, _ ->
                    AlertDialog.Builder(this)
                        .setTitle("Confirmación final")
                        .setMessage("¿Seguro? Toca «Reiniciar ahora» solo si quieres reiniciar el módem en este momento.")
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Reiniciar ahora") { _, _ ->
                            botonReiniciar.isEnabled = false
                            val adaptador = NokiaG1425GAdapter()
                            adaptador.progreso = { paso -> runOnUiThread { estadoReinicio.text = paso } }
                            thread {
                                val r = adaptador.reiniciar(h, u, c)
                                runOnUiThread {
                                    botonReiniciar.isEnabled = true
                                    when (r) {
                                        is ResultadoReinicio.Ok -> { guardarDiagnostico(r.diagnostico, tipo="reinicio"); estadoReinicio.text = "✅ " + r.mensaje }
                                        is ResultadoReinicio.Error -> { guardarDiagnostico(r.diagnostico, tipo="reinicio"); estadoReinicio.text = "⚠️ " + r.mensaje }
                                    }
                                }
                            }
                        }.show()
                }.show()
        }
        raiz.addView(tarjeta(listOf(
            texto("Mantenimiento", acento),
            texto("Reinicio del módem: útil si el Internet está lento o trabado. " +
                "La app captura el formulario real del panel y lo envía una sola vez, " +
                "solo tras tu confirmación. Luego espera y verifica que el panel vuelva.", suave, 14f),
            botonReiniciar, estadoReinicio,
            boton("Copiar diagnóstico de reinicio para Lalo") { copiarDiagnostico("reinicio") })))

        val hist = store.historial()
        if (hist.isNotEmpty()) {
            raiz.addView(tarjeta(listOf(texto("Historial local", acento)) + hist.take(10).map { texto(it, suave, 14f) }))
        }
        raiz.addView(texto("Lectura en vivo + reinicio confirmado en Mantenimiento. Nada se cambia sin tu toque.", suave, 13f).apply {
            gravity = Gravity.CENTER
        })
    }

    // ---- Actualizador (issue #7): consulta Releases del repo público ----

    /** Versión real instalada (versionName del paquete), nunca una constante vieja. */
    private fun versionInstalada(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: Actualizacion.VERSION_ACTUAL
    }.getOrElse { Actualizacion.VERSION_ACTUAL }

    private fun buscarActualizacion(manual: Boolean) {
        val cont = contenedorActualizacion ?: return
        if (manual) {
            cont.removeAllViews()
            cont.addView(texto("Buscando actualización…", suave, 14f))
        }
        thread {
            val resultado = runCatching {
                val con = URL(Actualizacion.URL_ULTIMO_RELEASE).openConnection() as HttpURLConnection
                con.connectTimeout = 8000; con.readTimeout = 15000
                con.setRequestProperty("Accept", "application/vnd.github+json")
                con.setRequestProperty("User-Agent", "ConfigurarModemTelmex/${Actualizacion.VERSION_ACTUAL}")
                val codigo = con.responseCode
                val cuerpo = (if (codigo in 200..299) con.inputStream else con.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.readText() ?: ""
                codigo to cuerpo
            }
            runOnUiThread {
                val cont2 = contenedorActualizacion ?: return@runOnUiThread
                cont2.removeAllViews()
                val (codigo, cuerpo) = resultado.getOrElse { -1 to "" }
                val release = if (codigo in 200..299) Actualizacion.parsearRelease(cuerpo) else null
                when {
                    release == null -> if (manual) cont2.addView(texto(
                        "No se pudo revisar si hay actualización (sin Internet o GitHub no respondió).",
                        suave, 14f))
                    Actualizacion.esNueva(release.tag, versionInstalada()) && release.urlApk != null -> {
                        releasePendiente = release
                        val notas = release.notas.trim().take(600)
                        val aviso = tarjeta(listOf(
                            texto("⬆️ Actualización disponible: ${release.tag}", Color.parseColor("#F2B705")),
                            texto("Tienes la v${versionInstalada()}. Se está descargando sola en segundo plano…", suave, 14f),
                            texto(notas.ifEmpty { "Sin notas de la versión." }, suave, 14f)
                        ))
                        cont2.addView(aviso)
                        descargarEnSegundoPlano(release, aviso)
                    }
                    manual -> cont2.addView(texto(
                        "✅ Ya tienes la última versión (v${versionInstalada()}).", suave, 14f))
                }
            }
        }
    }

    /** Descarga automática en segundo plano; al terminar, aviso de un toque. */
    private fun descargarEnSegundoPlano(release: Actualizacion.Release, aviso: LinearLayout) {
        val urlApk = release.urlApk ?: return
        thread {
            val destino = File(filesDir, ApkProvider.NOMBRE_ARCHIVO)
            val ok = runCatching {
                val con = URL(urlApk).openConnection() as HttpURLConnection
                con.connectTimeout = 10000; con.readTimeout = 60000
                con.instanceFollowRedirects = true
                con.setRequestProperty("User-Agent", "ConfigurarModemTelmex/${Actualizacion.VERSION_ACTUAL}")
                check(con.responseCode in 200..299) { "HTTP ${con.responseCode}" }
                con.inputStream.use { entrada ->
                    destino.outputStream().use { salida -> entrada.copyTo(salida) }
                }
                if (release.tamanoApk != null && destino.length() != release.tamanoApk)
                    error("tamaño no coincide")
                val digest = release.digestApk
                if (digest != null && digest.startsWith("sha256:", ignoreCase = true)) {
                    val hash = MessageDigest.getInstance("SHA-256")
                        .digest(destino.readBytes()).joinToString("") { "%02x".format(it) }
                    if (!hash.equals(digest.substringAfter(":"), ignoreCase = true))
                        error("el hash del APK no coincide")
                }
                true
            }
            runOnUiThread {
                if (ok.isSuccess) {
                    aviso.addView(texto("Descarga lista y verificada.", suave, 14f))
                    aviso.addView(boton("Instalar actualización") { descargarEInstalar(release) })
                } else {
                    aviso.addView(texto("No se pudo descargar sola; toca para reintentar.", suave, 14f))
                    aviso.addView(boton("Actualizar ahora") { descargarEInstalar(release) })
                }
            }
        }
    }

    private fun descargarEInstalar(release: Actualizacion.Release) {
        val cont = contenedorActualizacion ?: return
        val urlApk = release.urlApk ?: return
        if (!packageManager.canRequestPackageInstalls()) {
            cont.removeAllViews()
            cont.addView(tarjeta(listOf(
                texto("Permiso para instalar", acento),
                texto("Android necesita que permitas a Configurar Módem Telmex instalar aplicaciones. " +
                    "Actívalo en la siguiente pantalla y vuelve a tocar «Actualizar ahora».", suave, 14f),
                boton("Abrir permiso de instalación") {
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:$packageName")))
                },
                boton("Actualizar ahora") { descargarEInstalar(release) }
            )))
            return
        }
        cont.removeAllViews()
        val progreso = texto("Descargando actualización ${release.tag}…", suave, 14f)
        cont.addView(progreso)
        thread {
            val destino = File(filesDir, ApkProvider.NOMBRE_ARCHIVO)
            val ok = runCatching {
                val con = URL(urlApk).openConnection() as HttpURLConnection
                con.connectTimeout = 10000; con.readTimeout = 60000
                con.instanceFollowRedirects = true
                con.setRequestProperty("User-Agent", "ConfigurarModemTelmex/${Actualizacion.VERSION_ACTUAL}")
                check(con.responseCode in 200..299) { "HTTP ${con.responseCode}" }
                con.inputStream.use { entrada ->
                    destino.outputStream().use { salida -> entrada.copyTo(salida) }
                }
                // Verificación de integridad: tamaño y, si viene, digest SHA-256
                if (release.tamanoApk != null && destino.length() != release.tamanoApk)
                    error("tamaño no coincide (${destino.length()} de ${release.tamanoApk})")
                val digest = release.digestApk
                if (digest != null && digest.startsWith("sha256:", ignoreCase = true)) {
                    val hash = MessageDigest.getInstance("SHA-256")
                        .digest(destino.readBytes()).joinToString("") { "%02x".format(it) }
                    if (!hash.equals(digest.substringAfter(":"), ignoreCase = true))
                        error("el hash del APK no coincide")
                }
                true
            }
            runOnUiThread {
                if (ok.isSuccess) {
                    progreso.text = "Descarga verificada. Abriendo el instalador…"
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(ApkProvider.uri(), "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    grantUriPermission("com.android.packageinstaller", ApkProvider.uri(),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { startActivity(intent) }.onFailure {
                        progreso.text = "⚠️ No se pudo abrir el instalador: ${it.message}"
                    }
                } else {
                    progreso.text = "⚠️ No se pudo descargar la actualización: " +
                        (ok.exceptionOrNull()?.message ?: "error desconocido") +
                        ". Inténtalo de nuevo con buena conexión."
                }
            }
        }
    }

    /** 0.4.3: último diagnóstico completo, leído de la persistencia
     * cifrada en cada copia (sobrevive cerrar la app y la caché). */
    private fun cargarDiagnosticoGuardado(tipo: String = "lectura"):
            DiagnosticoPersistente.Guardado? {
        // 0.5.3: slots separados; lectura nunca pisa reinicio.
        val aparte = DiagnosticoPersistente.decodificar(
            store.leer("cache_diagnostico_$tipo"))
        if (tipo == "reinicio") return aparte
        val legado = DiagnosticoPersistente.decodificar(
            store.leer("cache_diagnostico"))
        val cache = CacheLectura.decodificar(store.leer("cache_lectura"))
        val deCache = cache?.takeIf { it.diagnostico.isNotEmpty() }?.let {
            DiagnosticoPersistente.Guardado(it.fechaEpochMs, it.diagnostico)
        }
        diagnosticoGuardado = DiagnosticoPersistente.masReciente(
            DiagnosticoPersistente.masReciente(aparte, legado), deCache)
        return diagnosticoGuardado
    }

    private fun guardarDiagnostico(lineas: List<String>,
                                   fechaEpochMs: Long = System.currentTimeMillis(),
                                   tipo: String = "lectura") {
        val limpias = Parser.sanitizarDiagnostico(lineas)
            .filter { it.isNotBlank() }
        if (limpias.isEmpty()) return
        store.guardar("cache_diagnostico_$tipo",
            DiagnosticoPersistente.codificar(fechaEpochMs, limpias))
        if (tipo == "lectura") diagnosticoGuardado =
            DiagnosticoPersistente.Guardado(fechaEpochMs, limpias)
    }

    private fun copiarDiagnostico(tipo: String = "lectura") {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        // 0.4.3: siempre el último diagnóstico completo persistido,
        // nunca el resumen de una línea de la caché vieja. Encabezado
        // con versión real, fecha de la lectura y líneas reales.
        val guardado = cargarDiagnosticoGuardado(tipo)
        val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "MX"))
        val texto = DiagnosticoPersistente.textoParaCopiar(
            versionInstalada(), formato.format(Date()), guardado,
            guardado?.let { formato.format(Date(it.fechaEpochMs)) })
        cm.setPrimaryClip(ClipData.newPlainText("diagnostico", texto))
        if (guardado == null) {
            AlertDialog.Builder(this)
                .setTitle("Aún no hay diagnóstico completo")
                .setMessage("Copié un aviso claro, pero todavía no hay " +
                    "una lectura guardada con su diagnóstico. Conecta " +
                    "en tu WiFi y vuelve a copiar.")
                .setNegativeButton("Ahora no", null)
                .setPositiveButton("Conectar y revisar") { _, _ ->
                    autoConectar = true
                    pantallaPrincipal()
                }.show()
        } else {
            Toast.makeText(this,
                "Diagnóstico de $tipo copiado. Pégaselo a Lalo en el chat.",
                Toast.LENGTH_LONG).show()
        }
    }

    private fun mostrar(contenedor: LinearLayout, lectura: Lectura, demo: Boolean,
                        conservarDiagnostico: Boolean = false,
                        onActualizar: (() -> Unit)? = null) {
        if (!conservarDiagnostico) contenedor.removeAllViews()
        // 0.4.3: mostrar caché o demo nunca pisa el último diagnóstico
        // completo persistido. La lectura fresca se guarda abajo.
        if (!demo) cargarDiagnosticoGuardado()
        val s = lectura.salud
        if (demo) contenedor.addView(texto("🧪 MODO DEMOSTRACIÓN — datos de ejemplo inventados", Color.parseColor("#FBBF24")))
        val fechaTxt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "MX"))
            .format(Date(lectura.fechaEpochMs))
        contenedor.addView(texto(
            if (lectura.desdeCache) "🗄️ Última lectura guardada · $fechaTxt (caché, puede no ser de ahora)"
            else "Lectura de ahora · $fechaTxt", suave, 13f))
        // Dashboard en tarjetas identificables (maqueta aprobada).
        // Método sección por sección: Fibra ya con datos reales; las
        // demás muestran lo ya leído o «en construcción», sin inventar.
        contenedor.addView(texto("Dashboard", acento, 18f))
        val tarjetaFibra = tarjeta(listOf(
            texto("FIBRA ÓPTICA", acento, 13f),
            titulo(s.rxDbm?.let { "%.1f dBm".format(it) } ?: "sin dato", 24f),
            texto(s.semaforo(), suave, 13f),
            texto("TX " + (s.txDbm?.let { "%.1f dBm".format(it) } ?: "sin dato") +
                " · Toca para ver el detalle", suave, 13f)))
        tarjetaFibra.setOnClickListener { pantallaFibra(lectura, demo, onActualizar) }
        val tarjetaInternet = tarjeta(listOf(
            texto("INTERNET", acento, 13f),
            titulo(when (s.internetOk) { true -> "Conectado"; false -> "Sin conexión"; null -> "sin dato" }, 24f),
            texto((s.wanTipo ?: "WAN") + (s.wanEstado?.let { " · $it" } ?: ""), suave, 13f),
            texto("Tiempo encendido: " + (s.uptime ?: "sin dato"), suave, 13f)))
        tarjetaInternet.setOnClickListener { pantallaInternet(lectura, demo, onActualizar) }
        contenedor.addView(fila(tarjetaFibra, tarjetaInternet))
        // 0.4.0: conteo solo si el parseo es seguro; si no, «—» y
        // en construcción con motivo, nunca 0 falso.
        fun tarjetaBanda(nombre: String, conteoSeguro: Int?, ssid: String?) = tarjeta(listOf(
            texto(nombre, acento, 13f),
            titulo(conteoSeguro?.toString() ?: "—", 24f),
            texto(if (conteoSeguro != null)
                "dispositivos" + (ssid?.let { " · $it" } ?: "")
            else "en construcción · " + (s.dispositivosMotivo ?: "sin lectura segura"),
                suave, 13f)))
        val tarjeta24 = tarjetaBanda("WI-FI 2.4 GHZ", s.conteo24, s.ssid24)
        val tarjeta5 = tarjetaBanda("WI-FI 5 GHZ", s.conteo5, s.ssid5)
        tarjeta24.setOnClickListener { pantallaDispositivos(lectura, demo, onActualizar) }
        tarjeta5.setOnClickListener { pantallaDispositivos(lectura, demo, onActualizar) }
        contenedor.addView(fila(tarjeta24, tarjeta5))
        val activos = lectura.dispositivos.count { it.activo }
        val porBanda = listOf("5 GHz", "2.4 GHz", "Cable", "Sin banda", "WiFi")
            .mapNotNull { b ->
                val n = lectura.dispositivos.count { it.banda == b && it.activo }
                if (n > 0) "$b $n" else null
            }.joinToString(" · ")
        // Sección 3 (0.5.0): resumen en el dashboard y lista completa
        // en su propia pantalla. 0 real de device_cfg no es
        // «en construcción»: eso solo si no hubo conteo seguro.
        val sinLecturaSegura = lectura.dispositivos.isEmpty() &&
            s.conteo24 == null
        val vistas = mutableListOf<View>(texto(
            if (sinLecturaSegura)
                "Dispositivos · en construcción"
            else "Dispositivos · $activos activos de ${lectura.dispositivos.size}" +
            (if (porBanda.isNotEmpty()) " · $porBanda" else ""), acento))
        if (sinLecturaSegura) vistas.add(texto(
            "En construcción: " + (s.dispositivosMotivo ?:
                "no se reconoció la lista de dispositivos") + ".", suave))
        else {
            if (s.dispositivosMotivo != null) vistas.add(texto(
                s.dispositivosMotivo + ".", suave, 13f))
            vistas.add(texto("Toca para ver la lista completa", suave, 13f))
        }
        val tarjetaDispositivos = tarjeta(vistas)
        tarjetaDispositivos.setOnClickListener {
            pantallaDispositivos(lectura, demo, onActualizar)
        }
        contenedor.addView(tarjetaDispositivos)
        contenedor.addView(fila(
            tarjeta(listOf(texto("WiFi", texto, 15f),
                texto("en Dispositivos ↑", suave, 12f))),
            tarjeta(listOf(texto("Control", texto, 15f), texto("en construcción", suave, 12f))),
            tarjeta(listOf(texto("Reiniciar", acento, 15f), texto("en Mantenimiento ↓", suave, 12f)))))
        contenedor.addView(texto("Equipo: " + (s.modelo ?: "Nokia G-1425G-A") +
            (s.firmware?.let { " · firmware $it" } ?: ""), suave, 13f))
        contenedor.addView(boton("Copiar diagnóstico para Lalo") { copiarDiagnostico() })
        if (!demo && !lectura.desdeCache) {
            // Caché y diagnóstico completo juntos, cifrados y con la
            // fecha de esta lectura; aparte también, por si luego un
            // error o reinicio deja el diagnóstico más reciente.
            store.guardar("cache_lectura", CacheLectura.codificar(lectura))
            guardarDiagnostico(lectura.diagnostico, lectura.fechaEpochMs)
            val fecha = SimpleDateFormat("dd/MM HH:mm", Locale("es", "MX")).format(Date())
            store.guardarHistorial("$fecha · RX ${s.rxDbm?.let { "%.1f".format(it) } ?: "?"} dBm · $activos dispositivos activos")
        }
    }

    /**
     * Sección 3 (0.5.0): Dispositivos y WiFi desde device_cfg.
     * Nombre, IP y SSID solo se muestran aquí, en el teléfono de
     * Josué; el diagnóstico copiable nunca los trae.
     */
    private fun pantallaDispositivos(lectura: Lectura, demo: Boolean,
                                     onActualizar: (() -> Unit)?) {
        val s = lectura.salud
        raiz.removeAllViews()
        raiz.addView(boton("← Volver al dashboard") { pantallaPrincipal() })
        raiz.addView(titulo("Dispositivos y WiFi"))
        if (demo) raiz.addView(texto("🧪 MODO DEMOSTRACIÓN — datos de ejemplo", Color.parseColor("#FBBF24")))
        val fechaTxt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "MX"))
            .format(Date(lectura.fechaEpochMs))
        raiz.addView(texto(
            if (lectura.desdeCache) "🗄️ Última lectura guardada · $fechaTxt"
            else "Lectura de ahora · $fechaTxt", suave, 13f))
        fun conteo(v: Int?) = v?.toString() ?: "—"
        raiz.addView(fila(
            tarjeta(listOf(
                texto("WI-FI 2.4 GHZ", acento, 13f),
                titulo(conteo(s.conteo24), 28f),
                texto("activos" + (s.ssid24?.let { " · $it" } ?: ""), suave, 13f))),
            tarjeta(listOf(
                texto("WI-FI 5 GHZ", acento, 13f),
                titulo(conteo(s.conteo5), 28f),
                texto("activos" + (s.ssid5?.let { " · $it" } ?: ""), suave, 13f)))))
        raiz.addView(fila(
            tarjeta(listOf(
                texto("CABLE", acento, 13f),
                titulo(conteo(s.conteoCable), 24f),
                texto("activos por Ethernet", suave, 13f))),
            tarjeta(listOf(
                texto("SIN BANDA", acento, 13f),
                titulo(conteo(s.conteoSinBanda), 24f),
                texto("activos sin clasificar", suave, 13f)))))
        if (s.dispositivosMotivo != null) raiz.addView(tarjeta(listOf(
            texto("Nota de la lectura", acento),
            texto(s.dispositivosMotivo + ".", suave, 14f))))
        val activos = lectura.dispositivos.filter { it.activo }
        val inactivos = lectura.dispositivos.filter { !it.activo }
        fun filaDispositivo(d: Dispositivo) = texto(
            (if (d.activo) "🟢 " else "⚪ ") + d.nombre + " · " + d.tipo +
                " · " + d.banda +
                (d.interfaz?.let { " ($it)" } ?: "") +
                (d.ip?.let { " · $it" } ?: "") +
                (d.ssid?.let { " · $it" } ?: "") +
                if (d.activo) "" else " · inactivo",
            if (d.activo) texto else suave, 15f)
        raiz.addView(tarjeta(
            listOf(texto("Activos · ${activos.size}", acento)) +
                if (activos.isEmpty()) listOf(texto(
                    if (s.conteo24 == null)
                        "En construcción: aún no hay lectura segura de dispositivos."
                    else "Ningún dispositivo activo en esta lectura.", suave))
                else activos.map { filaDispositivo(it) }))
        if (inactivos.isNotEmpty()) raiz.addView(tarjeta(
            listOf(texto("Inactivos o conocidos · ${inactivos.size}", acento)) +
                inactivos.map { filaDispositivo(it) }))
        raiz.addView(texto("Fuente: device_cfg de la página de " +
            "dispositivos del panel, solo lectura. Nombre, IP y SSID " +
            "solo se muestran en tu teléfono.", suave, 13f))
        if (onActualizar != null) raiz.addView(boton("Actualizar lectura") {
            autoConectar = true; pantallaPrincipal()
        })
        raiz.addView(boton("Copiar diagnóstico para Lalo") { copiarDiagnostico() })
    }

    /** Sección 2 (0.4.0): Internet/WAN desde variables del panel. */
    private fun pantallaInternet(lectura: Lectura, demo: Boolean, onActualizar: (() -> Unit)?) {
        val s = lectura.salud
        raiz.removeAllViews()
        raiz.addView(boton("← Volver al dashboard") { pantallaPrincipal() })
        raiz.addView(titulo("Internet"))
        if (demo) raiz.addView(texto("🧪 MODO DEMOSTRACIÓN — datos de ejemplo", Color.parseColor("#FBBF24")))
        val fechaTxt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "MX"))
            .format(Date(lectura.fechaEpochMs))
        raiz.addView(texto(
            if (lectura.desdeCache) "🗄️ Última lectura guardada · $fechaTxt"
            else "Lectura de ahora · $fechaTxt", suave, 13f))
        raiz.addView(tarjeta(listOf(
            texto("ESTADO DE LA CONEXIÓN", acento, 13f),
            titulo(when (s.internetOk) { true -> "Conectado"; false -> "Sin conexión"; null -> "sin dato" }, 30f),
            texto("Tipo: " + (s.wanTipo ?: "sin dato") +
                (s.wanEstado?.let { " · $it" } ?: ""), suave, 14f),
            texto("Tiempo de actividad: " + (s.uptime ?: "sin dato"), suave, 14f))))
        raiz.addView(tarjeta(listOf(
            texto("Detalle WAN", acento),
            texto("IP pública: " + (s.wanIp ?: "sin dato"), suave, 14f),
            texto("Puerta de enlace: " + (s.wanGateway ?: "sin dato"), suave, 14f),
            texto("DNS: " + (s.wanDns ?: "sin dato"), suave, 14f),
            texto("Fuente: página WAN del panel, solo lectura. La IP " +
                "pública solo se muestra aquí, en tu teléfono.", suave, 13f))))
        if (onActualizar != null) raiz.addView(boton("Actualizar lectura") {
            autoConectar = true; pantallaPrincipal()
        })
        raiz.addView(boton("Copiar diagnóstico para Lalo") { copiarDiagnostico() })
    }

    /** Sección 1 (0.3.1): estado de la fibra óptica con datos reales. */
    private fun pantallaFibra(lectura: Lectura, demo: Boolean, onActualizar: (() -> Unit)?) {
        val s = lectura.salud
        raiz.removeAllViews()
        raiz.addView(boton("← Volver al dashboard") { pantallaPrincipal() })
        raiz.addView(titulo("Fibra óptica"))
        if (demo) raiz.addView(texto("🧪 MODO DEMOSTRACIÓN — datos de ejemplo", Color.parseColor("#FBBF24")))
        val fechaTxt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "MX"))
            .format(Date(lectura.fechaEpochMs))
        raiz.addView(texto(
            if (lectura.desdeCache) "🗄️ Última lectura guardada · $fechaTxt"
            else "Lectura de ahora · $fechaTxt", suave, 13f))
        raiz.addView(tarjeta(listOf(
            texto("SEÑAL RECIBIDA (RX · 1490 nm)", acento, 13f),
            titulo(s.rxDbm?.let { "%.1f dBm".format(it) } ?: "sin dato", 34f),
            texto(s.semaforo(), suave, 15f),
            texto("Umbrales del módem: " +
                (s.umbralInferiorDbm?.let { "%.1f".format(it) } ?: "sin dato") + " a " +
                (s.umbralSuperiorDbm?.let { "%.1f dBm".format(it) } ?: "sin dato"), suave, 13f))))
        raiz.addView(fila(
            tarjeta(listOf(
                texto("ENVIADA (TX · 1310 nm)", acento, 13f),
                titulo(s.txDbm?.let { "%.1f dBm".format(it) } ?: "sin dato", 22f))),
            tarjeta(listOf(
                texto("TEMPERATURA", acento, 13f),
                titulo(s.temperaturaOptica ?: "sin dato", 22f)))))
        raiz.addView(tarjeta(listOf(
            texto("Detalle del módulo óptico", acento),
            texto("Estado óptico: " + (s.estadoOptico ?: "sin dato"), suave, 14f),
            texto("Corriente del láser: " + (s.corrienteLaserUa?.let { "$it uA" } ?: "sin dato"), suave, 14f),
            texto("Voltaje: " + (s.voltajeOpticoUv?.let { "$it uV" } ?: "sin dato"), suave, 14f),
            texto("Errores: " + (s.erroresOpticos ?: "sin dato"), suave, 14f),
            texto("Fuente: página de estado GPON del panel, solo lectura.", suave, 13f))))
        if (onActualizar != null) raiz.addView(boton("Actualizar lectura") {
            autoConectar = true; pantallaPrincipal()
        })
        raiz.addView(boton("Copiar diagnóstico para Lalo") { copiarDiagnostico() })
    }
}

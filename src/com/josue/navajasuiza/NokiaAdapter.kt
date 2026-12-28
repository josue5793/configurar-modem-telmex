package com.josue.navajasuiza

import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Base64

/**
 * Adaptador para Nokia G-1425G-A (lectura + reinicio confirmado) para Nokia G-1425G-A (Infinitum/Telmex).
 *
 * El login del panel es <form action="javascript:submit();"> con campos
 * name/pswd: el destino real y la posible transformación de la clave los
 * fija la función submit() en los scripts de la página. Este adaptador
 * descarga esos scripts, los analiza y prueba estrategias en orden.
 * Ya autenticado lee las rutas CGI reales del firmware. No envía ninguna
 * petición que modifique configuración. La contraseña nunca se registra
 * en el diagnóstico.
 */
class NokiaG1425GAdapter : ModemAdapter {

    // 0.5.3: jar propio tal cual (ver SesionCookies). CookieManager
    // re-interpretaba valores, perdía cookies combinadas y podía
    // duplicar sid; el módem contestó «invalid parameter in the
    // coookie» al reinicio de la 0.5.2.
    private val cookies = SesionCookies()
    // 0.5.3 (Richard): X-SID del login reenviado como cabecera.
    private var xSid: String? = null
    private val diagnostico = mutableListOf<String>()
    var progreso: (String) -> Unit = {}
    @Volatile var cancelado: Boolean = false
    /** true si el último login cifrado dio 299 (aunque falte X-SID). */
    private var ultimoLogin299: Boolean = false
    private var decKeyB64: String? = null
    private var decIvB64: String? = null

    private fun pedir(url: String, post: Map<String, String>? = null,
                      registrar: Boolean = true,
                      timeoutLecturaMs: Int = 30000): Pair<Int, String> {
        val t0 = System.currentTimeMillis()
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 8000
        con.readTimeout = timeoutLecturaMs
        con.instanceFollowRedirects = true
        con.setRequestProperty("User-Agent", "ConfigurarModemTelmex/${Actualizacion.VERSION_ACTUAL} (solo lectura)")
        con.setRequestProperty("Referer", url.substringBeforeLast("/") + "/")
        cookies.cabecera()?.let { con.setRequestProperty("Cookie", it) }
        xSid?.let { con.setRequestProperty("X-SID", it) }
        if (post != null) {
            con.requestMethod = "POST"
            con.doOutput = true
            con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            val cuerpo = post.entries.joinToString("&") {
                URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
            }
            con.outputStream.use { it.write(cuerpo.toByteArray(Charsets.UTF_8)) }
        }
        val codigo = con.responseCode
        val recibidas = cookies.absorber(
            con.headerFields.entries.firstOrNull {
                it.key.equals("Set-Cookie", ignoreCase = true) }?.value)
        con.headerFields.entries.firstOrNull {
            it.key.equals("X-SID", true) }?.value?.firstOrNull()?.let { xSid = it }
        val flujo = if (codigo in 200..399) con.inputStream else con.errorStream
        val bytes = flujo?.readBytes() ?: ByteArray(0)
        var texto = String(bytes, Charsets.UTF_8)
        if (texto.contains('�')) texto = String(bytes, Charsets.ISO_8859_1)
        texto = CryptoLogin.descifrarRespuesta(texto, decKeyB64, decIvB64)
        if (registrar) {
            diagnostico.add(
                "${if (post == null) "GET" else "POST"} ${url.substringAfter(hostDe(url))} → $codigo (${bytes.size} bytes, ${System.currentTimeMillis()-t0} ms)")
            // Solo nombres y longitudes, nunca valores (0.5.3).
            if (recibidas != "(ninguna)") diagnostico.add(
                "Cookies recibidas en ${url.substringAfter(hostDe(url))}: " +
                    "$recibidas · jar ahora: ${cookies.resumen()}")
        }
        return codigo to texto
    }

    /**
     * POST con cuerpo crudo ya codificado; devuelve código, texto y
     * headers. Con [ajaxJquery] replica las cabeceras que manda
     * $.ajax en el navegador (0.5.2): X-Requested-With, Accept,
     * Referer de la página que llama, Origin y Content-Type de
     * formulario. La 0.5.1 mandaba Referer de la raíz y sin Accept;
     * el módem respondió 200 sin `msg` y no se reinició.
     */
    private fun pedirCrudo(url: String, cuerpo: String,
                           ajaxJquery: Boolean = false,
                           referer: String? = null):
            Triple<Int, String, Map<String?, List<String>>> {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 10000
        con.readTimeout = 30000
        con.instanceFollowRedirects = false
        con.requestMethod = "POST"
        con.doOutput = true
        con.setRequestProperty("User-Agent", "ConfigurarModemTelmex/${Actualizacion.VERSION_ACTUAL} (solo lectura)")
        con.setRequestProperty("Referer",
            referer ?: (url.substringBeforeLast("/") + "/"))
        con.setRequestProperty("Content-Type",
            if (ajaxJquery) "application/x-www-form-urlencoded"
            else "application/x-www-form-urlencoded; charset=UTF-8")
        con.setRequestProperty("X-Requested-With", "XMLHttpRequest")
        if (ajaxJquery) {
            con.setRequestProperty("Accept", "*/*")
            val u = URL(url)
            con.setRequestProperty("Origin", "${u.protocol}://${u.host}" +
                if (u.port > 0) ":${u.port}" else "")
        }
        val enviadas = cookies.resumen()
        cookies.cabecera()?.let { con.setRequestProperty("Cookie", it) }
        xSid?.let { con.setRequestProperty("X-SID", it) }
        con.outputStream.use { it.write(CryptoLogin.cuerpoForm(cuerpo)) }
        val codigo = con.responseCode
        val recibidas = cookies.absorber(
            con.headerFields.entries.firstOrNull {
                it.key.equals("Set-Cookie", ignoreCase = true) }?.value)
        con.headerFields.entries.firstOrNull {
            it.key.equals("X-SID", true) }?.value?.firstOrNull()?.let { xSid = it }
        val flujo = if (codigo in 200..399) con.inputStream else con.errorStream
        val bytes = flujo?.readBytes() ?: ByteArray(0)
        diagnostico.add("POST ${url.substringAfter(hostDe(url))} → $codigo (${bytes.size} bytes)")
        // Solo nombres y longitudes, nunca valores (0.5.3).
        diagnostico.add("Cookies enviadas en POST " +
            "${url.substringAfter(hostDe(url))}: $enviadas · " +
            "recibidas: $recibidas · jar ahora: ${cookies.resumen()}")
        return Triple(codigo, String(bytes, Charsets.UTF_8), con.headerFields)
    }

    private fun hostDe(url: String): String =
        url.removePrefix("http://").removePrefix("https://").substringBefore("/")

    private fun transformar(clave: String, como: String): String = when (como) {
        "md5", "sha1", "sha256" -> {
            val algo = when (como) { "md5" -> "MD5"; "sha1" -> "SHA-1"; else -> "SHA-256" }
            MessageDigest.getInstance(algo).digest(clave.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }
        "base64" -> Base64.getEncoder().encodeToString(clave.toByteArray(Charsets.UTF_8))
        else -> clave
    }

    private fun absoluta(base: String, ruta: String): String = when {
        ruta.startsWith("http://") || ruta.startsWith("https://") -> ruta
        ruta.startsWith("/") -> base + ruta
        else -> "$base/$ruta"
    }

    /** Intenta autenticar. Devuelve true si la sesión quedó activa. */
    private fun autenticar(base: String, usuario: String, contrasena: String,
                           paginaLogin: String): Boolean {
        val form = Parser.formularioLogin(paginaLogin)
        val campoUsuario = form?.campoUsuario ?: "name"
        val campoClave = form?.campoContrasena ?: "pswd"
        val ocultos = form?.ocultos ?: emptyMap()
        diagnostico.add("Formulario: campos $campoUsuario/$campoClave, " +
            "ocultos=${ocultos.keys}, action=${form?.accion ?: "(sin form)"}")

        // Descargar scripts de la página de login y analizar submit()
        val rutasScripts = Parser.scriptsEn(paginaLogin)
        diagnostico.add("Scripts del login: " +
            if (rutasScripts.isEmpty()) "(ninguno externo)" else rutasScripts.joinToString(", "))
        val textos = Parser.scriptsEnLinea(paginaLogin).toMutableList()
        val scriptsDescargados = linkedMapOf<String, String>()
        // Vía rápida 0.2.1: si nonce/token/pubkey ya vienen en la página,
        // no descargar los 5 scripts (jquery pesa 287 KB y el panel tarda
        // 2-8 s por petición: era gran parte del «Conectando…» eterno).
        val viaRapida = CryptoLogin.extraerDatos(listOf(paginaLogin) + textos) != null &&
            paginaLogin.contains("crypto_page")
        if (viaRapida) diagnostico.add("Vía rápida: datos de login en la página, sin descargar scripts.")
        for (ruta in if (viaRapida) emptyList() else rutasScripts.take(8)) {
            runCatching {
                val (codigo, js) = pedir(absoluta(base, ruta))
                if (codigo in 200..299 && js.isNotBlank()) {
                    textos.add(js)
                    scriptsDescargados[ruta] = js
                }
            }
        }
        val planCrudo = Parser.analizarSubmit(textos)
        val plan = if (viaRapida && planCrudo.transformacion != "cifrado")
            Parser.PlanLogin("/login.cgi", "cifrado", planCrudo.fragmento, planCrudo.submitCompleto)
        else planCrudo
        diagnostico.add("submit(): destino=${plan.destino ?: "(no descubierto)"}, " +
            "transformación=${plan.transformacion}")
        diagnostico.add("Fragmento submit(): ${plan.fragmento}")

        // Estrategias en orden, sin repetir y con tope para no bloquear la cuenta
        val estrategias = linkedSetOf<Pair<String, String>>()
        if (plan.destino != null) estrategias.add(plan.destino to plan.transformacion)
        if (form != null && form.accion.isNotBlank() &&
            !form.accion.startsWith("javascript:", ignoreCase = true))
            estrategias.add(form.accion to plan.transformacion)
        estrategias.add("/" to "plano")
        if (plan.transformacion != "md5") estrategias.add((plan.destino ?: "/") to "md5")
        estrategias.add("/login.cgi" to "plano")

        if (plan.transformacion == "cifrado") {
            // Login cifrado exacto (diagnóstico 26-dic-2026): un solo
            // intento por toque, sin reintentos en ráfaga.
            val datos = CryptoLogin.extraerDatos(listOf(paginaLogin) + textos)
            if (datos == null) {
                diagnostico.add("Login cifrado: no se pudo extraer nonce/token/pubkey " +
                    "de la página en vivo; no se intentó ninguna clave.")
            } else {
                diagnostico.add("Login cifrado exacto: POST /login.cgi " +
                    "(AES-CBC + RSA PKCS#1 v1.5, un solo intento)")
                val peticion = CryptoLogin.construirPeticion(datos, usuario, contrasena)
                val (codigo, _, headers) = runCatching {
                    pedirCrudo(absoluta(base, plan.destino ?: "/login.cgi"), peticion.cuerpo)
                }.getOrElse { Triple(-1, "", emptyMap()) }
                val sid = headers.entries.firstOrNull {
                    it.key.equals("X-SID", ignoreCase = true)
                }?.value?.firstOrNull()
                if (sid != null) xSid = sid
                diagnostico.add("Respuesta login cifrado: HTTP $codigo" +
                    if (sid != null) ", X-SID presente" else ", sin X-SID")
                if (codigo == 299) {
                    ultimoLogin299 = true
                    decKeyB64 = peticion.decKeyB64
                    decIvB64 = peticion.decIvB64
                    // 0.3.2: 299 + X-SID = sesión abierta, sin sonda
                    // bloqueante. En 0.3.1 la sonda overview.cgi falló
                    // por timeout (panel lento) y se mostró «rechazó el
                    // acceso» pese al login correcto. La lectura CGI
                    // posterior es la verificación, con reintento sin
                    // re-login si tarda.
                    if (Parser.sesionAbierta(codigo, sid, -1, "")) {
                        diagnostico.add("Sesión abierta confirmada (299 + X-SID).")
                        return true
                    }
                    diagnostico.add("Login 299 sin X-SID: sesión no confirmada, no es rechazo de credenciales.")
                }
            }
        }
        for ((destino, como) in if (plan.transformacion == "cifrado") emptyList() else estrategias.take(4)) {
            val datos = ocultos.toMutableMap()
            datos[campoUsuario] = usuario
            datos[campoClave] = transformar(contrasena, como)
            diagnostico.add("Intento de login: POST $destino (clave $como)")
            val (codigo, respuesta) = runCatching { pedir(absoluta(base, destino), datos) }
                .getOrElse { -1 to "" }
            if (codigo in 200..399 && Parser.pareceAutenticado(respuesta)) return true
            if (codigo in 200..399 && !Parser.pareceLogin(respuesta)) {
                // Respuesta ambigua: comprobar con una ruta CGI conocida
                val (c2, sonda) = runCatching { pedir("$base/device_status.cgi") }
                    .getOrElse { -1 to "" }
                if (c2 in 200..299 && !Parser.pareceLogin(sonda)) return true
            }
        }
        diagnostico.add("Cookies tras intentos: ${cookies.resumen()}")

        // Diagnóstico ampliado solo cuando el login falla: código del panel
        // para descifrar el protocolo exacto. Sin contraseñas ni tokens:
        // sanitizarCompleto redacta password/token/nonce; pubkey es pública.
        diagnostico.add("--- Diagnóstico ampliado: código del panel, sin contraseñas ni tokens ---")
        val cryptoPage = scriptsDescargados.entries
            .firstOrNull { it.key.lowercase().contains("crypto_page") }
        if (cryptoPage != null) {
            diagnostico.add("crypto_page.js completo (${cryptoPage.key}):\n" +
                Parser.sanitizarCompleto(cryptoPage.value))
        } else {
            diagnostico.add("crypto_page.js: (no se descargó; scripts vistos: " +
                scriptsDescargados.keys.joinToString(", ") + ")")
        }
        val pubkey = Parser.extraerPubkey(listOf(paginaLogin) + textos)
        diagnostico.add("pubkey: " + if (pubkey != null)
            "presente (${pubkey.length} caracteres, valor omitido)"
            else "no encontrada en la página ni en sus scripts")
        if (plan.submitCompleto.isNotBlank()) {
            diagnostico.add("submit() completo (sanitizado):\n" + plan.submitCompleto)
        }
        diagnostico.add("--- Fin del diagnóstico ampliado ---")
        return false
    }

    /**
     * Reinicio (Mantenimiento, sección 11): captura el formulario real de
     * reboot.cgi autenticado y lo envía UNA sola vez. Solo debe llamarse
     * tras confirmación reforzada de Josué en su teléfono. Después espera
     * y verifica que el panel vuelve. Nunca se ejecuta en pruebas locales.
     */
    fun reiniciar(host: String, usuario: String, contrasena: String): ResultadoReinicio {
        val base = "http://$host"
        // Sesión limpia: ninguna cookie de intentos anteriores.
        cookies.limpiar(); xSid = null
        // Diagnóstico del intento, sanitizado al salir: solo pasos,
        // códigos y nombres de campos; nunca valores ni credenciales.
        diagnostico.add("Reinicio solicitado desde Mantenimiento tras " +
            "confirmación reforzada en dos pasos de Josué (0.5.3).")
        return try {
            progreso("Abriendo sesión para mantenimiento…")
            val (_, inicio) = pedir("$base/")
            if (!Parser.pareceAutenticado(inicio) && !autenticar(base, usuario, contrasena, inicio))
                return ResultadoReinicio.Error("No se pudo abrir sesión; no se envió ningún reinicio.", Parser.sanitizarDiagnostico(diagnostico))
            progreso("Capturando el formulario de reinicio…")
            val (codigoForm, pagina) = pedir("$base/reboot.cgi")
            if (codigoForm !in 200..299 || Parser.pareceLogin(pagina))
                return ResultadoReinicio.Error("El panel no entregó la página de reinicio (HTTP $codigoForm); no se envió nada.", Parser.sanitizarDiagnostico(diagnostico))
            diagnostico.addAll(Parser.diagnosticoPaginaReinicio(pagina))
            diagnostico.add("Sesión reinicio: cookies=" +
                cookies.nombres().joinToString(",").ifEmpty { "(ninguna)" } +
                ", X-SID=" + if (xSid != null) "presente y reenviado" else "ausente")
            progreso("Enviando reinicio (un solo envío)…")
            // Envío exacto de la consola de Josué (0.5.1): sin
            // formulario, POST /reboot.cgi?reboot con cuerpo "data",
            // una sola vez. En la prueba real devolvió 200 con 113
            // bytes, sin msg, y no reinició: la 0.5.2 manda las
            // cabeceras AJAX de jQuery y captura la respuesta
            // sanitizada para ver qué contestó el módem. Respaldo:
            // formulario capturado si el firmware cambiara. Sin
            // reconocimiento no se envía nada.
            val codigo: Int
            if (Parser.reinicioExacto(pagina)) {
                diagnostico.add("Reinicio exacto reconocido: botón do_reboot, " +
                    "POST /reboot.cgi?reboot, cuerpo data (evidencia de consola).")
                diagnostico.add("Envío reinicio como AJAX jQuery: " +
                    "Content-Type=application/x-www-form-urlencoded, " +
                    "Accept=*/*, X-Requested-With=XMLHttpRequest, " +
                    "Referer=/reboot.cgi, Origin del módem, X-SID reenviado si existe, cuerpo " +
                    "data (4 bytes), un solo envío.")
                val (c, respuestaCruda, headers) = pedirCrudo(
                    "$base/reboot.cgi?reboot", "data",
                    ajaxJquery = true, referer = "$base/reboot.cgi")
                codigo = c
                val respuesta = CryptoLogin.descifrarRespuesta(
                    respuestaCruda, decKeyB64, decIvB64)
                val msg = Parser.msgReinicio(respuesta)
                diagnostico.addAll(Parser.diagnosticoRespuestaReinicio(
                    codigo, respuesta, headers))
                if (msg == "qtnupgrading") {
                    return ResultadoReinicio.Error(
                        "La placa WiFi (QTN) se está actualizando: el panel pide " +
                        "esperar 2 minutos y volver a intentarlo. No se reinició nada.",
                        Parser.sanitizarDiagnostico(diagnostico))
                }
            } else {
                val form = Parser.formularioReinicio(pagina)
                    ?: return ResultadoReinicio.Error("No se reconoció el mecanismo de reinicio; no se envió nada. Copia el diagnóstico para Lalo.",
                        Parser.sanitizarDiagnostico(diagnostico + Parser.estructura(mapOf("/reboot.cgi" to pagina))))
                diagnostico.add("Formulario reinicio capturado: destino=${form.accion}, método=${form.metodo}, campos=${form.campos.keys}")
                val destino = absoluta(base, form.accion)
                codigo = if (form.metodo == "GET" && form.campos.isEmpty()) pedir(destino).first
                    else pedir(destino, form.campos).first
                diagnostico.add("Reinicio enviado una vez: HTTP $codigo.")
            }
            diagnostico.add("Esperando a que el panel caiga y vuelva…")
            // Verificación de regreso: se espera a que el panel deje
            // de responder y vuelva; responder al instante no prueba
            // el reinicio. Si nunca cae en 60 s, se reporta incierto
            // y no se reenvía nada a ciegas.
            val inicioEspera = System.currentTimeMillis()
            val limite = inicioEspera + 240_000
            var intento = 0
            var vioCaida = false
            while (System.currentTimeMillis() < limite && !cancelado) {
                Thread.sleep(5000); intento++
                val segundos = (System.currentTimeMillis() - inicioEspera) / 1000
                progreso("Esperando al módem… $segundos s")
                val responde = runCatching {
                    val (c, html) = pedir("$base/", registrar = false)
                    c in 200..299 && html.isNotBlank()
                }.getOrDefault(false)
                if (!responde && !vioCaida) {
                    vioCaida = true
                    diagnostico.add("El panel dejó de responder tras " +
                        "~$segundos s (reiniciando).")
                }
                if (responde && vioCaida) {
                    diagnostico.add("Panel respondió de nuevo tras " +
                        "~$segundos s.")
                    return ResultadoReinicio.Ok("El módem se reinició y el panel ya responde. Toca «Conectar y revisar» para ver el tablero.",
                        Parser.sanitizarDiagnostico(diagnostico))
                }
                if (responde && !vioCaida && segundos >= 60) {
                    diagnostico.add("El panel nunca dejó de responder " +
                        "en 60 s: no se confirma que haya reiniciado.")
                    return ResultadoReinicio.Error("Se envió el reinicio una vez, pero el panel nunca dejó de responder: no se confirma el reinicio. No lo reenvíes a ciegas; copia el diagnóstico para Lalo.",
                        Parser.sanitizarDiagnostico(diagnostico))
                }
            }
            ResultadoReinicio.Error("Se envió el reinicio una vez, pero el panel no respondió en 4 minutos. Revisa las luces del módem y tu WiFi; no reenvíes el reinicio a ciegas.",
                Parser.sanitizarDiagnostico(diagnostico))
        } catch (e: Exception) {
            ResultadoReinicio.Error("No se completó el reinicio: ${e.message}. Si el módem está reiniciando, espera unos minutos.",
                Parser.sanitizarDiagnostico(diagnostico))
        }
    }

    override fun leer(host: String, usuario: String, contrasena: String): Resultado {
        val base = "http://$host"
        // Sesión limpia: ninguna cookie de lecturas anteriores.
        cookies.limpiar(); xSid = null
        try {
            progreso("1/4 Abriendo la página del módem…")
            val (_, inicio) = pedir("$base/")
            var autenticado = Parser.pareceAutenticado(inicio)
            if (!autenticado) {
                progreso("2/4 Iniciando sesión cifrada…")
                autenticado = autenticar(base, usuario, contrasena, inicio)
                if (!autenticado) {
                    // «Rechazó» solo si el login no dio 299 (0.3.2).
                    return Resultado.Error(
                        if (ultimoLogin299)
                            "El módem aceptó el inicio de sesión pero no confirmó la sesión " +
                                "(panel lento). Toca «Reintentar»; no es tu contraseña."
                        else
                            "El módem rechazó el acceso. Revisa usuario y contraseña del panel " +
                                "(no es la clave WiFi). Si son correctos, usa «Copiar diagnóstico» " +
                                "y mándaselo a Lalo.",
                        diagnostico.toList())
                }
            }

            // Rutas CGI reales del firmware (verificadas en el panel de Josué)
            // Rutas verificadas en casa 26-dic-2026 (200). La vieja
            // /show_lan_status.cgi daba 404; la correcta es lan_status?lan.
            // Esenciales del tablero (0.2.1): 4 CGI en paralelo en vez de
            // 6 secuenciales. device_status/lan?lan quedan fuera del
            // camino crítico (modelo/SSID ya vienen en overview).
            val rutaDispositivos = "/lan_status.cgi?wlan"
            val nombres = mapOf(
                "/overview.cgi" to "visión general", "/wan_status.cgi?gpon" to "fibra",
                "/show_wan_status.cgi?ipv4" to "Internet (WAN)",
                rutaDispositivos to "dispositivos")

            // 0.4.2 (evidencia de Josué en 0.4.1): overview tardó
            // 26679 ms y lan_status.cgi?wlan murió por timeout tras él.
            // El panel atiende lento y en serie: pedir en paralelo solo
            // encola. Orden prioritario secuencial: fibra, Internet,
            // dispositivos y overview opcional al final con timeout
            // corto; su fallo no bloquea ninguna tarjeta esencial.
            val fallosPagina = linkedMapOf<String, String>()
            val resumenPagina = linkedMapOf<String, String>()
            fun descargar(rutas: List<String>): MutableMap<String, String> {
                val paginas = mutableMapOf<String, String>()
                val inicioTotal = System.currentTimeMillis()
                for (ruta in rutas) {
                    if (cancelado) break
                    val opcional = ruta == "/overview.cgi"
                    if (opcional && System.currentTimeMillis() - inicioTotal > 60000) {
                        fallosPagina[ruta] = "omitida por tiempo total"
                        resumenPagina[ruta] = "Página $ruta: omitida (opcional, " +
                            "la lectura esencial ya tardó demasiado)"
                        continue
                    }
                    progreso("3/4 Leyendo ${nombres[ruta] ?: ruta}…")
                    val t0 = System.currentTimeMillis()
                    val timeout = when (ruta) {
                        "/overview.cgi" -> 12000
                        "/lan_status.cgi?wlan" -> 35000
                        "/show_wan_status.cgi?ipv4" -> 25000
                        else -> 20000
                    }
                    runCatching {
                        val (codigo, html) = pedir(base + ruta,
                            timeoutLecturaMs = timeout)
                        val ms = System.currentTimeMillis() - t0
                        val util = codigo in 200..299 && html.length > 100 &&
                            !Parser.pareceLogin(html)
                        if (util) {
                            paginas[ruta] = html
                            fallosPagina.remove(ruta)
                        } else fallosPagina[ruta] =
                            if (Parser.pareceLogin(html)) "devolvió login"
                            else "HTTP $codigo"
                        resumenPagina[ruta] = "Página $ruta → $codigo, " +
                            "${html.length} caracteres, $ms ms, " +
                            if (util) "útil" else "no útil (${fallosPagina[ruta]})"
                        progreso("3/4 Leyendo ${nombres[ruta] ?: ruta}… listo")
                    }.onFailure {
                        val ms = System.currentTimeMillis() - t0
                        fallosPagina[ruta] = it.javaClass.simpleName +
                            " tras $ms ms"
                        resumenPagina[ruta] = "Página $ruta: sin respuesta " +
                            "(${it.javaClass.simpleName}, $ms ms" +
                            if (opcional) ", opcional)" else ")"
                    }
                }
                return paginas
            }
            progreso("3/4 Leyendo fibra, Internet y dispositivos…")

            val rutasPrioritarias = listOf("/wan_status.cgi?gpon",
                "/show_wan_status.cgi?ipv4", rutaDispositivos, "/overview.cgi")
            var paginas = descargar(rutasPrioritarias)
            val esenciales = rutasPrioritarias.dropLast(1)
            if (esenciales.any { it !in paginas } && !cancelado &&
                paginas.isNotEmpty()) {
                // Reintento solo de esenciales faltantes, sin re-login
                // y sin overview: no volver a encolar tras la página lenta.
                val faltantes = esenciales.filter { it !in paginas }
                diagnostico.add("Reintento sin re-login de páginas esenciales " +
                    "faltantes: " + faltantes.joinToString(", "))
                paginas.putAll(descargar(faltantes))
            }
            if (paginas.isEmpty() && !cancelado) {
                progreso("3/4 El panel tardó; reintentando la lectura…")
                diagnostico.add("Lectura sin páginas: reintento sin re-login.")
                paginas = descargar(rutasPrioritarias)
            }
            // Sesión expirada a mitad de camino: reautenticar una vez
            if (paginas.isNotEmpty() && Parser.debeReautenticar(paginas.values)) {
                diagnostico.add("Sesión expirada o sin datos: reautenticando…")
                cookies.limpiar(); xSid = null
                val (_, login2) = pedir("$base/")
                if (autenticar(base, usuario, contrasena, login2)) {
                    paginas = descargar(rutasPrioritarias)
                }
            }

            progreso("4/4 Armando tu tablero…")
            val utiles = paginas.filterValues { !Parser.pareceLogin(it) }
            val salud = Parser.tablero(utiles)
            val dispositivos = utiles[rutaDispositivos]
                ?.let { Parser.dispositivosJs(it).lista }
                ?: Parser.dispositivos(
                    listOfNotNull(utiles[rutaDispositivos], utiles["/overview.cgi"]))
            // Registro sanitizado: conteos y semáforo, sin IP/MAC/SSID.
            val activosDisp = dispositivos.filter { it.activo }
            diagnostico.add("Lectura Fase 2: páginas útiles ${utiles.size}, " +
                "dispositivos ${dispositivos.size} reconocidos, " +
                "${activosDisp.size} activos " +
                "(2.4 GHz ${activosDisp.count { it.banda == "2.4 GHz" }}, " +
                "5 GHz ${activosDisp.count { it.banda == "5 GHz" }}, " +
                "cable ${activosDisp.count { it.banda == "Cable" }}, " +
                "sin banda ${activosDisp.count { it.banda == "Sin banda" || it.banda == "WiFi" }}), " +
                "RX ${salud.rxDbm?.let { "%.1f dBm".format(it) } ?: "sin dato"}, " +
                "WAN ${salud.wanEstado ?: "sin dato"}.")
            diagnostico.addAll(resumenPagina.values)
            diagnostico.addAll(Parser.estadoTarjetas(salud, dispositivos,
                utiles.keys, fallosPagina))
            diagnostico.addAll(Parser.estructura(utiles))
            if (utiles.isEmpty()) {
                return Resultado.Error(
                    "La sesión abrió pero el módem tardó y no entregó páginas de estado. Toca «Reintentar». " +
                        "Usa «Copiar diagnóstico» y mándaselo a Lalo.",
                    diagnostico.toList())
            }
            // Sesión abierta con datos parciales = tablero con «sin dato»,
            // nunca mensaje de rechazo pegado.
            return Resultado.Ok(Lectura(salud, dispositivos, diagnostico.toList()))
        } catch (e: UnknownHostException) {
            return Resultado.Error("No estás en la red de Casa: no se encontró el módem en $host.", diagnostico.toList())
        } catch (e: ConnectException) {
            return Resultado.Error("No estás en la red de Casa o el módem no responde en $host.", diagnostico.toList())
        } catch (e: SocketTimeoutException) {
            return Resultado.Error("El módem tardó demasiado en responder (timeout). Revisa que estés en tu WiFi y toca «Reintentar».", diagnostico.toList())
        } catch (e: Exception) {
            return Resultado.Error("Error de conexión: ${e.message}", diagnostico.toList())
        }
    }
}

object Demo {
    fun lectura(): Lectura = Lectura(
        Salud(true, -16.6, 2.3, "7 días, 6 h", "5 h 28 min", null, "G-1425G-A",
            temperaturaOptica = "45.0 °C", umbralInferiorDbm = -28.0,
            umbralSuperiorDbm = -8.0, corrienteLaserUa = "12000", voltajeOpticoUv = "3300000",
            ssid24 = "RedEjemplo24", ssid5 = "RedEjemplo5",
            conteo24 = 1, conteo5 = 2, conteoCable = 1, conteoSinBanda = 0),
        listOf(
            Dispositivo("Telefono-Ejemplo", "Teléfono", "5 GHz", "192.168.1.120", true),
            Dispositivo("TV-Ejemplo", "Televisión", "5 GHz", "192.168.1.121", true),
            Dispositivo("Camara-Ejemplo", "Cámara IP", "2.4 GHz", "192.168.1.122", true),
            Dispositivo("Deco-Ejemplo", "Equipo de red", "Cable", "192.168.1.252", true),
            Dispositivo("Tablet-Ejemplo", "Dispositivo", "2.4 GHz", "192.168.1.123", false)
        ),
        listOf("MODO DEMOSTRACIÓN: datos de ejemplo inventados, no es tu módem.")
    )
}

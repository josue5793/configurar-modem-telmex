package com.josue.navajasuiza

fun afirmar(cond: Boolean, nombre: String) {
    if (!cond) throw AssertionError("FALLO: $nombre")
    println("ok - $nombre")
}

fun main() {
    val estado = """
        <html><body><h1>GPON Home Gateway G-1425G-A</h1>
        <table>
        <tr><td>Estado WAN</td><td>Conectado</td></tr>
        <tr><td>Potencia recibida RX</td><td>-16.62 dBm</td></tr>
        <tr><td>Potencia enviada TX</td><td>2.32 dBm</td></tr>
        <tr><td>Tiempo de actividad</td><td>7 días, 6 h</td></tr>
        <tr><td>Errores</td><td>0</td></tr>
        </table></body></html>
    """.trimIndent()
    val s = Parser.salud(listOf(estado))
    afirmar(s.internetOk == true, "internet conectado")
    afirmar(s.rxDbm == -16.62, "RX parseado")
    afirmar(s.txDbm == 2.32, "TX parseado")
    afirmar(s.semaforo().contains("sana"), "semáforo verde")
    afirmar(Parser.salud(listOf("<p>RX -29.5 dBm</p>")).semaforo().contains("débil"), "semáforo rojo")
    afirmar(Parser.salud(listOf("<p>sin datos</p>")).rxDbm == null, "sin dato RX")

    val dispositivos = """
        <table>
        <tr><td>Nombre</td><td>IP</td><td>Interfaz</td><td>Estado</td></tr>
        <tr><td>Telefono-Ejemplo</td><td>192.168.1.120</td><td>SSID5 5 GHz</td><td>Activo</td></tr>
        <tr><td>TV-Ejemplo</td><td>192.168.1.121</td><td>SSID1 2.4 GHz</td><td>Inactivo</td></tr>
        <tr><td>Deco-Ejemplo</td><td>192.168.1.252</td><td>Ethernet LAN1</td><td>Activo</td></tr>
        </table>
    """.trimIndent()
    val lista = Parser.dispositivos(listOf(dispositivos))
    afirmar(lista.size == 3, "3 dispositivos")
    afirmar(lista.first { it.nombre == "Telefono-Ejemplo" }.banda == "5 GHz", "banda 5 GHz")
    afirmar(!lista.first { it.nombre == "TV-Ejemplo" }.activo, "TV inactiva")
    afirmar(lista.first { it.nombre == "Deco-Ejemplo" }.banda == "Cable", "cable")

    val login = """<form action="/login.cgi" method="post">
        <input type="hidden" name="token" value="abc">
        <input type="text" name="user">
        <input type="password" name="pass">
        </form>"""
    val f = Parser.formularioLogin(login)
    afirmar(f != null && f.accion == "/login.cgi" && f.campoUsuario == "user" && f.campoContrasena == "pass", "formulario login")
    afirmar(f!!.ocultos["token"] == "abc", "campo oculto")
    afirmar(Parser.pareceLogin(login), "parece login")
    afirmar(!Parser.pareceLogin(estado), "estado no parece login")
    // --- Login real del Nokia: form action="javascript:submit();" campos name/pswd ---
    val loginNokia = """<html><head><title>Terminal Óptica</title>
        <script src="/js/login.js"></script>
        <script>var x = 1;</script></head><body>
        <form action="javascript:submit();" method="post">
        <input type="text" name="name" value="TELMEX">
        <input type="password" name="pswd">
        <input type="button" value="Acceso" onclick="submit()">
        </form></body></html>"""
    val fn = Parser.formularioLogin(loginNokia)
    afirmar(fn != null && fn.campoUsuario == "name" && fn.campoContrasena == "pswd", "campos name/pswd")
    afirmar(Parser.pareceLogin(loginNokia), "login Terminal Óptica")
    afirmar(Parser.scriptsEn(loginNokia) == listOf("/js/login.js"), "scripts externos")
    afirmar(Parser.scriptsEnLinea(loginNokia).size == 1, "script en línea")
    afirmar(!Parser.pareceAutenticado(loginNokia), "login no autenticado")
    afirmar(Parser.pareceAutenticado("<frame src=\"/device_status.cgi\">"), "autenticado CGI")

    val jsMd5 = """function submit() {
        var f = document.forms[0];
        f.pswd.value = hex_md5(f.pswd.value);
        f.action = "/login.cgi";
        f.submit();
    }"""
    val plan1 = Parser.analizarSubmit(listOf(jsMd5))
    afirmar(plan1.destino == "/login.cgi", "destino desde submit()")
    afirmar(plan1.transformacion == "md5", "transformación md5")

    val jsPlano = "function submit(){ document.forms[0].action='main.cgi'; document.forms[0].submit(); }"
    val plan2 = Parser.analizarSubmit(listOf(jsPlano))
    afirmar(plan2.destino == "main.cgi" && plan2.transformacion == "plano", "submit plano")

    val plan3 = Parser.analizarSubmit(listOf("var a=1;"))
    afirmar(plan3.destino == null && plan3.transformacion == "plano", "sin submit()")

    val frag = Parser.sanitizarJs("function submit(){ pswd.value = \"secreto123\"; }")
    afirmar(!frag.contains("secreto123"), "fragmento sanitizado")

    // --- Dispositivos estilo lan_status.cgi?wlan (wlan0/wlan1/eth, sin IP en una fila) ---
    val wlan = """
        <table>
        <tr><td>Nombre</td><td>MAC</td><td>Interfaz</td><td>IP</td><td>Estado</td></tr>
        <tr><td>Telefono-Ejemplo</td><td>AA:BB:CC:DD:EE:01</td><td>wlan1</td><td>192.168.1.120</td><td>Activo</td></tr>
        <tr><td>Camara-Ejemplo</td><td>AA:BB:CC:DD:EE:02</td><td>wlan0</td><td></td><td>Activo</td></tr>
        <tr><td>Deco-Ejemplo</td><td>AA:BB:CC:DD:EE:03</td><td>eth0</td><td>192.168.1.252</td><td>Inactivo</td></tr>
        </table>
    """.trimIndent()
    val listaWlan = Parser.dispositivos(listOf(wlan))
    afirmar(listaWlan.size == 3, "3 dispositivos wlan")
    afirmar(listaWlan.first { it.nombre == "Telefono-Ejemplo" }.banda == "5 GHz", "wlan1 es 5 GHz")
    afirmar(listaWlan.first { it.nombre == "Camara-Ejemplo" }.banda == "2.4 GHz", "wlan0 es 2.4 GHz")
    afirmar(listaWlan.first { it.nombre == "Deco-Ejemplo" }.banda == "Cable", "eth es cable")

    // --- Salud estilo wan_status.cgi?gpon ---
    val gpon = """<table>
        <tr><td>Potencia óptica recibida</td><td>-16.62 dBm</td></tr>
        <tr><td>Potencia óptica transmitida</td><td>2.32 dBm</td></tr>
        <tr><td>Tiempo de funcionamiento</td><td>7 días</td></tr></table>"""
    val sg = Parser.salud(listOf(gpon))
    afirmar(sg.rxDbm == -16.62 && sg.txDbm == 2.32 && sg.uptime == "7 días", "salud GPON")

    // --- Actualizador: comparación de versiones ---
    afirmar(Actualizacion.esNueva("v0.1.1-fase1", "0.1.0-fase1"), "0.1.1 es nueva")
    afirmar(!Actualizacion.esNueva("v0.1.0-fase1", "0.1.0-fase1"), "misma versión")
    afirmar(!Actualizacion.esNueva("v0.1.0-fase1", "0.1.1-fase1"), "versión vieja")
    afirmar(Actualizacion.esNueva("v1.0.0", "0.9.9-fase1"), "1.0.0 es nueva")
    afirmar(Actualizacion.comparar("0.2", "0.10") < 0, "comparación numérica")

    // --- Actualizador: parseo del Release de GitHub ---
    val json = """{"tag_name":"v0.1.1-fase1","name":"Navaja Suiza 0.1.1",
        "body":"Correcciones.\nSegunda línea.",
        "assets":[{"name":"Navaja-Suiza-fase1-0.1.1.apk","size":725000,
        "digest":"sha256:abcdef",
        "browser_download_url":"https://github.com/josue5793/navaja-suiza/releases/download/v0.1.1-fase1/Navaja-Suiza-fase1-0.1.1.apk"},
        {"name":"Source code (zip)","browser_download_url":"https://github.com/x/y/archive.zip"}]}"""
    val rel = Actualizacion.parsearRelease(json)
    afirmar(rel != null && rel.tag == "v0.1.1-fase1", "tag del release")
    afirmar(rel!!.urlApk!!.endsWith(".apk"), "url del apk")
    afirmar(rel.tamanoApk == 725000L, "tamaño del apk")
    afirmar(rel.digestApk == "sha256:abcdef", "digest del apk")
    afirmar(rel.notas.contains("Segunda línea"), "notas del release")
    afirmar(Actualizacion.parsearRelease("{}") == null, "json sin tag")


    // --- Login cifrado Nokia: crypto_page + pubkey + submit() completo ---
    val jsCifrado = """
        var pubkey = "-----BEGIN PUBLIC KEY-----MIIBIjANBg==-----END PUBLIC KEY-----";
        function submit() {
            var username = $(":input[id=username]").val();
            var password = $(":input[id=password]").val();
            var nonce = "NONCESECRETO123";
            var token = "TOKENSECRETO456";
            var postdata = '&username=' + username + '&password=' + password +
                '&csrf_token=' + token + '&nonce=' + nonce;
            var encryptdata = crypto_page.encrypt_post_data(pubkey, postdata);
            $.ajax({ url: '/login.cgi', type: 'POST', data: encryptdata });
        }
    """.trimIndent()
    val planCifrado = Parser.analizarSubmit(listOf(jsCifrado))
    afirmar(planCifrado.destino == "/login.cgi", "destino login cifrado")
    afirmar(planCifrado.transformacion == "cifrado", "transformación cifrado detectada")
    afirmar(planCifrado.submitCompleto.contains("encrypt_post_data"), "submit completo incluido")
    afirmar(!planCifrado.submitCompleto.contains("NONCESECRETO123"), "nonce redactado")
    afirmar(!planCifrado.submitCompleto.contains("TOKENSECRETO456"), "token redactado")
    afirmar(planCifrado.submitCompleto.contains("'&password=' + password"),
        "concatenación password intacta")
    val pk = Parser.extraerPubkey(listOf(jsCifrado))
    afirmar(pk != null && pk.contains("BEGIN PUBLIC KEY"), "pubkey extraída")
    val pk2 = Parser.extraerPubkey(listOf("var pubkey = 'ABC' + 'DEF';"))
    afirmar(pk2 != null && pk2.contains("ABC") && pk2.contains("DEF"), "pubkey concatenada")
    afirmar(Parser.extraerPubkey(listOf("var x = 1;")) == null, "sin pubkey")
    val cryptoSan = Parser.sanitizarCompleto(
        "var crypto_page = {}; crypto_page.encrypt_post_data = function(k, d) { return d; };")
    afirmar(cryptoSan.contains("encrypt_post_data"), "crypto_page sanitizado conserva código")


    // --- CryptoLogin 0.1.3: vectores contra lógica SJCL/JSEncrypt ---
    afirmar(CryptoLogin.base64urlEscape("ab+cd/ef==") == "ab-cd_ef..", "base64url_escape")
    afirmar(CryptoLogin.encodeURIComponent("a b+c/d~e") == "a%20b%2Bc%2Fd~e", "encodeURIComponent")
    val generador = java.security.KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }
    val par = generador.generateKeyPair()
    val pemPrueba = "-----BEGIN PUBLIC KEY-----\n" +
        java.util.Base64.getMimeEncoder(64, "\n".toByteArray())
            .encodeToString(par.public.encoded) + "\n-----END PUBLIC KEY-----"
    val aeskey = ByteArray(16) { it.toByte() }
    val iv = ByteArray(16) { (it + 16).toByte() }
    val cuerpo = CryptoLogin.encryptPostData(pemPrueba, "&username=admin&password=x", aeskey, iv)
    afirmar(cuerpo.startsWith("encrypted=1&ct=") && cuerpo.contains("&ck="), "formato encrypted=1")
    val ct = cuerpo.substringAfter("ct=").substringBefore("&")
    val ck = cuerpo.substringAfter("ck=")
    afirmar(!ct.contains("=") && !ct.contains("+") && !ct.contains("/"), "ct base64url sin padding")
    val claro = CryptoLogin.aesDescifrar(aeskey, iv,
        java.util.Base64.getUrlDecoder().decode(ct))
    afirmar(claro == "&username=admin&password=x", "AES-CBC ida y vuelta")
    val ckBytes = java.util.Base64.getDecoder().decode(
        ck.replace('-', '+').replace('_', '/').replace('.', '='))
    val rsaDec = javax.crypto.Cipher.getInstance("RSA/ECB/PKCS1Padding")
    rsaDec.init(javax.crypto.Cipher.DECRYPT_MODE, par.private)
    val aesinfo = String(rsaDec.doFinal(ckBytes), Charsets.UTF_8)
    afirmar(aesinfo == CryptoLogin.base64(aeskey) + " " + CryptoLogin.base64(iv),
        "ck RSA PKCS1 con aesinfo")
    val fixture = """
        <script>var pubkey = "$pemPrueba";
        function submit() { var nonce = "NONCE123"; var token ="TOKEN456"; }</script>
    """.trimIndent()
    val datos = CryptoLogin.extraerDatos(listOf(fixture))
    afirmar(datos != null && datos.nonce == "NONCE123" && datos.token == "TOKEN456",
        "parseo nonce/token/pubkey")
    val peticion = CryptoLogin.construirPeticion(datos!!, "admin", "clave con espacios+")
    afirmar(peticion.cuerpo.startsWith("encrypted=1&ct="), "petición login cifrado")
    afirmar(CryptoLogin.descifrarRespuesta("<html>ok</html>", peticion.decKeyB64, peticion.decIvB64)
        == "<html>ok</html>", "respuesta HTML no se toca")
    val cifrada = CryptoLogin.base64(CryptoLogin.aesCifrar(
        java.util.Base64.getDecoder().decode(peticion.decKeyB64),
        java.util.Base64.getDecoder().decode(peticion.decIvB64), "<html>sesión</html>"))
    afirmar(CryptoLogin.descifrarRespuesta(cifrada, peticion.decKeyB64, peticion.decIvB64)
        == "<html>sesión</html>", "aes_decrypt respuesta")


    // --- Corrección captura 0.1.3: 299 + X-SID transiciona a tablero ---
    afirmar(Parser.sesionAbierta(299, "sid-ejemplo", 200, "<html>overview</html>"),
        "299 + X-SID + sonda 200 = sesión abierta")
    afirmar(Parser.sesionAbierta(299, "sid-ejemplo", 200,
        "<html><input type=\"password\" name=\"nueva_clave\">clave de acceso</html>"),
        "299 + X-SID manda aunque la sonda mencione clave")
    afirmar(!Parser.sesionAbierta(299, null, 200, "ok"), "299 sin X-SID no basta")
    // Fixture 0.3.2: diagnóstico real Josué, sonda timeout HTTP -1
    afirmar(Parser.sesionAbierta(299, "sid-ejemplo", -1, ""),
        "299 + X-SID + sonda timeout = sesión abierta, nunca rechazo")
    afirmar(Parser.sesionAbierta(299, "sid-ejemplo", 404, ""),
        "299 + X-SID manda aunque la sonda falle")
    afirmar(!Parser.sesionAbierta(200, "sid", 200, "ok"), "200 sin 299 no es login cifrado")
    afirmar(!Parser.pareceLogin(
        "<html><a href=\"password.cgi\">Clave de acceso</a>" +
        "<input type=\"password\" name=\"nueva\"></html>"),
        "página autenticada con clave no parece login")
    afirmar(Parser.pareceLogin(loginNokia), "login real sí parece login")
    afirmar(!Parser.debeReautenticar(listOf(loginNokia, estado)),
        "una página útil basta, no reautenticar")
    afirmar(Parser.debeReautenticar(listOf(loginNokia)), "solo login = reautenticar")
    afirmar(Parser.debeReautenticar(emptyList()), "sin páginas = reautenticar")

    // --- Fase 2: fixtures sanitizadas tipo panel real ---
    val equipoFx = """<table>
        <tr><td>Modelo</td><td>G-1425G-A</td></tr>
        <tr><td>Versión de software</td><td>3FE49568LJLJ63</td></tr>
        <tr><td>Tiempo de actividad</td><td>2 h 12 min</td></tr></table>"""
    val generalFx = """<table>
        <tr><td>Internet</td><td>Conectado</td></tr>
        <tr><td>WiFi</td><td>On</td></tr>
        <tr><td>VoIP</td><td>On</td></tr>
        <tr><td>Dispositivos</td><td>16</td></tr></table>"""
    val gponFx = """<table>
        <tr><td>Potencia óptica recibida</td><td>-16.56 dBm</td></tr>
        <tr><td>Potencia óptica transmitida</td><td>2.32 dBm</td></tr>
        <tr><td>Temperatura</td><td>45 °C</td></tr></table>"""
    val wanFx = """<table>
        <tr><td>Estado de la conexión</td><td>Conectado</td></tr>
        <tr><td>Tipo</td><td>PPPoE</td></tr>
        <tr><td>Dirección IP</td><td>187.1.2.3</td></tr>
        <tr><td>Puerta de enlace</td><td>187.1.2.1</td></tr>
        <tr><td>DNS</td><td>8.8.8.8</td></tr></table>"""
    val lanFx = """<table>
        <tr><td>SSID 2.4 GHz</td><td>Red-Ejemplo</td></tr>
        <tr><td>SSID 5 GHz</td><td>Red-Ejemplo-5G</td></tr></table>"""
    val tablero = Parser.tablero(mapOf(
        "/device_status.cgi" to equipoFx, "/overview.cgi" to generalFx,
        "/wan_status.cgi?gpon" to gponFx, "/show_wan_status.cgi?ipv4" to wanFx,
        "/lan_status.cgi?lan" to lanFx))
    afirmar(tablero.rxDbm == -16.56 && tablero.txDbm == 2.32, "tablero fibra Rx/Tx")
    afirmar(tablero.firmware == "3FE49568LJLJ63", "tablero firmware")
    afirmar(tablero.wanEstado == "Conectado" && tablero.wanTipo == "PPPoE", "tablero WAN")
    afirmar(tablero.wanIp == "187.1.2.3" && tablero.wanDns == "8.8.8.8", "tablero IP/DNS")
    afirmar(tablero.wifiOk == true && tablero.voipOk == true, "tablero WiFi/VoIP")
    afirmar(tablero.totalDispositivosPanel == 16, "tablero total panel")
    afirmar(tablero.ssid24 == "Red-Ejemplo" && tablero.ssid5 == "Red-Ejemplo-5G", "tablero SSID")

    // Dispositivos con encabezados de banda sin wlan0/wlan1 en la fila
    val wlanSecciones = """
        <h2>WiFi 5 GHz</h2><table>
        <tr><td>Telefono-Ejemplo</td><td>AA:BB:CC:DD:EE:01</td><td>SSID5</td><td>192.168.1.120</td><td>Activo</td></tr></table>
        <h2>WiFi 2.4 GHz</h2><table>
        <tr><td>Camara-Ejemplo</td><td>AA:BB:CC:DD:EE:02</td><td>SSID1</td><td>192.168.1.122</td><td>Activo</td></tr></table>
        <h2>Ethernet</h2><table>
        <tr><td>Deco-Ejemplo</td><td>AA:BB:CC:DD:EE:03</td><td>eth0</td><td>192.168.1.252</td><td>Activo</td></tr></table>
    """.trimIndent()
    val porSeccion = Parser.dispositivos(listOf(wlanSecciones))
    afirmar(porSeccion.size == 3, "dispositivos por sección")
    afirmar(porSeccion.first { it.nombre == "Telefono-Ejemplo" }.banda == "5 GHz", "sección 5 GHz")
    afirmar(porSeccion.first { it.nombre == "Camara-Ejemplo" }.banda == "2.4 GHz", "sección 2.4 GHz")
    afirmar(porSeccion.first { it.nombre == "Deco-Ejemplo" }.banda == "Cable", "sección cable")

    // Caché con fecha ida y vuelta
    val lecturaCache = Lectura(tablero, porSeccion, listOf("diag"),
        fechaEpochMs = 1766880000000L)
    val vuelta = CacheLectura.decodificar(CacheLectura.codificar(lecturaCache))
    afirmar(vuelta != null && vuelta.desdeCache, "caché decodifica como caché")
    afirmar(vuelta!!.fechaEpochMs == 1766880000000L, "caché conserva fecha")
    afirmar(vuelta.salud.rxDbm == -16.56 && vuelta.dispositivos.size == 3,
        "caché conserva tablero y dispositivos")
    afirmar(CacheLectura.decodificar(null) == null, "caché vacía")
    afirmar(CacheLectura.decodificar("basura")?.dispositivos?.isEmpty() != false,
        "caché corrupta no truena")


    // Formulario de reinicio capturado, sin ejecutarlo
    val rebootFx = """<form action="/reboot.cgi" method="post">
        <input type="hidden" name="csrf_token" value="ejemplo">
        <input type="submit" name="reboot" value="Reiniciar"></form>"""
    val formReboot = Parser.formularioReinicio(rebootFx)
    afirmar(formReboot?.accion == "/reboot.cgi" && formReboot.metodo == "POST", "reboot destino/método")
    afirmar(formReboot?.campos?.keys == setOf("csrf_token", "reboot"), "reboot campos capturados")
    afirmar(Parser.formularioReinicio("<html>sin formulario</html>") == null, "reboot sin form no inventa")
    val estructura = Parser.estructura(mapOf("/reboot.cgi" to rebootFx))
    afirmar(estructura.isNotEmpty(), "diagnóstico de estructura")


    // --- 0.3.1: etiquetas EXACTAS verificadas en el panel real ---
    val gponReal = """<table>
        <tr><td>Número de Serie</td><td>NO-MOSTRAR</td></tr>
        <tr><td>Corriente del Láser del Módulo Óptico:</td><td>12345 uA</td></tr>
        <tr><td>Voltaje del Módulo Óptico:</td><td>3301234 uV</td></tr>
        <tr><td>Temperatura del Módulo Óptico:</td><td>45.5 °C</td></tr>
        <tr><td>Nivel de Señal Óptica en Recepción Usando 1490 nm:</td><td>-16.56 dBm</td></tr>
        <tr><td>Nivel de Señal Óptica en Transmisión Usando 1310 nm:</td><td>2.32 dBm</td></tr>
        <tr><td>Valor Inferior del Umbral de Señal Óptica:</td><td>-28.0 dBm</td></tr>
        <tr><td>Valor Superior del Umbral de Señal Óptica:</td><td>-8.0 dBm</td></tr></table>"""
    val overviewReal = """<table>
        <tr><td>Estado de Internet</td><td>On</td></tr></table>
        <p>sin conexión en el pie no debe mandar</p>"""
    val wanReal = """<table>
        <tr><td>Estado del Servicio WAN</td><td>Activo</td></tr>
        <tr><td>Modo de Conexión</td><td>PPPoE</td></tr>
        <tr><td>Tiempo de actividad</td><td>3 días, 4 h</td></tr>
        <tr><td>Gateway</td><td>187.1.2.1</td></tr>
        <tr><td>DNS Primario</td><td>8.8.8.8</td></tr>
        <tr><td>DNS Secundario</td><td>8.8.4.4</td></tr></table>"""
    val fibra = Parser.tablero(mapOf(
        "/overview.cgi" to overviewReal,
        "/wan_status.cgi?gpon" to gponReal,
        "/show_wan_status.cgi?ipv4" to wanReal))
    afirmar(fibra.rxDbm == -16.56, "RX etiqueta exacta 1490 nm")
    afirmar(fibra.txDbm == 2.32, "TX etiqueta exacta 1310 nm")
    afirmar(fibra.umbralInferiorDbm == -28.0 && fibra.umbralSuperiorDbm == -8.0,
        "umbrales del módem")
    afirmar(fibra.temperaturaOptica == "45.5 °C", "temperatura exacta sin cruce")
    afirmar(fibra.corrienteLaserUa == "12345", "corriente láser uA")
    afirmar(fibra.voltajeOpticoUv == "3301234", "voltaje uV")
    afirmar(fibra.semaforo().contains("sana"), "semáforo dentro de umbrales")
    afirmar(fibra.internetOk == true, "On/Activo corrige falso sin conexión")
    afirmar(fibra.wanEstado == "Activo" && fibra.wanTipo == "PPPoE", "WAN exacto")
    afirmar(fibra.uptime == "3 días, 4 h", "tiempo de actividad WAN")
    afirmar(fibra.wanGateway == "187.1.2.1" && fibra.wanDns == "8.8.8.8", "gateway/DNS primario")
    afirmar(fibra.copy(rxDbm = -29.5).semaforo().contains("justa"), "semáforo amarillo cerca del umbral")
    afirmar(fibra.copy(rxDbm = -32.0).semaforo().contains("débil"), "semáforo rojo bajo umbral")
    val cacheFibra = CacheLectura.decodificar(CacheLectura.codificar(
        Lectura(fibra, emptyList(), emptyList(), fechaEpochMs = 1L)))
    afirmar(cacheFibra?.salud?.umbralInferiorDbm == -28.0 &&
        cacheFibra.salud.corrienteLaserUa == "12345", "caché conserva fibra 0.3.1")

    // --- 0.3.3: valores en variables JS, sin etiquetas en el HTML ---
    val gponObjeto = """<script>
        var gpon_status = {temperature: 43.40, biasCurrent: 5217, voltage: 32500,
            rxPower: -16.56, txPower: 2.34};
        var rxPowLow = -30.00; var rxPowUp = 0.00;
        var to_dbm = function(v) { return v; };
        </script><table><tr><td></td><td></td></tr></table>"""
    val fObj = Parser.fibraJs(gponObjeto)
    afirmar(fObj.rx == -16.56 && fObj.tx == 2.34, "fibra objeto JS")
    afirmar(fObj.temperatura == "43.40 °C", "temperatura objeto JS")
    afirmar(fObj.corrienteUa == "10434" && fObj.voltajeUv == "3250000",
        "corriente/voltaje crudos escalados")
    afirmar(fObj.umbralInf == -30.0 && fObj.umbralSup == 0.0, "umbrales rxPowLow/Up")

    val gponArreglo = """<script>
        var gpon_status = ['SERIE-EJEMPLO','10434','3250000','43.40','-16.56','2.34','-30.00','0.00'];
        </script>"""
    val fArr = Parser.fibraJs(gponArreglo)
    afirmar(fArr.rx == -16.56 && fArr.tx == 2.34, "fibra arreglo posicional")
    afirmar(fArr.temperatura == "43.40 °C" && fArr.corrienteUa == "10434",
        "detalle arreglo posicional")

    val gponCadena = """<script>
        var gpon_status = "SERIE-EJEMPLO;10434;3250000;43.40;-16.56;2.34";
        </script>"""
    afirmar(Parser.fibraJs(gponCadena).rx == -16.56, "fibra cadena con separadores")

    val gponSueltas = """<script>
        var rxsignal = "-16.56 dBm"; var txsignal = 2.34;
        </script>"""
    val fSue = Parser.fibraJs(gponSueltas)
    afirmar(fSue.rx == -16.56 && fSue.tx == 2.34, "rxsignal/txsignal sueltas")

    val gponConversion = """<script>
        var rxsignal = to_dbm(-1656); var txsignal = to_dbm(234);
        </script>"""
    val fConv = Parser.fibraJs(gponConversion)
    afirmar(fConv.rx == -16.56, "to_dbm centésimas")
    afirmar(fConv.tx == 2.34, "to_dbm TX directo")

    afirmar(Parser.fibraJs("<script>var gpon_status = '???';</script>").rx == null,
        "formato desconocido no inventa RX")
    afirmar(Parser.asignacionJs(gponObjeto, "gpon_status")?.contains("rxPower") == true,
        "asignación JS objeto completa")

    val wanObjeto = """<script>
        var wan_conns = [{type:'PPPoE', status:'Activo', ip:'187.1.2.3',
            gateway:'187.1.2.1', dns:'8.8.8.8', uptime:'3 días, 4 h'}];
        var uplink_status = 'On';
        </script><table><tr><td>BRAS Status</td><td></td></tr></table>"""
    val wObj = Parser.wanJs(wanObjeto)
    afirmar(wObj.estado == "Conectado" && wObj.tipo == "PPPoE", "WAN objeto JS")
    afirmar(wObj.ip == "187.1.2.3" && wObj.gateway == "187.1.2.1" && wObj.dns == "8.8.8.8",
        "WAN IP/gateway/DNS JS")
    afirmar(wObj.internetOk == true && wObj.uptime == "3 días, 4 h", "WAN ok/uptime JS")

    val wanCadena = """<script>var wan_conns = "PPPoE|Activo|187.1.2.3";
        var uplink_status = {status: 1};</script>"""
    val wCad = Parser.wanJs(wanCadena)
    afirmar(wCad.tipo == "PPPoE" && wCad.ip == "187.1.2.3", "WAN cadena JS")

    // Tablero completo solo con variables JS (caso real 0.3.2)
    val tableroJs = Parser.tablero(mapOf(
        "/wan_status.cgi?gpon" to gponObjeto,
        "/show_wan_status.cgi?ipv4" to wanObjeto))
    afirmar(tableroJs.rxDbm == -16.56 && tableroJs.txDbm == 2.34, "tablero fibra JS")
    afirmar(tableroJs.internetOk == true && tableroJs.wanEstado == "Conectado",
        "tablero WAN JS")
    afirmar(tableroJs.semaforo().contains("sana"), "semáforo con umbrales JS")

    val estructuraJs = Parser.estructura(mapOf(
        "/wan_status.cgi?gpon" to gponObjeto)).joinToString("\n")
    afirmar(estructuraJs.contains("gpon_status:objeto{") &&
        estructuraJs.contains("rxPowLow:numero"), "diagnóstico tipos JS sin valores")
    afirmar(!estructuraJs.contains("-16.56") && !estructuraJs.contains("5217"),
        "diagnóstico JS no filtra valores")

    // --- 0.3.4: gpon_status exacto, evidencia de consola de Josué ---
    // Fixture con los valores de ejemplo observados, SIN serie ni MAC.
    val gponConsola = """<script>
        var gpon_status = {BiasCurrent: 5217, ConnectionMode: "VlanMuxMode",
            DuplexMode: "", Enable: 0, IfName: "", LimitedConnections: 1,
            MACAddress: "", MaxBitRate: "", MaxConnections: 1,
            PersistentDevice: 0, RXPower: 2180, RXPowerLower: -30,
            RXPowerLowerDec: 0, RXPowerUpper: 0, RXPowerUpperDec: 0,
            Status: "Up", SupplyVottage: 32500, TXPower: 171759,
            TransceiverTemperature: 11110, aes_state: 0, fec_state: 0,
            stats: {BytesReceived: 3583758615, BytesSent: 995243406,
                DropPackets: 0, FECAbility: 1, FECError: 0, FECMode: 0,
                GponConnectionStat: 1, HECError: 0, LightSingnalMode: 1,
                PacketsReceived: 12174743, PacketsSent: 2512078,
                RXPower_s: "0", TXPower_s: "0"}};
        var rxsignal = {rx_val: 1490};
        var txsignal = {tx_val: 1310};
        </script>"""
    val fCon = Parser.fibraJs(gponConsola)
    afirmar(fCon.rx == -16.62, "RXPower 2180 centésimas µW -> -16.62 dBm")
    afirmar(fCon.tx == 2.35, "TXPower 171759 centésimas µW -> 2.35 dBm")
    afirmar(fCon.temperatura == "43.40 °C", "TransceiverTemperature 11110/256")
    afirmar(fCon.corrienteUa == "10434", "BiasCurrent 5217*2 µA")
    afirmar(fCon.voltajeUv == "3250000", "SupplyVottage 32500*100 µV")
    afirmar(fCon.umbralInf == -30.0 && fCon.umbralSup == 0.0,
        "umbrales RXPowerLower/Upper en dBm")
    afirmar(fCon.estado == "Up", "Status Up exacto")
    afirmar(fCon.errores == "FEC 0 · HEC 0 · descartados 0",
        "errores FEC/HEC/DropPackets de stats")
    val tableroConsola = Parser.tablero(mapOf(
        "/wan_status.cgi?gpon" to gponConsola))
    afirmar(tableroConsola.rxDbm == -16.62 && tableroConsola.txDbm == 2.35,
        "tablero fibra consola")
    afirmar(tableroConsola.semaforo().contains("sana"),
        "semáforo con umbrales exactos")
    afirmar(tableroConsola.estadoOptico == "Up" &&
        tableroConsola.erroresOpticos?.contains("FEC 0") == true,
        "tablero estado/errores ópticos")
    afirmar(Parser.fibraJs(
        "<script>var rxsignal = {rx_val: 1490}; var txsignal = {tx_val: 1310};</script>"
        ).rx == null, "rx_val 1490 es longitud de onda, no potencia")
    val cacheConsola = CacheLectura.decodificar(CacheLectura.codificar(
        Lectura(tableroConsola, emptyList(), emptyList(), fechaEpochMs = 1L)))
    afirmar(cacheConsola?.salud?.estadoOptico == "Up" &&
        cacheConsola.salud.erroresOpticos?.contains("HEC 0") == true,
        "caché conserva estado/errores 0.3.4")


    // --- 0.4.0 sección 2: Internet/WAN + tarjetas sin 0 falso ---
    // Fixture tipo diagnóstico real: wan_conns posicional largo,
    // uplink_status{ConnectionStat}; IP de documentación RFC 5737.
    val wanConsola = """<script>
        var wan_conns = ["1_INTERNET_R_VID_881","PPPoE","Connected",
            "203.0.113.10","255.255.255.0","2 horas 3 minutos 4 segundos",
            "","","","","","","","","","","","","","","","","","","","",""];
        var uplink_status = {ConnectionStat: "Connected"};
        var bras_info = [];
        var disconnected = "Disconnected"; var sinConexion = "sin conexión";
        </script>"""
    val wCon = Parser.wanJs(wanConsola)
    afirmar(wCon.internetOk == true && wCon.estado == "Conectado",
        "uplink ConnectionStat Connected manda")
    afirmar(wCon.tipo == "PPPoE", "PPPoE desde arreglo posicional")
    afirmar(wCon.ip == "203.0.113.10", "IP pública token del arreglo")
    afirmar(wCon.gateway == null && wCon.dns == null,
        "gateway/DNS no se adivinan por posición")
    afirmar(wCon.uptime?.contains("horas") == true, "tiempo de actividad token")
    val tableroWan = Parser.tablero(mapOf(
        "/show_wan_status.cgi?ipv4" to wanConsola,
        "/wan_status.cgi?gpon" to gponConsola))
    afirmar(tableroWan.internetOk == true && tableroWan.wanEstado == "Conectado",
        "tarjeta Internet nunca sin conexión si WAN Connected")
    afirmar(tableroWan.rxDbm == -16.62, "fibra se conserva en 0.4.0")
    val wNum = Parser.wanJs(
        "<script>var uplink_status = {ConnectionStat: 1};</script>")
    afirmar(wNum.internetOk == true, "ConnectionStat numérico 1 conectado")
    val wOff = Parser.wanJs(
        "<script>var uplink_status = {ConnectionStat: \"Disconnected\"};</script>")
    afirmar(wOff.internetOk == false, "ConnectionStat Disconnected sí es sin conexión")

    val dispConsola = """<script>
        var wlan_ssid = "RedEjemplo";
        var ethnum = 1; var wlnum = 2;
        var devicelist = [
          {DeviceName: "TelefonoEjemplo", IPAddress: "192.168.1.50",
           MACAddress: "", src_intf: "wlan0", Status: "Active"},
          {DeviceName: "TeleEjemplo", IPAddress: "192.168.1.51",
           MACAddress: "", src_intf: "wlan1", Status: "Active"},
          {DeviceName: "PCEjemplo", IPAddress: "192.168.1.52",
           MACAddress: "", src_intf: "eth0", Status: "Active"}];
        </script>"""
    val dCon = Parser.dispositivosJs(dispConsola)
    afirmar(dCon.lista?.size == 3, "devicelist objetos reconocidos")
    afirmar(dCon.conteo24 == 1 && dCon.conteo5 == 1 && dCon.conteoCable == 1,
        "conteo por banda seguro wlan0/wlan1/eth")
    val tableroDisp = Parser.tablero(mapOf(
        "/lan_status.cgi?wlan" to dispConsola))
    afirmar(tableroDisp.conteo24 == 1 && tableroDisp.conteo5 == 1,
        "tarjetas WiFi con conteo real")
    val dRaro = Parser.dispositivosJs(
        "<script>var devicelist = [[1,2],[3,4]];</script>")
    afirmar(dRaro.lista == null && dRaro.conteo24 == null &&
        dRaro.motivo?.contains("no se reconoce") == true,
        "formato desconocido: en construcción, no 0 falso")
    val tableroSinDisp = Parser.tablero(mapOf(
        "/show_wan_status.cgi?ipv4" to wanConsola))
    afirmar(tableroSinDisp.conteo24 == null &&
        tableroSinDisp.dispositivosMotivo != null,
        "sin página dispositivos: conteo null con motivo")
    val cache04 = CacheLectura.decodificar(CacheLectura.codificar(
        Lectura(tableroDisp, dCon.lista ?: emptyList(), emptyList(),
            fechaEpochMs = 1L)))
    afirmar(cache04?.salud?.conteo24 == 1 && cache04.salud.conteo5 == 1,
        "caché conserva conteos 0.4.0")
    val estructura04 = Parser.estructura(mapOf(
        "/lan_status.cgi?wlan" to dispConsola)).joinToString("\n")
    afirmar(estructura04.contains("devicelist:arreglo[") &&
        !estructura04.contains("TelefonoEjemplo") &&
        !estructura04.contains("192.168.1.50"),
        "diagnóstico dispositivos sin nombres ni IP")

    // --- 0.4.1: regresión versión mostrada (constante vieja 0.3.4) ---
    afirmar(Actualizacion.esNueva("v0.4.1", "0.4.0"), "0.4.1 nueva sobre 0.4.0")
    afirmar(!Actualizacion.esNueva("v0.4.1", "0.4.1"), "0.4.1 no se reinstala")

    // --- 0.4.2: diagnóstico completo + dispositivos tolerante ---
    afirmar(Actualizacion.VERSION_ACTUAL == "0.5.3", "VERSION_ACTUAL 0.5.3")
    afirmar(Actualizacion.esNueva("v0.4.2", "0.4.1"), "0.4.2 nueva sobre 0.4.1")
    afirmar(!Actualizacion.esNueva("v0.4.2", "0.4.2"), "0.4.2 no se reinstala")
    // devicelist como arreglos posicionales con interfaz e IP
    val dispPosicional = """<script>
        var ethnum = 1; var wlnum = 2;
        var wlan_ssid = ["RedEjemplo24", "RedEjemplo5"];
        var device_cfg = {wlan0: {enable: 1}, wlan1: {enable: 1}};
        var devicelist = [
          ["TelefonoEjemplo", "192.168.1.50", "", "wlan0", "Active"],
          ["TeleEjemplo", "192.168.1.51", "", "wlan1", "Active"],
          ["PCEjemplo", "192.168.1.52", "", "eth0", "Active"]];
        </script>"""
    val dPos = Parser.dispositivosJs(dispPosicional)
    afirmar(dPos.lista?.size == 3 && dPos.conteo24 == 1 &&
        dPos.conteo5 == 1 && dPos.conteoCable == 1,
        "devicelist posicional con conteo por banda")
    // devicelist objeto-mapa con claves alternativas
    val dispMapa = """<script>var devicelist = {
        a: {HostName: "TelefonoEjemplo", IpAddr: "192.168.1.50",
            InterfaceName: "wl0", State: "online"},
        b: {HostName: "TeleEjemplo", IpAddr: "192.168.1.51",
            InterfaceName: "wl1", State: "online"}};</script>"""
    val dMapa = Parser.dispositivosJs(dispMapa)
    afirmar(dMapa.conteo24 == 1 && dMapa.conteo5 == 1,
        "devicelist objeto-mapa wl0/wl1")
    val profunda = Parser.estructura(mapOf(
        "/lan_status.cgi?wlan" to dispPosicional,
        "/show_wan_status.cgi?ipv4" to wanConsola)).joinToString("\n")
    afirmar(profunda.contains("devicelist elementos=3"), "profunda conteo elementos")
    afirmar(profunda.contains("interfaces: wlan0×1, wlan1×1, eth0×1"),
        "profunda interfaces sin valores")
    afirmar(profunda.contains("ethnum valor=1") && profunda.contains("wlnum valor=2"),
        "profunda ethnum/wlnum conteos")
    afirmar(profunda.contains("wan_conns tokens=") &&
        profunda.contains("2:estado-conectado") &&
        profunda.contains("3:IP-publica"), "profunda wan_conns por posición")
    afirmar(profunda.contains("ConnectionStat=conectado"), "profunda uplink")
    afirmar(!profunda.contains("TelefonoEjemplo") &&
        !profunda.contains("192.168.1.50") &&
        !profunda.contains("RedEjemplo24") &&
        !profunda.contains("203.0.113.10"),
        "profunda sin nombres/IP/SSID")
    val tarjetas = Parser.estadoTarjetas(tableroWan, emptyList(),
        setOf("/wan_status.cgi?gpon", "/show_wan_status.cgi?ipv4"),
        mapOf("/lan_status.cgi?wlan" to "SocketTimeoutException tras 35000 ms"))
        .joinToString("\n")
    afirmar(tarjetas.contains("Tarjeta Fibra: RX -16.6 dBm"), "tarjeta fibra estado")
    afirmar(tarjetas.contains("Tarjeta Internet: Conectado"), "tarjeta internet estado")
    afirmar(tarjetas.contains("Tarjeta WiFi 2.4 GHz: en construcción") &&
        tarjetas.contains("SocketTimeoutException"), "tarjeta wifi motivo timeout")
    val redactado = Parser.sanitizarDiagnostico(listOf(
        "host 192.168.1.254 mac AA:BB:CC:DD:EE:FF token=abc123 " +
        "SerialNumber=XYZ999 password: secreto")).joinToString("\n")
    afirmar(!redactado.contains("192.168.1.254") &&
        !redactado.contains("AA:BB") && !redactado.contains("abc123") &&
        !redactado.contains("XYZ999") && !redactado.contains("secreto"),
        "redacción final IP/MAC/token/serie/clave")

    // --- 0.4.3: diagnóstico completo persistido con la caché ---
    afirmar(Actualizacion.esNueva("v0.4.3", "0.4.2"), "0.4.3 nueva sobre 0.4.2")
    afirmar(!Actualizacion.esNueva("v0.4.3", "0.4.3"), "0.4.3 no se reinstala")
    val diagCompleto = listOf(
        "GET / -> 200 (100 bytes, 10 ms)",
        "Login cifrado exacto: POST /login.cgi",
        "Respuesta login cifrado: HTTP 299, X-SID presente",
        "Tarjeta Fibra: RX -16.6 dBm",
        "Estructura con salto\ninterno y token=secreto123 IP 192.168.1.254")
    val lectura043 = Lectura(tableroDisp, dCon.lista ?: emptyList(),
        diagCompleto, fechaEpochMs = 1766883600000L)
    val cache043 = CacheLectura.decodificar(
        CacheLectura.codificar(lectura043))
    afirmar(cache043?.fechaEpochMs == 1766883600000L,
        "0.4.3 caché conserva fecha de lectura")
    afirmar(cache043?.diagnostico?.size == diagCompleto.size &&
        cache043.diagnostico.first().startsWith("GET /") &&
        cache043.diagnostico.last().contains("salto\ninterno"),
        "0.4.3 diagnóstico completo ida y vuelta en caché")
    afirmar(cache043?.diagnostico?.none {
        it.contains("Lectura guardada en caché local") } == true,
        "0.4.3 regresión: no vuelve la línea única de caché")
    afirmar(cache043?.diagnostico?.joinToString("\n")?.contains("secreto123") == false &&
        cache043.diagnostico.joinToString("\n").contains("192.168.1.254") == false,
        "0.4.3 diagnóstico persistido ya sanitizado")
    // Caché vieja 0.4.2 sin diagnóstico: vacío honesto, no una línea falsa
    val cacheVieja = CacheLectura.codificar(
        lectura043.copy(diagnostico = emptyList()))
        .substringBefore("\n__DIAGNOSTICO_COMPLETO_0_4_3__")
    afirmar(CacheLectura.decodificar(cacheVieja)?.diagnostico?.isEmpty() == true,
        "0.4.3 caché vieja sin diagnóstico no inventa resumen")
    val guardado043 = DiagnosticoPersistente.decodificar(
        DiagnosticoPersistente.codificar(1766883600000L, diagCompleto))
    afirmar(guardado043?.fechaEpochMs == 1766883600000L &&
        guardado043.lineas.size == diagCompleto.size,
        "0.4.3 diagnóstico aparte persiste con fecha")
    val textoCopia043 = DiagnosticoPersistente.textoParaCopiar(
        "0.4.3", "26/12/2026 23:09", guardado043, "26/12/2026 23:08")
    val lineasReales043 = textoCopia043.lines().size
    afirmar(textoCopia043.contains("Líneas: $lineasReales043") &&
        textoCopia043.contains("Diagnóstico completo guardado el 26/12/2026 23:08") &&
        textoCopia043.contains("Tarjeta Fibra: RX -16.6 dBm"),
        "0.4.3 copia último completo con líneas reales")
    afirmar(!textoCopia043.contains("secreto123") &&
        !textoCopia043.contains("192.168.1.254"),
        "0.4.3 copia sanitizada")
    val textoSinDiag = DiagnosticoPersistente.textoParaCopiar(
        "0.4.3", "26/12/2026 23:09", null, null)
    afirmar(textoSinDiag.contains("Aún no hay un diagnóstico completo guardado") &&
        textoSinDiag.contains("Conectar y revisar") &&
        textoSinDiag.contains("Líneas: ${textoSinDiag.lines().size}"),
        "0.4.3 sin lectura lo dice claro y ofrece conectar")
    afirmar(DiagnosticoPersistente.masReciente(
        DiagnosticoPersistente.Guardado(10L, listOf("viejo")),
        DiagnosticoPersistente.Guardado(20L, listOf("nuevo"))
        )?.lineas == listOf("nuevo"),
        "0.4.3 copia el diagnóstico más reciente")


    // --- 0.5.0 sección 3: device_cfg exacto + reinicio en la entrega ---
    // Fixture inventada con la forma del diagnóstico real 0.4.3 de
    // Josué: devicelist expresión vacía, device_cfg arreglo de hosts,
    // wlan_ssid 8 objetos. Sin datos reales.
    afirmar(Actualizacion.esNueva("v0.5.0", "0.4.3"), "0.5.0 nueva sobre 0.4.3")
    afirmar(!Actualizacion.esNueva("v0.5.0", "0.5.0"), "0.5.0 no se reinstala")
    val disp050 = """<script>
        var devicelist = buildList();
        var wlan_ssid = [
          {SSID: "RedEjemplo24", BSSID: "02:00:00:00:00:01"},
          {SSID: "", BSSID: "02:00:00:00:00:02"},
          {SSID: "", BSSID: "02:00:00:00:00:03"},
          {SSID: "", BSSID: "02:00:00:00:00:04"},
          {SSID: "RedEjemplo5", BSSID: "02:00:00:00:00:05"},
          {SSID: "", BSSID: "02:00:00:00:00:06"},
          {SSID: "", BSSID: "02:00:00:00:00:07"},
          {SSID: "", BSSID: "02:00:00:00:00:08"}];
        var lan_wlan_Name = {LAN0: "LAN0", WLAN0: "WLAN0", WLAN1: "WLAN1"};
        var device_cfg = [
          {_oid: 1, HostName: "TelefonoEjemplo", IPAddress: "192.168.1.50",
           MACAddress: "02:00:00:00:01:01", Active: 1, InterfaceType: "wlan0",
           AddressSource: "DHCP", LeaseTimeRemaining: 3600,
           IPv6Address: "fe80:0000:1111:2222:3333:4444:5555:6666"},
          {_oid: 2, HostName: "TeleEjemplo", IPAddress: "192.168.1.51",
           MACAddress: "02:00:00:00:01:02", Active: 1, InterfaceType: "wlan1"},
          {_oid: 3, HostName: "PCEjemplo", IPAddress: "192.168.1.52",
           MACAddress: "02:00:00:00:01:03", Active: "1", InterfaceType: "eth0"},
          {_oid: 4, HostName: "CamaraEjemplo", IPAddress: "192.168.1.53",
           MACAddress: "02:00:00:00:01:04", Active: 1, InterfaceType: "wlan2"},
          {_oid: 5, HostName: "TabletEjemplo", IPAddress: "192.168.1.54",
           MACAddress: "02:00:00:00:01:05", Active: 0, InterfaceType: "wlan0"},
          {_oid: 6, HostName: "TelefonoEjemplo", IPAddress: "192.168.1.50",
           MACAddress: "02:00:00:00:01:01", Active: 0, InterfaceType: "wlan0"},
          {_oid: 7, HostName: "Unknown", IPAddress: "192.168.1.55",
           MACAddress: "02:00:00:00:01:07", Active: 1, InterfaceType: ""}];
        </script>"""
    val d050 = Parser.dispositivosJs(disp050)
    afirmar(d050.lista?.size == 6, "0.5.0 device_cfg reconocidos sin duplicar MAC")
    afirmar(d050.conteo24 == 1 && d050.conteo5 == 1 && d050.conteoCable == 1,
        "0.5.0 conteos reales 2.4/5/cable solo activos")
    afirmar(d050.conteoSinBanda == 2 &&
        d050.motivo?.contains("sin banda clasificada") == true,
        "0.5.0 wlan2 y sin interfaz quedan sin banda, no se inventa")
    afirmar(d050.ssid == "RedEjemplo24" && d050.ssid5 == "RedEjemplo5",
        "0.5.0 SSID 2.4/5 desde wlan_ssid objetos")
    afirmar(d050.lista?.count { it.activo } == 5 &&
        d050.lista?.any { it.nombre == "Dispositivo" && it.activo } == true,
        "0.5.0 Active manda y Unknown no inventa nombre")
    val tablero050 = Parser.tablero(mapOf("/lan_status.cgi?wlan" to disp050))
    afirmar(tablero050.conteo24 == 1 && tablero050.conteo5 == 1 &&
        tablero050.conteoSinBanda == 2 && tablero050.ssid5 == "RedEjemplo5",
        "0.5.0 tarjetas WiFi con conteo real y sin banda")
    val cache050 = CacheLectura.decodificar(CacheLectura.codificar(
        Lectura(tablero050, d050.lista ?: emptyList(), emptyList(),
            fechaEpochMs = 2L)))
    afirmar(cache050?.salud?.conteoSinBanda == 2 &&
        cache050.salud.conteo24 == 1, "0.5.0 caché conserva sin banda")
    val profunda050 = Parser.estructura(mapOf(
        "/lan_status.cgi?wlan" to disp050,
        "/overview.cgi" to "<script>var DeviceStatus = {status: 1, " +
            "IPv6Address: \"fe80:0000:1111:2222:3333:4444:5555:6666\"};</script>"))
        .joinToString("\n")
    afirmar(profunda050.contains("device_cfg reconocidos=6 activos=5"),
        "0.5.0 profunda device_cfg conteos")
    afirmar(profunda050.contains("wlan_ssid con SSID=2"),
        "0.5.0 profunda wlan_ssid solo conteo")
    afirmar(profunda050.contains("devicelist no es la lista"),
        "0.5.0 profunda devicelist expresión documentada")
    afirmar(!profunda050.contains("TelefonoEjemplo") &&
        !profunda050.contains("192.168.1.50") &&
        !profunda050.contains("02:00:00") &&
        !profunda050.contains("RedEjemplo24") &&
        !profunda050.contains("fe80"),
        "0.5.0 diagnóstico sin nombre/IP/MAC/SSID ni fragmentos IPv6")
    // device_cfg vacío es 0 real; sin hosts se cae al respaldo.
    val dVacio = Parser.dispositivosJs(
        "<script>var device_cfg = [];</script>")
    afirmar(dVacio.lista?.isEmpty() == true && dVacio.conteo24 == 0,
        "0.5.0 device_cfg vacío es 0 real")
    // Reinicio en la misma entrega: formulario parseado, nunca
    // ejecutado en pruebas; diagnóstico del intento sanitizado.
    val reboot050 = """<form action="/reboot.cgi" method="post">
        <input type="hidden" name="csrf_token" value="ejemplo050">
        <input type="submit" name="reboot" value="Reiniciar"></form>"""
    val form050 = Parser.formularioReinicio(reboot050)
    afirmar(form050?.accion == "/reboot.cgi" && form050.metodo == "POST" &&
        form050.campos.keys == setOf("csrf_token", "reboot"),
        "0.5.0 reboot formulario parseado sin ejecutarlo")
    val diagReboot = Parser.sanitizarDiagnostico(listOf(
        "Reinicio solicitado desde Mantenimiento tras confirmación " +
            "reforzada en dos pasos de Josué (0.5.0).",
        "Formulario reinicio capturado: destino=/reboot.cgi, " +
            "método=POST, campos=[csrf_token, reboot]",
        "csrf_token=ejemplo050 SSID=\"RedEjemplo24\" host 192.168.1.254"))
        .joinToString("\n")
    afirmar(!diagReboot.contains("ejemplo050") &&
        !diagReboot.contains("RedEjemplo24") &&
        !diagReboot.contains("192.168.1.254") &&
        diagReboot.contains("confirmación reforzada en dos pasos"),
        "0.5.0 diagnóstico de reinicio sanitizado")

    // 0.5.1 reinicio exacto (consola de Josué): sin formulario,
    // botón do_reboot, POST ?reboot cuerpo data, msg JSON.
    val reboot051 = """<input type="button" id="do_reboot" class="buttonX" value="Reiniciar">
        <script>$("#do_reboot").click(function(){
        var confirm = window.confirm(translateText('Do you want to reboot the device?'));
        if(confirm == true){ $.ajax({type:'POST',
        url:self.location.pathname +"?reboot", data:'data'})
        .done(function(data){ data = $.parseJSON(data);
        if (data.msg =="qtnupgrading") { return; } }) }})</script>"""
    afirmar(Parser.reinicioExacto(reboot051),
        "0.5.1 reinicio exacto reconocido sin formulario")
    afirmar(!Parser.reinicioExacto("<html>sin boton</html>"),
        "0.5.1 sin marcas no se reconoce ni se envía")
    afirmar(Parser.msgReinicio("{\"msg\":\"done reboot\"}") == "done reboot",
        "0.5.1 msg done reboot parseado")
    afirmar(Parser.msgReinicio("{\"msg\":\"qtnupgrading\"}") == "qtnupgrading",
        "0.5.1 msg qtnupgrading parseado")
    afirmar(Parser.msgReinicio("<html>sin json</html>") == null,
        "0.5.1 sin msg devuelve null")
    val diag051 = Parser.sanitizarDiagnostico(listOf(
        "Reinicio exacto reconocido: botón do_reboot, POST /reboot.cgi?reboot, cuerpo data (evidencia de consola).",
        "Respuesta del reinicio: HTTP 200, msg=qtnupgrading.")).joinToString("\n")
    afirmar(diag051.contains("msg=qtnupgrading") && !diag051.contains("192.168"),
        "0.5.1 diagnóstico de reinicio sanitizado con msg")

    // 0.5.2 diagnóstico de la respuesta: la 0.5.1 devolvió 200 con
    // 113 bytes, sin msg y sin reiniciar. Se captura el cuerpo
    // sanitizado (claves y valores cortos seguros), cabeceras
    // relevantes y Content-Type; secretos nunca salen.
    val resp052 = Parser.diagnosticoRespuestaReinicio(200,
        """{"result":"error","code":3,"detail":"session expired",""" +
            """"token":"toksecreto052","SerialNumber":"SERIE052",""" +
            """"ip":"192.168.1.254","mac":"AA:BB:CC:DD:EE:FF",""" +
            """"ssid":"RedEjemplo24","largo":"abcdefghijklmnopqrstuvwxyz0123456789"}""",
        mapOf("Content-Type" to listOf("application/json"),
            "Content-Length" to listOf("113"),
            "Server" to listOf("mini_httpd"),
            "Set-Cookie" to listOf("sid=secreto052; Path=/"),
            "X-SID" to listOf("secreto052")))
        .joinToString("\n")
    afirmar(resp052.contains("result=error") &&
        resp052.contains("code=3") &&
        resp052.contains("detail=session expired") &&
        resp052.contains("Content-Type recibido=application/json") &&
        resp052.contains("content-length=113") &&
        resp052.contains("X-SID=presente") &&
        resp052.contains("Set-Cookie nombres=sid"),
        "0.5.2 respuesta reinicio claves y cabeceras")
    afirmar(!resp052.contains("toksecreto052") &&
        !resp052.contains("SERIE052") &&
        !resp052.contains("192.168.1.254") &&
        !resp052.contains("AA:BB") &&
        !resp052.contains("RedEjemplo24") &&
        !resp052.contains("secreto052") &&
        !resp052.contains("abcdefghijklmnopqrstuvwxyz0123456789"),
        "0.5.2 respuesta reinicio sin secretos")
    val respHtml052 = Parser.diagnosticoRespuestaReinicio(200,
        "<html><body>Please login again</body></html>",
        mapOf("Content-Type" to listOf("text/html")))
        .joinToString("\n")
    afirmar(respHtml052.contains("extracto sanitizado") &&
        respHtml052.contains("Please login again") &&
        respHtml052.contains("(sin msg)"),
        "0.5.2 respuesta HTML sin msg visible sanitizada")
    afirmar(Actualizacion.esNueva("v0.5.2", "0.5.1"),
        "0.5.2 nueva sobre 0.5.1")

    // 0.5.3 cookie de sesión: la 0.5.2 recibió «Bad request for
    // invalid parameter in the coookie.» al reinicio. Jar propio
    // tal cual: valor exacto, combinadas, sin duplicar sid.
    val jar = SesionCookies()
    jar.absorber(listOf("lang=spa; Path=/", "sid=abc123==; Path=/; HttpOnly"))
    afirmar(jar.cabecera() == "lang=spa; sid=abc123==",
        "0.5.3 cookies tal cual con = en el valor")
    jar.absorber(listOf("isAdminLoggedIn=1; Path=/, lsid=xyz789; Path=/"))
    afirmar(jar.nombres() == listOf("lang", "sid", "isAdminLoggedIn", "lsid"),
        "0.5.3 cookies combinadas en una cabecera no se pierden")
    jar.absorber(listOf("sid=nuevo456; Path=/"))
    afirmar(Regex("(?<![A-Za-z])sid=").findAll(jar.cabecera()!!).count() == 1 &&
        jar.cabecera()!!.contains("sid=nuevo456") &&
        !jar.cabecera()!!.contains("abc123"),
        "0.5.3 sid nuevo reemplaza al viejo sin duplicar")
    val jarComillas = SesionCookies()
    jarComillas.absorber(listOf("sid=\"valor con espacios\"; Path=/"))
    afirmar(jarComillas.cabecera() == "sid=\"valor con espacios\"",
        "0.5.3 valor entre comillas se conserva exacto")
    val jarExpira = SesionCookies()
    jarExpira.absorber(listOf(
        "sid=viejo; Expires=Wed, 21 Oct 2099 07:28:00 GMT; Path=/",
        "lang=spa; Path=/"))
    afirmar(jarExpira.nombres() == listOf("sid", "lang"),
        "0.5.3 Expires futuro con coma no rompe ni expira")
    jarExpira.absorber(listOf("sid=; Max-Age=0; Path=/"))
    afirmar(jarExpira.nombres() == listOf("lang"),
        "0.5.3 cookie expirada se borra del jar")
    val resumenJar = jar.resumen()
    afirmar(resumenJar.contains("sid(8)") && resumenJar.contains("lang(3)") &&
        !resumenJar.contains("nuevo456") && !resumenJar.contains("spa"),
        "0.5.3 resumen solo nombres y longitudes, sin valores")
    jar.limpiar()
    afirmar(jar.cabecera() == null && jar.resumen() == "(ninguna)",
        "0.5.3 jar limpio no manda cookies de sesión anterior")
    afirmar(Actualizacion.esNueva("v0.5.3", "0.5.2"),
        "0.5.3 nueva sobre 0.5.2")

    // 0.5.3 página reinicio sanitizada + slots conceptuales
    val pagina053 = """<script src="js_glb/crypto_page.js"></script>
    <script>var pubkey="PUB"; var session_id="SIDSECRETO053";
    var csrf_token="TOKSECRETO053"; $.ajaxSetup({headers:{}});
    $("#do_reboot").click(function(){ $.ajax({type:'POST',
    url:self.location.pathname+"?reboot", data:'data'})
    .done(function(data){ if(data.msg=="qtnupgrading") return; })});
    </script>"""
    val diagPagina053 = Parser.diagnosticoPaginaReinicio(pagina053)
        .joinToString("\n")
    afirmar(diagPagina053.contains("crypto_page.js") &&
        diagPagina053.contains("session_id") &&
        diagPagina053.contains("do_reboot") &&
        diagPagina053.contains("qtnupgrading"),
        "0.5.3 pagina reinicio estructura/scripts/AJAX")
    afirmar(!diagPagina053.contains("SIDSECRETO053") &&
        !diagPagina053.contains("TOKSECRETO053"),
        "0.5.3 pagina reinicio sin secretos")

    println("TODAS LAS PRUEBAS PASARON")
}

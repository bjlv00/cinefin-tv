package com.cinefin.tv.data.remote

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicBoolean

class RemoteSearchServer(
    private val port: Int = 8765,
    private val onSearchQuery: (String) -> Unit,
    private val onCommand: (String) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var thread: Thread? = null

    val url: String?
        get() = getLocalIpAddress()?.let { "http://$it:$port" }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        thread = Thread {
            runCatching {
                val ss = ServerSocket(port)
                serverSocket = ss
                while (running.get()) {
                    val client = ss.accept()
                    handleClient(client)
                }
            }
        }.apply {
            isDaemon = true
            name = "CinefinRemoteServer"
            start()
        }
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        thread = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 4000
                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                val path = parts.getOrNull(1) ?: "/"

                val responseBody = when {
                    path.startsWith("/search?q=") -> {
                        val raw = path.substringAfter("/search?q=").substringBefore("&")
                        val decoded = URLDecoder.decode(raw, "UTF-8").trim()
                        if (decoded.isNotEmpty()) onSearchQuery(decoded)
                        "OK"
                    }
                    path.startsWith("/cmd?c=") -> {
                        val cmd = path.substringAfter("/cmd?c=").substringBefore("&")
                        onCommand(cmd)
                        "OK"
                    }
                    else -> REMOTE_HTML
                }

                val isHtml = !path.startsWith("/search?") && !path.startsWith("/cmd?")
                val contentType = if (isHtml) "text/html; charset=utf-8" else "text/plain; charset=utf-8"
                val bytes = responseBody.toByteArray(Charsets.UTF_8)
                val out = s.getOutputStream()
                val header = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: $contentType\r\n" +
                    "Content-Length: ${bytes.size}\r\n" +
                    "Connection: close\r\n\r\n"
                out.write(header.toByteArray(Charsets.UTF_8))
                out.write(bytes)
                out.flush()
            }
        }
    }

    companion object {
        fun getLocalIpAddress(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val iface = interfaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            return@runCatching addr.hostAddress
                        }
                    }
                }
                null
            }.getOrNull()
        }

        suspend fun generateQrBitmap(content: String, sizePx: Int = 360): Bitmap? =
            withContext(Dispatchers.Default) {
                runCatching {
                    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
                    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                    val bg = Color.parseColor("#DCD6CB")
                    val fg = Color.parseColor("#120F0A")
                    for (x in 0 until sizePx) {
                        for (y in 0 until sizePx) {
                            bmp.setPixel(x, y, if (matrix[x, y]) fg else bg)
                        }
                    }
                    bmp
                }.getOrNull()
            }

        private const val REMOTE_HTML = """<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Cinefin · Mando móvil</title>
<style>
  body { margin:0; font-family:system-ui,-apple-system,sans-serif; background:#060608; color:#dcd6cb; display:flex; align-items:center; justify-content:center; min-height:100vh; padding:20px; box-sizing:border-box; }
  .card { width:100%; max-width:420px; background:#0d0e12; border:1px solid #262830; border-radius:16px; padding:28px; box-sizing:border-box; }
  .eyebrow { color:#c4a26f; font-size:11px; font-weight:700; letter-spacing:2px; text-transform:uppercase; }
  h1 { margin:6px 0 18px; font-size:24px; }
  input { width:100%; box-sizing:border-box; background:#15171d; color:#dcd6cb; border:1px solid #262830; border-radius:10px; padding:14px; font-size:16px; outline:none; }
  input:focus { border-color:#c4a26f; }
  button { width:100%; margin-top:12px; background:#c4a26f; color:#120f0a; border:none; border-radius:10px; padding:14px; font-size:15px; font-weight:700; cursor:pointer; }
  .grid { display:grid; grid-template-columns:1fr 1fr; gap:10px; margin-top:18px; }
  .sec { background:#15171d; color:#dcd6cb; border:1px solid #262830; font-weight:600; margin-top:0; }
  #msg { margin-top:12px; font-size:13px; color:#c4a26f; min-height:18px; text-align:center; }
</style>
</head>
<body>
<div class="card">
  <div class="eyebrow">CINEFIN TV</div>
  <h1>Buscar desde el móvil</h1>
  <form onsubmit="sendSearch(event)">
    <input id="q" type="search" placeholder="Título, director, actor, colección…" autofocus>
    <button type="submit">Enviar búsqueda a la tele</button>
  </form>
  <div class="grid">
    <button class="sec" onclick="cmd('home')">Inicio</button>
    <button class="sec" onclick="cmd('collections')">Colecciones</button>
    <button class="sec" onclick="cmd('catalog')">Catálogo</button>
    <button class="sec" onclick="cmd('screensaver')">Salvapantallas</button>
  </div>
  <div id="msg"></div>
</div>
<script>
async function sendSearch(e) {
  e.preventDefault();
  const q = document.getElementById('q').value.trim();
  if (!q) return;
  await fetch('/search?q=' + encodeURIComponent(q));
  document.getElementById('msg').textContent = 'Enviado: «' + q + '»';
}
async function cmd(c) {
  await fetch('/cmd?c=' + encodeURIComponent(c));
  document.getElementById('msg').textContent = 'Comando enviado';
}
</script>
</body>
</html>"""
    }
}

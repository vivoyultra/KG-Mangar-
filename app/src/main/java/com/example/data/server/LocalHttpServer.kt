package com.example.data.server

import com.example.data.model.ServerStatus
import com.example.util.formatFileSize
import com.example.util.guessMimeType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

class LocalHttpServer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var sharedRoot: File = File("/")

    private val _status = MutableStateFlow(ServerStatus())
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    fun start(rootDir: File, preferredPort: Int = 8080) {
        if (_status.value.isRunning) {
            stop()
        }
        sharedRoot = rootDir
        scope.launch {
            var boundSocket: ServerSocket? = null
            var chosenPort = preferredPort
            for (port in preferredPort..(preferredPort + 10)) {
                try {
                    boundSocket = ServerSocket(port)
                    chosenPort = port
                    break
                } catch (_: Exception) {
                    // Try next port
                }
            }
            if (boundSocket == null) {
                _status.value = ServerStatus(
                    isRunning = false,
                    hostIp = detectLocalIp(),
                    port = preferredPort,
                    errorMessage = "Tidak dapat membuka port $preferredPort–${preferredPort + 10}"
                )
                return@launch
            }
            serverSocket = boundSocket
            val ip = detectLocalIp()
            _status.value = ServerStatus(
                isRunning = true,
                hostIp = ip,
                port = chosenPort,
                rootPath = rootDir.absolutePath,
                rootLabel = rootDir.name.ifBlank { "Penyimpanan" }
            )
            acceptJob = launch {
                while (isActive && !boundSocket.isClosed) {
                    try {
                        val client = boundSocket.accept()
                        launch { handleClient(client) }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _status.value = ServerStatus(
            isRunning = false,
            hostIp = detectLocalIp(),
            port = _status.value.port
        )
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2 || parts[0] != "GET") {
                sendText(client.getOutputStream(), "405 Method Not Allowed", "text/plain", "Method Not Allowed")
                return
            }
            val rawPath = parts[1].substringBefore("?")
            val decoded = runCatching { URLDecoder.decode(rawPath, "UTF-8") }.getOrDefault("/")
            val relative = decoded.removePrefix("/")
            val target = File(sharedRoot, relative).canonicalFile
            val rootCanonical = sharedRoot.canonicalPath
            if (target.path != rootCanonical && !target.path.startsWith(rootCanonical + File.separator)) {
                sendText(client.getOutputStream(), "403 Forbidden", "text/plain", "Akses ditolak")
                return
            }
            if (!target.exists() || !target.canRead()) {
                sendText(client.getOutputStream(), "404 Not Found", "text/plain", "File tidak ditemukan")
                return
            }
            if (target.isDirectory) {
                sendHtmlListing(client.getOutputStream(), target, decoded)
            } else {
                sendFile(client.getOutputStream(), target)
            }
        }
    }

    private fun sendHtmlListing(out: OutputStream, dir: File, currentPath: String) {
        val normalized = if (currentPath.endsWith("/")) currentPath else "$currentPath/"
        val parentPath = normalized.removeSuffix("/").substringBeforeLast("/", "").ifEmpty { "/" }
        val items = dir.listFiles()
            ?.filter { !it.name.startsWith(".") }
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            .orEmpty()

        val rows = buildString {
            if (normalized != "/") {
                append("""<a class="item" href="$parentPath"><span class="ico">⬆️</span><span class="name">.. (Kembali)</span><span class="meta">Folder</span></a>""")
            }
            for (item in items) {
                val encoded = URLEncoder.encode(item.name, "UTF-8").replace("+", "%20")
                val href = "$normalized$encoded${if (item.isDirectory) "/" else ""}"
                val icon = if (item.isDirectory) "📁" else "📄"
                val meta = if (item.isDirectory) "Folder" else formatFileSize(item.length())
                append("""<a class="item" href="$href"><span class="ico">$icon</span><span class="name">${escapeHtml(item.name)}</span><span class="meta">$meta</span></a>""")
            }
        }

        val html = """
            <!doctype html>
            <html lang="id">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>KG Manager — Server Wi-Fi</title>
              <style>
                body { font-family: system-ui, -apple-system, sans-serif; margin: 0; padding: 24px; background: linear-gradient(135deg,#dbd4ff,#eef2fc,#cfe0ff); min-height: 100vh; color: #161a26; }
                .wrap { max-width: 720px; margin: 0 auto; }
                h1 { font-size: 24px; margin: 0 0 6px; }
                h1 span { color: #2d6bff; }
                .path { font-size: 13px; color: #54607a; margin-bottom: 18px; word-break: break-all; }
                .card { background: rgba(255,255,255,0.72); border: 1px solid rgba(255,255,255,0.9); border-radius: 22px; overflow: hidden; backdrop-filter: blur(16px); box-shadow: 0 12px 32px rgba(45,107,255,0.08); }
                .item { display: flex; align-items: center; gap: 12px; padding: 14px 18px; text-decoration: none; color: inherit; border-bottom: 1px solid rgba(22,26,38,0.06); }
                .item:last-child { border-bottom: none; }
                .item:hover { background: rgba(45,107,255,0.08); }
                .ico { font-size: 20px; width: 28px; text-align: center; }
                .name { flex: 1; font-weight: 500; word-break: break-word; }
                .meta { font-size: 12px; color: #5b6680; white-space: nowrap; }
              </style>
            </head>
            <body>
              <div class="wrap">
                <h1>KG <span>Manager</span></h1>
                <div class="path">Server Lokal Wi-Fi · ${escapeHtml(normalized)}</div>
                <div class="card">${if (rows.isNotEmpty()) rows else "<div class='item'>Folder kosong</div>"}</div>
              </div>
            </body>
            </html>
        """.trimIndent()
        sendText(out, "200 OK", "text/html; charset=utf-8", html)
    }

    private fun sendFile(out: OutputStream, file: File) {
        val mime = guessMimeType(file.name)
        val safeName = file.name.replace("\"", "")
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: $mime\r\n")
            append("Content-Length: ${file.length()}\r\n")
            append("Content-Disposition: inline; filename=\"$safeName\"\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.UTF_8))
        FileInputStream(file).use { it.copyTo(out) }
        out.flush()
    }

    private fun sendText(out: OutputStream, status: String, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $status\r\nContent-Type: $contentType\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun detectLocalIp(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return@runCatching addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}

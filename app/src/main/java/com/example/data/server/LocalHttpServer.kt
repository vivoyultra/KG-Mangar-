package com.example.data.server

import com.example.data.model.FileEntry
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
import org.json.JSONArray
import org.json.JSONObject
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
    @Volatile
    private var sharedSelection: List<FileEntry> = emptyList()
    @Volatile
    private var isSelectionMode: Boolean = false

    private val _status = MutableStateFlow(ServerStatus())
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    fun start(rootDir: File, preferredPort: Int = 8080) {
        isSelectionMode = false
        sharedSelection = emptyList()
        sharedRoot = rootDir
        startInternal(preferredPort, rootDir.absolutePath, rootDir.name.ifBlank { "Penyimpanan" })
    }

    /**
     * SHAREit-style QR transfer mode: exposes ONLY the selected files via
     * `/manifest.json`, `/file/{index}`, and a clean browser download UI.
     */
    fun startForSelection(entries: List<FileEntry>, preferredPort: Int = 8080) {
        val valid = entries.filter { !it.isDirectory && !it.isSaf && File(it.path).exists() }
        isSelectionMode = true
        sharedSelection = valid
        sharedRoot = File("/")
        startInternal(preferredPort, "QR_SHARE", "${valid.size} file dipilih")
    }

    private fun startInternal(preferredPort: Int, rootPath: String, rootLabel: String) {
        if (_status.value.isRunning) {
            stop()
        }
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
                rootPath = rootPath,
                rootLabel = rootLabel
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
        isSelectionMode = false
        sharedSelection = emptyList()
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

            if (isSelectionMode) {
                handleSelectionRequest(client.getOutputStream(), decoded)
                return
            }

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

    private fun handleSelectionRequest(out: OutputStream, path: String) {
        val list = sharedSelection
        when {
            path == "/manifest.json" -> {
                val arr = JSONArray()
                list.forEachIndexed { idx, entry ->
                    val f = File(entry.path)
                    arr.put(
                        JSONObject().apply {
                            put("index", idx)
                            put("name", entry.name)
                            put("size", if (f.exists()) f.length() else entry.sizeBytes)
                            put("mime", entry.mimeType.ifBlank { guessMimeType(entry.name) })
                            put("url", "/file/$idx")
                        }
                    )
                }
                val root = JSONObject().apply {
                    put("app", "KG Manager")
                    put("count", list.size)
                    put("files", arr)
                }
                sendText(out, "200 OK", "application/json; charset=utf-8", root.toString())
            }
            path.startsWith("/file/") -> {
                val idx = path.removePrefix("/file/").substringBefore("/").toIntOrNull()
                val entry = idx?.let { list.getOrNull(it) }
                val file = entry?.let { File(it.path) }
                if (file == null || !file.exists() || !file.canRead()) {
                    sendText(out, "404 Not Found", "text/plain", "File tidak ditemukan")
                    return
                }
                sendFile(out, file, asAttachment = true, downloadName = entry.name)
            }
            else -> sendSelectionHtml(out, list)
        }
    }

    private fun sendSelectionHtml(out: OutputStream, list: List<FileEntry>) {
        val rows = buildString {
            list.forEachIndexed { idx, entry ->
                append(
                    """<a class="item" href="/file/$idx"><span class="ico">📦</span><span class="name">${escapeHtml(entry.name)}</span><span class="meta">${formatFileSize(entry.sizeBytes)}</span></a>"""
                )
            }
        }
        val html = """
            <!doctype html>
            <html lang="id">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>KG Manager — Berbagi QR</title>
              <style>
                body { font-family: system-ui, -apple-system, sans-serif; margin: 0; padding: 24px; background: linear-gradient(135deg,#dbd4ff,#eef2fc,#cfe0ff); min-height: 100vh; color: #161a26; }
                .wrap { max-width: 680px; margin: 0 auto; }
                h1 { font-size: 24px; margin: 0 0 6px; }
                h1 span { color: #2d6bff; }
                .path { font-size: 13px; color: #54607a; margin-bottom: 18px; }
                .card { background: rgba(255,255,255,0.78); border: 1px solid rgba(255,255,255,0.92); border-radius: 22px; overflow: hidden; box-shadow: 0 12px 32px rgba(45,107,255,0.08); }
                .item { display: flex; align-items: center; gap: 12px; padding: 14px 18px; text-decoration: none; color: inherit; border-bottom: 1px solid rgba(22,26,38,0.06); }
                .item:last-child { border-bottom: none; }
                .item:hover { background: rgba(45,107,255,0.08); }
                .ico { font-size: 20px; width: 28px; text-align: center; }
                .name { flex: 1; font-weight: 600; word-break: break-word; }
                .meta { font-size: 12px; color: #5b6680; white-space: nowrap; }
              </style>
            </head>
            <body>
              <div class="wrap">
                <h1>KG <span>Manager</span></h1>
                <div class="path">Berbagi Cepat QR · ${list.size} file siap diunduh</div>
                <div class="card">${if (rows.isNotEmpty()) rows else "<div class='item'>Tidak ada file dipilih</div>"}</div>
              </div>
            </body>
            </html>
        """.trimIndent()
        sendText(out, "200 OK", "text/html; charset=utf-8", html)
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
                .card { background: rgba(255,255,255,0.72); border: 1px solid rgba(255,255,255,0.9); border-radius: 22px; overflow: hidden; box-shadow: 0 12px 32px rgba(45,107,255,0.08); }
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

    private fun sendFile(
        out: OutputStream,
        file: File,
        asAttachment: Boolean = false,
        downloadName: String = file.name
    ) {
        val effectiveName = downloadName.ifBlank { file.name }
        val mime = guessMimeType(effectiveName)
        val safeName = effectiveName.replace("\"", "").replace("\r", "").replace("\n", "")
        val disposition = if (asAttachment) "attachment" else "inline"
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: $mime\r\n")
            append("Content-Length: ${file.length()}\r\n")
            append("Content-Disposition: $disposition; filename=\"$safeName\"\r\n")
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

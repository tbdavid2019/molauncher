// molauncher contributors: added LAN wireless book transfer + text-to-EPUB foreground service (adapted from momobook-tune), 2026-12-19. SPDX-License-Identifier: Apache-2.0
package com.saranomy.nolauncher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.IBinder
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class WirelessTransferService : Service() {
    private var server: ServerSocket? = null
    private var clientPool: ExecutorService? = null

    @Volatile
    private var lastUseMs: Long = 0L

    @Volatile
    private var failedPinAttempts: Int = 0

    @Volatile
    private var pinLockedUntilMs: Long = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_NOT_STICKY
        val targetDir = resolveBooksDir(this)
        activeDir = targetDir
        pin = String.format(Locale.ROOT, "%04d", SecureRandom().nextInt(10_000))
        val port = findAndBindServerSocket()
        if (port < 0) {
            stopSelf()
            return START_NOT_STICKY
        }
        url = "http://${localWifiIp()}:$port"

        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel("transfer", "無線傳書", NotificationManager.IMPORTANCE_LOW)
        )
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, DashboardActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notif = Notification.Builder(this, "transfer")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("無線傳書 $url")
            .setContentText("驗證碼 $pin · 閒置 30 分鐘自動關閉")
            .setContentIntent(pendingIntent)
            .build()
        startForeground(1001, notif)

        running = true
        failedPinAttempts = 0
        pinLockedUntilMs = 0L
        lastUseMs = System.currentTimeMillis()
        clientPool = Executors.newFixedThreadPool(MAX_CONCURRENT_CLIENTS)
        Thread(::serveLoop, "wireless-transfer").start()
        Thread(::idleWatchLoop, "wireless-transfer-idle").start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        runCatching { server?.close() }
        server = null
        runCatching { clientPool?.shutdownNow() }
        clientPool = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun findAndBindServerSocket(): Int {
        for (port in 8080..8085) {
            try {
                server = ServerSocket(port)
                return port
            } catch (_: IOException) {
            }
        }
        return -1
    }

    private fun idleWatchLoop() {
        while (running) {
            try {
                Thread.sleep(60_000L)
            } catch (_: InterruptedException) {
                return
            }
            if (System.currentTimeMillis() - lastUseMs > 30 * 60_000L) {
                stopSelf()
                return
            }
        }
    }

    private fun serveLoop() {
        val ss = server ?: return
        try {
            while (running) {
                val client = ss.accept()
                val pool = clientPool
                if (pool == null || pool.isShutdown) {
                    runCatching { client.close() }
                    break
                }
                try {
                    pool.execute { handleClient(client) }
                } catch (_: Throwable) {
                    runCatching { client.close() }
                }
            }
        } catch (_: IOException) {
            if (running) stopSelf()
        }
    }

    private fun checkPinOrReject(out: OutputStream, givenPin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < pinLockedUntilMs) {
            replyHtml(out, 429, "驗證碼錯誤次數過多，請 60 秒後再試")
            return false
        }
        if (givenPin != pin) {
            val fails = ++failedPinAttempts
            if (fails >= MAX_PIN_ATTEMPTS) {
                pinLockedUntilMs = now + PIN_LOCKOUT_MS
                failedPinAttempts = 0
            }
            replyHtml(out, 403, "驗證碼錯誤")
            return false
        }
        failedPinAttempts = 0
        pinLockedUntilMs = 0L
        return true
    }

    private fun handleClient(sock: Socket) {
        lastUseMs = System.currentTimeMillis()
        val booksDir = resolveBooksDir(this).also { activeDir = it }
        try {
            sock.use { c ->
                c.soTimeout = 60_000
                val input = BufferedInputStream(c.getInputStream(), 65536)
                val out = c.getOutputStream()
                val reqLine = readLineAscii(input) ?: return
                var contentLength = 0L
                var contentType = ""
                while (true) {
                    val header = readLineAscii(input) ?: break
                    if (header.isEmpty()) break
                    val lower = header.lowercase(Locale.ROOT)
                    if (lower.startsWith("content-length:")) {
                        contentLength = header.substring(15).trim().toLongOrNull() ?: 0L
                    } else if (lower.startsWith("content-type:")) {
                        contentType = header.substring(13).trim()
                    }
                }
                val parts = reqLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val pathAndQuery = parts[1]
                val query = pathAndQuery.substringAfter('?', "")
                val givenPin = queryParam(query, "pin")

                if (method == "POST" && (pathAndQuery.startsWith("/text") || pathAndQuery.startsWith("/delete"))) {
                    if (!checkPinOrReject(out, givenPin)) return
                    val maxBody = contentLength.coerceIn(0L, 2_000_000L).toInt()
                    val form = String(readExact(input, maxBody), StandardCharsets.UTF_8)
                    if (pathAndQuery.startsWith("/delete")) {
                        val name = File(queryParam(form, "name")).name
                        val target = File(booksDir, name)
                        val msg = if (name.isNotEmpty() && target.isFile && target.delete()) {
                            "已刪除：$name"
                        } else {
                            "找不到檔案或權限不足"
                        }
                        replyHtml(out, 200, msg)
                    } else {
                        val text = queryParam(form, "t")
                        if (text.trim().isEmpty()) {
                            replyHtml(out, 400, "沒有內容")
                            return
                        }
                        val firstLine = text.trim().split("\n", limit = 2)[0]
                            .replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1f]"), "")
                            .trim()
                            .take(24)
                        booksDir.mkdirs()
                        val title = firstLine.ifEmpty { "筆記" }
                        val dst = uniqueFile(booksDir, "$title.epub")
                        FileOutputStream(dst).use { it.write(EpubMaker.make(title, text)) }
                        replyHtml(out, 200, "已存成：${dst.name}")
                    }
                    return
                }

                if (method == "POST" && pathAndQuery.startsWith("/upload")) {
                    if (!checkPinOrReject(out, givenPin)) return
                    if (contentLength > MAX_UPLOAD_BYTES) {
                        replyHtml(out, 413, "單次上傳不可超過 ${MAX_UPLOAD_BYTES / (1024 * 1024)} MB")
                        return
                    }
                    val usable = booksDir.usableSpace
                    if (usable > 0L && contentLength > usable - MIN_FREE_SPACE_BYTES) {
                        replyHtml(out, 413, "裝置剩餘空間不足")
                        return
                    }
                    val bIdx = contentType.indexOf("boundary=")
                    if (bIdx < 0) {
                        replyHtml(out, 400, "格式錯誤")
                        return
                    }
                    val boundary = contentType.substring(bIdx + 9).substringBefore(';').replace("\"", "").trim()
                    val saved = receiveMultipart(input, boundary, booksDir, MAX_UPLOAD_BYTES)
                    replyHtml(out, 200, if (saved.isEmpty()) "沒有收到檔案或超出大小上限" else "已傳到閱讀器：$saved")
                } else {
                    val unlocked = if (givenPin.isNotEmpty()) checkPinOrReject(out, givenPin) else false
                    if (givenPin.isNotEmpty() && !unlocked) return
                    renderHomePage(out, booksDir, showFiles = unlocked, activePin = if (unlocked) givenPin else "")
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun receiveMultipart(input: InputStream, boundary: String, booksDir: File, maxTotalBytes: Long): String {
        val delim = "\r\n--$boundary".toByteArray(StandardCharsets.ISO_8859_1)
        booksDir.mkdirs()
        val saved = StringBuilder()
        var totalWritten = 0L
        readLineAscii(input)
        while (true) {
            var fileName: String? = null
            while (true) {
                val h = readLineAscii(input) ?: break
                if (h.isEmpty()) break
                val idx = h.indexOf("filename=\"")
                if (idx >= 0) {
                    val endIdx = h.indexOf('"', idx + 10)
                    if (endIdx > idx + 10) {
                        fileName = h.substring(idx + 10, endIdx)
                    }
                }
            }
            var outStream: OutputStream? = null
            var tmp: File? = null
            var dst: File? = null
            var committed = false
            try {
                if (!fileName.isNullOrEmpty()) {
                    val safeName = File(fileName.replace('\\', '/')).name.replace(Regex("[\\x00-\\x1f]"), "")
                    if (safeName.isNotEmpty()) {
                        dst = uniqueFile(booksDir, safeName)
                        tmp = File(booksDir, ".${dst.name}.part")
                        outStream = BufferedOutputStream(FileOutputStream(tmp), 65536)
                    }
                }
                val remaining = (maxTotalBytes - totalWritten).coerceAtLeast(0L)
                val result = copyUntilDelimiter(input, delim, outStream, remaining)
                totalWritten += result.bytesWritten
                if (outStream != null && tmp != null && dst != null) {
                    outStream.close()
                    outStream = null
                    if (!result.limitExceeded && tmp.length() > 0 && tmp.renameTo(dst)) {
                        committed = true
                        if (saved.isNotEmpty()) saved.append("、")
                        saved.append(dst.name)
                    }
                }
                lastUseMs = System.currentTimeMillis()
                if (result.limitExceeded || !result.hasMore) break
            } finally {
                runCatching { outStream?.close() }
                if (!committed) runCatching { tmp?.delete() }
            }
        }
        return saved.toString()
    }

    private data class CopyResult(val hasMore: Boolean, val bytesWritten: Long, val limitExceeded: Boolean)

    private fun copyUntilDelimiter(input: InputStream, delim: ByteArray, out: OutputStream?, maxBytes: Long): CopyResult {
        val n = delim.size
        var matched = 0
        var written = 0L
        val pend = ByteArray(n)
        while (true) {
            val c = input.read()
            if (c == -1) return CopyResult(hasMore = false, bytesWritten = written, limitExceeded = false)
            if (c == (delim[matched].toInt() and 0xFF)) {
                pend[matched++] = c.toByte()
                if (matched == n) {
                    val a = input.read()
                    val b = input.read()
                    return CopyResult(hasMore = !(a == '-'.code && b == '-'.code), bytesWritten = written, limitExceeded = false)
                }
            } else {
                if (matched > 0) {
                    if (written + matched > maxBytes) {
                        return CopyResult(hasMore = false, bytesWritten = written, limitExceeded = true)
                    }
                    out?.write(pend, 0, matched)
                    written += matched
                    matched = 0
                    if (c == (delim[0].toInt() and 0xFF)) {
                        pend[matched++] = c.toByte()
                        continue
                    }
                }
                if (written + 1 > maxBytes) {
                    return CopyResult(hasMore = false, bytesWritten = written, limitExceeded = true)
                }
                out?.write(c)
                written++
            }
        }
    }

    private fun renderHomePage(out: OutputStream, booksDir: File, showFiles: Boolean, activePin: String) {
        val listSection = if (showFiles) {
            val listHtml = StringBuilder()
            val files = booksDir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
            for (f in files) {
                if (!f.isFile || f.name.startsWith(".")) continue
                val escName = escapeHtml(f.name)
                val attrName = escName.replace("\"", "&quot;")
                listHtml.append("<li>").append(escName)
                    .append(String.format(Locale.ROOT, " <small>(%.1f MB)</small> ", f.length() / 1048576.0))
                    .append("<form method=post style='display:inline' onsubmit=\"if(!confirm('刪除？'))return false;this.action='/delete?pin='+encodeURIComponent(document.forms[0].p.value)\">")
                    .append("<input type=hidden name=name value=\"").append(attrName).append("\"><button>刪除</button></form></li>")
            }
            "<h2>已經在閱讀器上的檔案</h2><ul>$listHtml</ul>"
        } else {
            "<form method=get action='/'><input type=hidden name=pin value=''>" +
                "<button type=button style='font-size:18px' onclick=\"location.href='/?pin='+encodeURIComponent(document.forms[0].p.value)\">輸入驗證碼後查看／管理閱讀器上的檔案</button></form>"
        }
        val safePinAttr = escapeHtml(activePin).replace("\"", "&quot;")
        val html = "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>" +
            "<title>傳書到 momoBOOK</title><body style='font:20px sans-serif;margin:1.5em;max-width:40em'>" +
            "<h1>傳書到 momoBOOK</h1>" +
            "<form method=post enctype=multipart/form-data onsubmit=\"this.action='/upload?pin='+encodeURIComponent(this.p.value);document.getElementById('s').textContent='傳送中…'\">" +
            "<p>驗證碼（閱讀器畫面上顯示的 4 位數）<br><input name=p value=\"$safePinAttr\" inputmode=numeric maxlength=4 style='font-size:28px;width:5em'></p>" +
            "<p><input type=file name=f multiple accept='.epub,.pdf,.txt,.mobi,.azw3,.cbz,.fb2,.djvu' style='font-size:20px'></p>" +
            "<p><button style='font-size:24px;padding:.4em 1.5em'>傳送</button> <span id=s></span></p></form>" +
            "<h2>傳一段文字（自動轉 EPUB）</h2><form method=post onsubmit=\"this.action='/text?pin='+encodeURIComponent(document.forms[0].p.value)\">" +
            "<textarea name=t rows=6 style='width:100%;font-size:18px' placeholder='貼上文章或筆記，會變成一本 EPUB 電子書（第一行當書名）'></textarea>" +
            "<p><button style='font-size:20px'>存到閱讀器</button>（驗證碼用上面那一格）</p></form>" +
            "<p>儲存路徑：<b>${escapeHtml(booksDir.absolutePath)}</b>（單次上限 512 MB）</p>" +
            listSection +
            "<hr><p style='font-size:14px'>molauncher · GNU AGPL-3.0-or-later（原始碼與授權見專案倉庫）</p>"
        sendHttp(out, 200, html)
    }

    private fun localWifiIp(): String {
        val wm = applicationContext.getSystemService(WIFI_SERVICE) as? WifiManager ?: return "127.0.0.1"
        val ip = wm.connectionInfo?.ipAddress ?: 0
        if (ip == 0) return "127.0.0.1"
        return "${ip and 255}.${ip shr 8 and 255}.${ip shr 16 and 255}.${ip shr 24 and 255}"
    }

    companion object {
        const val MAX_UPLOAD_BYTES = 512L * 1024L * 1024L
        const val MIN_FREE_SPACE_BYTES = 32L * 1024L * 1024L
        const val MAX_CONCURRENT_CLIENTS = 6
        const val MAX_PIN_ATTEMPTS = 5
        const val PIN_LOCKOUT_MS = 60_000L

        @Volatile
        var running: Boolean = false
            private set

        @Volatile
        var pin: String = ""
            private set

        @Volatile
        var url: String = ""
            private set

        @Volatile
        var activeDir: File = File("/sdcard/Books")
            private set

        fun start(context: Context) {
            context.startForegroundService(Intent(context, WirelessTransferService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WirelessTransferService::class.java))
        }

        fun resolveBooksDir(context: Context): File {
            val publicBooks = File("/sdcard/Books")
            val canManage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else true
            if (canManage || publicBooks.canWrite()) {
                runCatching { publicBooks.mkdirs() }
                if (publicBooks.isDirectory && publicBooks.canWrite()) return publicBooks
            }
            return context.getExternalFilesDir("Books")?.apply { mkdirs() } ?: File(context.filesDir, "Books").apply { mkdirs() }
        }

        private fun uniqueFile(dir: File, name: String): File {
            var f = File(dir, name)
            if (!f.exists()) return f
            val dot = name.lastIndexOf('.')
            val base = if (dot > 0) name.substring(0, dot) else name
            val ext = if (dot > 0) name.substring(dot) else ""
            var i = 2
            while (true) {
                f = File(dir, "$base ($i)$ext")
                if (!f.exists()) return f
                i++
            }
        }

        private fun queryParam(q: String, key: String): String {
            for (kv in q.split('&')) {
                val eq = kv.indexOf('=')
                if (eq > 0 && kv.substring(0, eq) == key) {
                    return runCatching { URLDecoder.decode(kv.substring(eq + 1), "UTF-8") }.getOrDefault("")
                }
            }
            return ""
        }

        private fun readExact(input: InputStream, n: Int): ByteArray {
            val buf = ByteArray(n.coerceAtLeast(0))
            var off = 0
            while (off < buf.size) {
                val r = input.read(buf, off, buf.size - off)
                if (r <= 0) break
                off += r
            }
            return if (off == buf.size) buf else buf.copyOf(off)
        }

        private fun readLineAscii(input: InputStream): String? {
            val b = ByteArrayOutputStream()
            while (true) {
                val c = input.read()
                if (c == -1) return if (b.size() == 0) null else b.toString("UTF-8")
                if (c == '\n'.code) break
                if (c != '\r'.code) b.write(c)
                if (b.size() > 8192) break
            }
            return b.toString("UTF-8")
        }

        private fun replyHtml(out: OutputStream, code: Int, msg: String) {
            val html = "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>" +
                "<body style='font:20px sans-serif;margin:2em'><p>${escapeHtml(msg)}</p><p><a href='/'>再傳一個</a></p>"
            sendHttp(out, code, html)
        }

        private fun sendHttp(out: OutputStream, code: Int, html: String) {
            val bytes = html.toByteArray(StandardCharsets.UTF_8)
            val status = when (code) {
                200 -> "OK"
                400 -> "Bad Request"
                403 -> "Forbidden"
                413 -> "Payload Too Large"
                429 -> "Too Many Requests"
                else -> "Error"
            }
            out.write(
                ("HTTP/1.1 $code $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n")
                    .toByteArray(StandardCharsets.ISO_8859_1)
            )
            out.write(bytes)
            out.flush()
        }

        private fun escapeHtml(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }
}

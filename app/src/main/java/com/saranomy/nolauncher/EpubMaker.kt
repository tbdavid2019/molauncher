// molauncher contributors: added minimal EPUB 2 builder for wireless text-to-book transfer (adapted from momobook-tune), 2026-12-19. SPDX-License-Identifier: Apache-2.0
package com.saranomy.nolauncher

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Packages plain UTF-8 text into a minimal valid EPUB 2 (`zh-TW`) so KOReader
 * and other reading apps can reflow and apply Traditional Chinese typography.
 */
object EpubMaker {
    fun make(title: String, text: String): ByteArray {
        val cleanTitle = title.trim().ifEmpty { "筆記" }
        val escTitle = escapeXml(cleanTitle)
        val bo = ByteArrayOutputStream()
        ZipOutputStream(bo).use { z ->
            val mimetype = "application/epub+zip".toByteArray(StandardCharsets.US_ASCII)
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimetype.size.toLong()
                crc = CRC32().apply { update(mimetype) }.value
            }
            z.putNextEntry(mimeEntry)
            z.write(mimetype)
            z.closeEntry()

            putUtf8(
                z,
                "META-INF/container.xml",
                "<?xml version=\"1.0\"?><container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\">" +
                    "<rootfiles><rootfile full-path=\"content.opf\" media-type=\"application/oebps-package+xml\"/></rootfiles></container>"
            )

            putUtf8(
                z,
                "content.opf",
                "<?xml version=\"1.0\" encoding=\"utf-8\"?><package xmlns=\"http://www.idpf.org/2007/opf\" version=\"2.0\" unique-identifier=\"id\">" +
                    "<metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">" +
                    "<dc:title>$escTitle</dc:title><dc:language>zh-TW</dc:language>" +
                    "<dc:identifier id=\"id\">urn:uuid:${UUID.randomUUID()}</dc:identifier>" +
                    "</metadata>" +
                    "<manifest><item id=\"t\" href=\"text.xhtml\" media-type=\"application/xhtml+xml\"/>" +
                    "<item id=\"ncx\" href=\"toc.ncx\" media-type=\"application/x-dtbncx+xml\"/></manifest>" +
                    "<spine toc=\"ncx\"><itemref idref=\"t\"/></spine></package>"
            )

            putUtf8(
                z,
                "toc.ncx",
                "<?xml version=\"1.0\" encoding=\"utf-8\"?><ncx xmlns=\"http://www.daisy.org/z3986/2005/ncx/\" version=\"2005-1\">" +
                    "<head/><docTitle><text>$escTitle</text></docTitle>" +
                    "<navMap><navPoint id=\"p1\" playOrder=\"1\"><navLabel><text>$escTitle</text></navLabel>" +
                    "<content src=\"text.xhtml\"/></navPoint></navMap></ncx>"
            )

            val body = StringBuilder()
            var first = true
            for (rawLine in text.replace("\r", "").split("\n")) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                if (first) {
                    body.append("<h2>").append(escapeXml(line)).append("</h2>\n")
                    first = false
                } else {
                    body.append("<p>").append(escapeXml(line)).append("</p>\n")
                }
            }
            if (first) {
                body.append("<h2>").append(escTitle).append("</h2>\n")
            }

            putUtf8(
                z,
                "text.xhtml",
                "<?xml version=\"1.0\" encoding=\"utf-8\"?><html xmlns=\"http://www.w3.org/1999/xhtml\" xml:lang=\"zh-TW\">" +
                    "<head><title>$escTitle</title></head><body>\n$body</body></html>"
            )
        }
        return bo.toByteArray()
    }

    private fun putUtf8(z: ZipOutputStream, name: String, content: String) {
        z.putNextEntry(ZipEntry(name))
        z.write(content.toByteArray(StandardCharsets.UTF_8))
        z.closeEntry()
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}

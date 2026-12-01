package com.gitmob.android.feature.upload

import java.io.File
import java.security.MessageDigest

/**
 * 计算 git blob 的 SHA-1：sha1("blob " + 长度 + "\0" + 内容)
 *
 * 用它与仓库 tree 里已有 blob 的 sha 直接比对，无需下载远端内容，
 * 就能判断文件是否真的变化（未变化的文件不产生任何上传请求）。
 */
object GitBlob {

    private val HEX = "0123456789abcdef".toCharArray()

    fun sha1Bytes(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-1")
        md.update("blob ${bytes.size}".toByteArray(Charsets.UTF_8))
        md.update(0)
        md.update(bytes)
        return toHex(md.digest())
    }

    fun sha1File(file: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        md.update("blob ${file.length()}".toByteArray(Charsets.UTF_8))
        md.update(0)
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) md.update(buffer, 0, read)
            }
        }
        return toHex(md.digest())
    }

    private fun toHex(digest: ByteArray): String {
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xff
            sb.append(HEX[v ushr 4])
            sb.append(HEX[v and 0x0f])
        }
        return sb.toString()
    }
}

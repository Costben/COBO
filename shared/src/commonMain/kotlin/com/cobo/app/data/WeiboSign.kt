package com.cobo.app.data

import com.cobo.app.platform.md5Hex
import com.cobo.app.platform.sha512Hex

object WeiboSign {
    private const val SALT = "10EA095010"
    internal const val PIN = "5l0WXnhiY4pJ794KIJ7Rw5F45VXg9sjo"

    /**
     * 微博客户端 `SLib.newCalculateS(info, 3)`（v3 签名算法，适用于 14.x / 16.12.2 等新版渠道）：
     * - `first = sha512(md5(PIN) + md5(from) + md5(info))`
     * - `second = sha512(md5(from) + md5(info))`
     * - 循环 8 次：`index = second[15 * i + index].code and 0xF; out[i] = first[15 * i + index]`
     */
    fun s(info: String, salt: String = SALT): String {
        val first = sha512(md5(PIN) + md5(salt) + md5(info)).encodeToByteArray()
        val second = sha512(md5(salt) + md5(info)).encodeToByteArray()
        val out = CharArray(8)
        var index = 0
        for (i in 0 until 8) {
            index = second[15 * i + index].toInt() and 0xF
            out[i] = (first[index + 15 * i].toInt() and 0xFF).toChar()
        }
        return out.concatToString()
    }

    internal fun md5(text: String): String = md5Hex(text)
    internal fun sha512(text: String): String = sha512Hex(text)
}

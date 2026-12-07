package com.iptv.player.core.util

/**
 * 频道名的「自然序」比较：把数字段当数字比，让 CCTV1 / CCTV2 / CCTV10 按人看顺序排，
 * 而不是字典序（字典序会把 CCTV10 排在 CCTV2 前面）。
 */
object ChannelNameOrder : Comparator<String> {

    override fun compare(a: String, b: String): Int {
        val ta = tokenize(a)
        val tb = tokenize(b)
        var i = 0
        while (i < ta.size && i < tb.size) {
            val x = ta[i]
            val y = tb[i]
            val bothNumber = x.all { it.isDigit() } && y.all { it.isDigit() }
            val cmp = if (bothNumber && x.isNotEmpty() && y.isNotEmpty()) {
                val nx = x.toLongOrNull()
                val ny = y.toLongOrNull()
                if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
            } else {
                x.compareTo(y, ignoreCase = true)
            }
            if (cmp != 0) return cmp
            i++
        }
        // 前缀相同时，段数少的排前面（「CCTV1」在「CCTV1 综合」之前）
        if (ta.size != tb.size) return ta.size.compareTo(tb.size)
        return a.compareTo(b, ignoreCase = true)
    }

    /** 切成「数字段」和「非数字段」两类 token */
    private fun tokenize(s: String): List<String> {
        val out = ArrayList<String>(8)
        val sb = StringBuilder()
        var digit = false
        var started = false
        for (ch in s) {
            if (!ch.isLetterOrDigit()) {
                if (sb.isNotEmpty()) {
                    out += sb.toString()
                    sb.clear()
                }
                started = false
                continue
            }
            val isDigit = ch.isDigit()
            if (started && isDigit != digit) {
                out += sb.toString()
                sb.clear()
            }
            sb.append(ch)
            digit = isDigit
            started = true
        }
        if (sb.isNotEmpty()) out += sb.toString()
        return out
    }
}

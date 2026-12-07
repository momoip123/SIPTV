package com.iptv.player.core.util

import java.util.Locale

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
                val lower = x.lowercase(Locale.ROOT).compareTo(y.lowercase(Locale.ROOT))
                if (lower != 0) lower else x.compareTo(y)
            }
            if (cmp != 0) return cmp
            i++
        }
        // 前缀相同时，段数少的排前面（「CCTV1」在「CCTV1 综合」之前）
        if (ta.size != tb.size) return ta.size.compareTo(tb.size)
        // 先用「全小写」比，再拿原串兜底：compareToIgnoreCase 在部分字符上不满足
        // 传递性，几千个频道一起排序时可能抛出 "Comparison method violates its
        // general contract" 直接把首页搞崩，换成这个二元键就是严格的字典序。
        val lower = a.lowercase(Locale.ROOT).compareTo(b.lowercase(Locale.ROOT))
        return if (lower != 0) lower else a.compareTo(b)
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

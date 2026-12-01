package com.iptv.player.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 字阶（对齐参考截图）：
 * - 页面标题 24sp / ExtraBold
 * - 分组标题 16sp / ExtraBold
 * - 卡片主标题 15sp / Bold，副信息 12sp / #9AA8C4
 * - 正文 14–15sp，胶囊 13sp / SemiBold
 * - 底部导航 11sp / Medium
 */
object IptvText {
    /** 页面大标题：24sp / ExtraBold */
    val pageTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.5.sp
    )

    /** 频道页品牌标题：24sp / ExtraBold */
    val brandTitle = pageTitle

    /** 页面副标题：12sp / #9AA8C4 */
    val subtitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    )

    /** 分组标题：16sp / ExtraBold */
    val sectionTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    )

    /** 列表正文：15sp */
    val body16 = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    )

    /** 列表正文：14sp */
    val body15 = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )

    /** 副信息 / 提示：12sp */
    val caption = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    )

    /** 卡片主标题：15sp / Bold */
    val cardTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    )

    /** 按钮文字：16sp / Bold */
    val button = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    )

    /** 胶囊：13sp / SemiBold */
    val chip = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 17.sp
    )

    /** 底部导航文字：11sp / Medium */
    val navLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )

    /** 统计数字：19sp / ExtraBold（主色） */
    val statValue = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 19.sp,
        lineHeight = 23.sp
    )

    /** 统计标签：11sp */
    val statLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )

    /** 空态标题：20sp / ExtraBold */
    val emptyTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    )

    /** 空态说明：14sp / 行高 1.9 */
    val emptyDesc = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 26.sp
    )

    /** 小标签 / 徽章：11sp / Bold */
    val badge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )

    /** 弹窗标题：16sp / Bold */
    val sheetTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 21.sp
    )
}

val IptvTypography = Typography(
    displayLarge = IptvText.pageTitle,
    headlineLarge = IptvText.pageTitle,
    headlineMedium = IptvText.brandTitle,
    headlineSmall = IptvText.sectionTitle,
    titleLarge = IptvText.sheetTitle,
    titleMedium = IptvText.sectionTitle,
    titleSmall = IptvText.caption,
    bodyLarge = IptvText.body16,
    bodyMedium = IptvText.body15,
    bodySmall = IptvText.caption,
    labelLarge = IptvText.button,
    labelMedium = IptvText.chip,
    labelSmall = IptvText.caption
)

package com.iptv.player.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 字阶规范（统一，不允许页面私自写死字号）：
 * - 页面大标题 26sp 加粗
 * - 频道页品牌标题 24sp 加粗，副标题 13sp 灰
 * - 分组标题 / 卡片标题 17sp 加粗
 * - 列表正文 15–16sp，副信息 13sp
 * - 底部导航文字 11sp 加粗
 */
object IptvText {
    /** 页面大标题：26sp / Bold */
    val pageTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    )

    /** 频道页品牌标题：24sp / Bold */
    val brandTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    )

    /** 副标题：13sp / 灰 */
    val subtitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )

    /** 分组标题 / 卡片标题：17sp / Bold */
    val sectionTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 24.sp
    )

    /** 列表正文：16sp */
    val body16 = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    )

    /** 列表正文：15sp */
    val body15 = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    )

    /** 副信息 / 提示：13sp */
    val caption = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )

    /** 卡片主标题：17sp / Bold，用于频道名等 */
    val cardTitle = sectionTitle

    /** 按钮文字：16sp / Bold */
    val button = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    )

    /** 筛选胶囊：14sp / SemiBold */
    val chip = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    )

    /** 底部导航文字：11sp / Bold */
    val navLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )

    /** 统计数字：18sp / Bold（主色） */
    val statValue = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 22.sp
    )

    /** 统计标签：12sp */
    val statLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )

    /** 弹窗标题：18sp / Bold */
    val sheetTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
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
    labelMedium = IptvText.caption,
    labelSmall = IptvText.navLabel
)

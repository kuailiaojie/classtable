package com.kxin.classtable.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.kxin.classtable.design.LocalCourseColorScheme
import com.kxin.classtable.design.YohakuTheme
import com.kxin.classtable.domain.model.CourseColorScheme

/**
 * 应用级主题:Yohaku 设计系统 + 当前课程配色方案。
 *
 * 独立 UI 库只提供与业务无关的纸面色板、字阶和组件,不认识课程/设置模型;
 * 这里把应用侧的 [CourseColorScheme] 注入设计系统提供的 CompositionLocal,
 * 让所有课程淡彩随设置一起更新。依赖方向始终是 app → yohaku。
 */
@Composable
fun ClasstableTheme(
    darkTheme: Boolean,
    accent: Color,
    courseScheme: CourseColorScheme,
    content: @Composable () -> Unit,
) {
    YohakuTheme(darkTheme = darkTheme, accent = accent) {
        CompositionLocalProvider(
            LocalCourseColorScheme provides courseScheme,
            content = content,
        )
    }
}

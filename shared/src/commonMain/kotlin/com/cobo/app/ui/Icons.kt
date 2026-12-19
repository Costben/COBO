package com.cobo.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.cobo.app.data.BottomBarItem
import com.cobo.app.data.NotificationTab
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Contacts
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Email
import io.github.suqi8.coui.kmp.icon.extended.Filter
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.icon.line.ArrowDown
import io.github.suqi8.coui.kmp.icon.line.ArrowUp
import io.github.suqi8.coui.kmp.icon.line.At
import io.github.suqi8.coui.kmp.icon.line.Block
import io.github.suqi8.coui.kmp.icon.line.Bookmark
import io.github.suqi8.coui.kmp.icon.line.Check
import io.github.suqi8.coui.kmp.icon.line.ChevronDown
import io.github.suqi8.coui.kmp.icon.line.Cloud
import io.github.suqi8.coui.kmp.icon.line.Comment
import io.github.suqi8.coui.kmp.icon.line.Emoji
import io.github.suqi8.coui.kmp.icon.line.ExpandFullscreen
import io.github.suqi8.coui.kmp.icon.line.FloatingWindow
import io.github.suqi8.coui.kmp.icon.line.Follow
import io.github.suqi8.coui.kmp.icon.line.Globe
import io.github.suqi8.coui.kmp.icon.line.Heart
import io.github.suqi8.coui.kmp.icon.line.History
import io.github.suqi8.coui.kmp.icon.line.Image
import io.github.suqi8.coui.kmp.icon.line.Location
import io.github.suqi8.coui.kmp.icon.line.Messages
import io.github.suqi8.coui.kmp.icon.line.NavHome
import io.github.suqi8.coui.kmp.icon.line.NavMe
import io.github.suqi8.coui.kmp.icon.line.PictureInPicture
import io.github.suqi8.coui.kmp.icon.line.Poll
import io.github.suqi8.coui.kmp.icon.line.Repost
import io.github.suqi8.coui.kmp.icon.line.Star
import io.github.suqi8.coui.kmp.icon.line.SuperTopic
import io.github.suqi8.coui.kmp.icon.line.ThumbUp
import io.github.suqi8.coui.kmp.icon.line.Topic
import io.github.suqi8.coui.kmp.icon.line.Tune
import io.github.suqi8.coui.kmp.icon.line.Unfollow
import io.github.suqi8.coui.kmp.icon.line.Update
import io.github.suqi8.coui.kmp.icon.line.VideoCamera
import io.github.suqi8.coui.kmp.icon.line.VolumeOff
import io.github.suqi8.coui.kmp.icon.line.VolumeOn
import io.github.suqi8.coui.kmp.icon.line.WatchLater
import io.github.suqi8.coui.kmp.icon.line.Weibo
import io.github.suqi8.coui.kmp.icon.line.WriteComment
import io.github.suqi8.coui.kmp.icon.solid.BookmarkFill
import io.github.suqi8.coui.kmp.icon.solid.CloudFill
import io.github.suqi8.coui.kmp.icon.solid.HeartFill
import io.github.suqi8.coui.kmp.icon.solid.Messages as SolidMessages
import io.github.suqi8.coui.kmp.icon.solid.NavHome as SolidNavHome
import io.github.suqi8.coui.kmp.icon.solid.NavMe as SolidNavMe
import io.github.suqi8.coui.kmp.icon.solid.StarFill

object CoboIcons {
    val Repost: ImageVector get() = COUIIcons.Line.Repost
    val Comment: ImageVector get() = COUIIcons.Line.Comment
    val Heart: ImageVector get() = COUIIcons.Line.Heart
    val HeartFill: ImageVector get() = COUIIcons.Solid.HeartFill
    val Star: ImageVector get() = COUIIcons.Line.Star
    val StarFill: ImageVector get() = COUIIcons.Solid.StarFill
    val Emoji: ImageVector get() = COUIIcons.Line.Emoji
    val At: ImageVector get() = COUIIcons.Line.At
    val Topic: ImageVector get() = COUIIcons.Line.Topic

    val FeedOutline: ImageVector get() = COUIIcons.Line.NavHome
    val FeedFilled: ImageVector get() = COUIIcons.Solid.SolidNavHome
    val MessagesOutline: ImageVector get() = COUIIcons.Line.Messages
    val MessagesFilled: ImageVector get() = COUIIcons.Solid.SolidMessages
    val ProfileOutline: ImageVector get() = COUIIcons.Line.NavMe
    val ProfileFilled: ImageVector get() = COUIIcons.Solid.SolidNavMe

    /** 提及评论：圆角矩形气泡内嵌居中 `@` 符号。 */
    val AtComment: ImageVector by lazy {
        outlineVector(
            name = "AtComment",
            1.8f to "M6.2,3.6 H17.8 C19.6,3.6 20.8,4.8 20.8,6.6 V14.4 C20.8,16.2 19.6,17.4 17.8,17.4 " +
                "H10.8 L6.9,20.35 C6.3,20.8 5.5,20.35 5.5,19.6 V17.4 " +
                "C4.1,17.2 3.2,16.1 3.2,14.4 V6.6 C3.2,4.8 4.4,3.6 6.2,3.6 Z",
            1.55f to "M10.25,10.5 A1.55,1.55 0 1,0 13.35,10.5 A1.55,1.55 0 1,0 10.25,10.5 Z",
            1.55f to "M13.35,9.0 V11.2 C13.35,12.0 13.9,12.45 14.65,12.45 " +
                "C15.5,12.45 16.15,11.7 16.15,10.5 A4.15,4.15 0 1,0 14.38,13.9",
        )
    }

    /** 发出的评论：右上角开口评论气泡 + 飞出箭头。 */
    val SentComment: ImageVector by lazy {
        outlineVector(
            name = "SentComment",
            1.8f to "M12.6,4.4 H6.2 C4.45,4.4 3.4,5.45 3.4,7.2 V14.4 " +
                "C3.4,16.0 4.2,17.0 5.6,17.2 V19.5 C5.6,20.25 6.4,20.7 7.0,20.25 " +
                "L11.0,17.2 H17.8 C19.55,17.2 20.6,16.15 20.6,14.4 V12.2",
            1.8f to "M13.6,10.6 L19.8,4.4",
            1.8f to "M15.2,4.4 H19.8 V9.0",
        )
    }

    /** 超话签到：圆角日历框内嵌勾选符号。 */
    val CheckIn: ImageVector by lazy {
        outlineVector(
            name = "CheckIn",
            1.8f to "M6.2,5.2 H17.8 C19.2,5.2 20.2,6.2 20.2,7.6 V17.8 C20.2,19.2 19.2,20.2 17.8,20.2 " +
                "H6.2 C4.8,20.2 3.8,19.2 3.8,17.8 V7.6 C3.8,6.2 4.8,5.2 6.2,5.2 Z",
            1.8f to "M8.2,3.2 V6.4",
            1.8f to "M15.8,3.2 V6.4",
            1.8f to "M3.8,9.6 H20.2",
            1.8f to "M8.5,14.7 L10.9,17.1 L15.7,12.3",
        )
    }

    val SuperTopic: ImageVector get() = COUIIcons.Line.SuperTopic
    val VideoCamera: ImageVector get() = COUIIcons.Line.VideoCamera
    val Poll: ImageVector get() = COUIIcons.Line.Poll
    val Check: ImageVector get() = COUIIcons.Line.Check
    val Globe: ImageVector get() = COUIIcons.Line.Globe
    val ArrowUp: ImageVector get() = COUIIcons.Line.ArrowUp
    val ArrowDown: ImageVector get() = COUIIcons.Line.ArrowDown
    val ChevronDown: ImageVector get() = COUIIcons.Line.ChevronDown
    val ThumbUp: ImageVector get() = COUIIcons.Line.ThumbUp
    val WriteComment: ImageVector get() = COUIIcons.Line.WriteComment
    val History: ImageVector get() = COUIIcons.Line.History
    val LocationOutline: ImageVector get() = COUIIcons.Line.Location
    val TuneOutline: ImageVector get() = COUIIcons.Line.Tune
    val UpdateOutline: ImageVector get() = COUIIcons.Line.Update
    val Image: ImageVector get() = COUIIcons.Line.Image
    val Weibo: ImageVector get() = COUIIcons.Line.Weibo
    val VolumeOn: ImageVector get() = COUIIcons.Line.VolumeOn
    val VolumeOff: ImageVector get() = COUIIcons.Line.VolumeOff
    val Follow: ImageVector get() = COUIIcons.Line.Follow
    val Unfollow: ImageVector get() = COUIIcons.Line.Unfollow
    val FloatingWindow: ImageVector get() = COUIIcons.Line.FloatingWindow
    val PictureInPicture: ImageVector get() = COUIIcons.Line.PictureInPicture
    val ExpandFullscreen: ImageVector get() = COUIIcons.Line.ExpandFullscreen
    val Block: ImageVector get() = COUIIcons.Line.Block
    val Bookmark: ImageVector get() = COUIIcons.Line.Bookmark
    val Cloud: ImageVector get() = COUIIcons.Line.Cloud
    val CloudFill: ImageVector get() = COUIIcons.Solid.CloudFill
    val BookmarkFill: ImageVector get() = COUIIcons.Solid.BookmarkFill
    val WatchLater: ImageVector get() = COUIIcons.Line.WatchLater

    /** 通知铃铛：底栏通知入口图标。 */
    val Bell: ImageVector by lazy {
        outlineVector(
            name = "CoboBell",
            1.8f to "M18.0,15.5 H6.0 C7.1,14.2 7.5,12.8 7.5,10.2 A4.5,4.5 0 1,1 16.5,10.2 C16.5,12.8 16.9,14.2 18.0,15.5 Z",
            1.8f to "M10.2,18.2 A2.0,2.0 0 0,0 13.8,18.2",
        )
    }

    /** 热搜火焰：底栏热搜榜入口图标。 */
    val HotFlame: ImageVector by lazy {
        outlineVector(
            name = "CoboHotFlame",
            1.8f to "M12.3,3.2 C12.7,6.2 15.8,7.4 16.9,10.6 C17.6,12.6 17.5,15.1 16.2,17.0 C15.1,18.7 13.6,19.8 11.8,19.8 C8.8,19.8 6.5,17.3 6.5,14.2 C6.5,11.6 8.2,9.7 9.4,8.2 C9.6,9.5 10.3,10.4 11.2,10.8 C10.6,8.2 11.1,5.3 12.3,3.2 Z",
        )
    }

    /** anywhere：四角星形快捷指令触发图标。 */
    val Anywhere: ImageVector by lazy {
        outlineVector(
            "CoboAnywhere",
            1.8f to "M12 3 L14.1 9.9 L21 12 L14.1 14.1 L12 21 L9.9 14.1 L3 12 L9.9 9.9 Z",
            1.6f to "M18.5 4.5 V7.5 M17 6 H20",
        )
    }

    private const val HudSpeakerBodyPath =
        "M10.4,5.4 C10.95,4.94 11.75,5.32 11.75,6.04 V17.96 C11.75,18.68 10.95,19.06 10.4,18.6 " +
            "L6.8,15.55 C6.55,15.34 6.24,15.22 5.91,15.22 H4.15 C3.38,15.22 2.75,14.59 2.75,13.82 " +
            "V10.18 C2.75,9.41 3.38,8.78 4.15,8.78 H5.91 C6.24,8.78 6.55,8.66 6.8,8.45 Z"
    private const val HudWave1Path = "M14.6,9.4 C15.7,10.7 15.7,13.3 14.6,14.6"
    private const val HudWave2Path = "M17.1,7.3 C19.0,9.7 19.0,14.3 17.1,16.7"
    private const val HudWave3Path = "M19.6,5.2 C22.3,8.7 22.3,15.3 19.6,18.8"

    /** 视频播放音量 HUD：静音（0%）。 */
    val VolumeHudMute: ImageVector by lazy {
        outlineVector(
            "VolumeHudMute",
            1.8f to HudSpeakerBodyPath,
            1.8f to "M15.1,9.7 L19.5,14.3 M19.5,9.7 L15.1,14.3",
        )
    }

    /** 视频播放音量 HUD：低音量（1 格声波）。 */
    val VolumeHudLow: ImageVector by lazy {
        outlineVector(
            "VolumeHudLow",
            1.8f to HudSpeakerBodyPath,
            1.8f to HudWave1Path,
        )
    }

    /** 视频播放音量 HUD：中音量（2 格声波）。 */
    val VolumeHudMedium: ImageVector by lazy {
        outlineVector(
            "VolumeHudMedium",
            1.8f to HudSpeakerBodyPath,
            1.8f to HudWave1Path,
            1.8f to HudWave2Path,
        )
    }

    /** 视频播放音量 HUD：高音量（3 格声波）。 */
    val VolumeHudHigh: ImageVector by lazy {
        outlineVector(
            "VolumeHudHigh",
            1.8f to HudSpeakerBodyPath,
            1.8f to HudWave1Path,
            1.8f to HudWave2Path,
            1.8f to HudWave3Path,
        )
    }

    /** 视频播放亮度 HUD：低亮度（短射线）。 */
    val BrightnessHudLow: ImageVector by lazy {
        outlineVector(
            "BrightnessHudLow",
            1.8f to circlePath(12f, 12f, 3.4f),
            1.8f to "M12,4.4 V5.8 M12,18.2 V19.6 M4.4,12 H5.8 M18.2,12 H19.6 " +
                "M6.6,6.6 L7.6,7.6 M16.4,16.4 L17.4,17.4 M17.4,6.6 L16.4,7.6 M7.6,16.4 L6.6,17.4",
        )
    }

    /** 视频播放亮度 HUD：中亮度（标准太阳）。 */
    val BrightnessHudMedium: ImageVector by lazy {
        outlineVector(
            "BrightnessHudMedium",
            1.8f to circlePath(12f, 12f, 3.8f),
            1.8f to "M12,3.4 V5.3 M12,18.7 V20.6 M3.4,12 H5.3 M18.7,12 H20.6 " +
                "M5.9,5.9 L7.3,7.3 M16.7,16.7 L18.1,18.1 M18.1,5.9 L16.7,7.3 M7.3,16.7 L5.9,18.1",
        )
    }

    /** 视频播放亮度 HUD：高亮度（长射线 + 柔光芯）。 */
    val BrightnessHudHigh: ImageVector by lazy {
        ImageVector.Builder(
            name = "BrightnessHudHigh",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = addPathNodes(circlePath(12f, 12f, 4.1f)),
                fill = SolidColor(Color.Black),
                fillAlpha = 0.22f,
            )
            val rays = "M12,2.8 V5.0 M12,19.0 V21.2 M2.8,12 H5.0 M19.0,12 H21.2 " +
                "M5.5,5.5 L7.05,7.05 M16.95,16.95 L18.5,18.5 M18.5,5.5 L16.95,7.05 M7.05,16.95 L5.5,18.5"
            listOf(circlePath(12f, 12f, 4.1f), rays).forEach { pathData ->
                addPath(
                    pathData = addPathNodes(pathData),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
    }

    fun volumeHudIcon(percent: Int): ImageVector = when (resolveVideoVolumeTier(percent)) {
        VideoVolumeTier.Mute -> VolumeHudMute
        VideoVolumeTier.Low -> VolumeHudLow
        VideoVolumeTier.Medium -> VolumeHudMedium
        VideoVolumeTier.High -> VolumeHudHigh
    }

    fun brightnessHudIcon(percent: Int): ImageVector = when (resolveVideoBrightnessTier(percent)) {
        VideoBrightnessTier.Low -> BrightnessHudLow
        VideoBrightnessTier.Medium -> BrightnessHudMedium
        VideoBrightnessTier.High -> BrightnessHudHigh
    }
}

/** 通知标签页与底栏「更多菜单」共用的分类图标映射。 */
fun notificationTabIcon(tab: NotificationTab): ImageVector = when (tab) {
    NotificationTab.AtWeibo -> CoboIcons.At
    NotificationTab.AtComment -> CoboIcons.AtComment
    NotificationTab.Comment -> CoboIcons.Comment
    NotificationTab.SentComment -> CoboIcons.SentComment
    NotificationTab.Like -> CoboIcons.ThumbUp
    NotificationTab.DirectMessage -> COUIIcons.Email
}

/** 底栏及底栏设置预览共用的图标映射。 */
fun bottomBarItemIcon(item: BottomBarItem, selected: Boolean = false): ImageVector = when (item) {
    BottomBarItem.Messages -> if (selected) CoboIcons.MessagesFilled else CoboIcons.MessagesOutline
    BottomBarItem.Feed -> if (selected) CoboIcons.FeedFilled else CoboIcons.FeedOutline
    BottomBarItem.Profile -> if (selected) CoboIcons.ProfileFilled else CoboIcons.ProfileOutline
    BottomBarItem.Publish -> COUIIcons.Add
    BottomBarItem.Refresh -> COUIIcons.Refresh
    BottomBarItem.Search -> COUIIcons.Search
    BottomBarItem.Notifications -> CoboIcons.Bell
    BottomBarItem.HotSearch -> CoboIcons.HotFlame
    BottomBarItem.Topic -> CoboIcons.SuperTopic
    BottomBarItem.Nearby -> CoboIcons.LocationOutline
    BottomBarItem.Favorites -> if (selected) CoboIcons.StarFill else CoboIcons.Star
    BottomBarItem.ReadLater -> CoboIcons.WatchLater
    BottomBarItem.History -> CoboIcons.History
    BottomBarItem.MyLikes -> if (selected) CoboIcons.HeartFill else CoboIcons.Heart
    BottomBarItem.Drafts -> COUIIcons.Notes
    BottomBarItem.MyStatuses -> CoboIcons.Weibo
    BottomBarItem.Accounts -> COUIIcons.Contacts
    BottomBarItem.Settings -> COUIIcons.Settings
    BottomBarItem.SettingsSearch -> CoboIcons.TuneOutline
    BottomBarItem.BottomBarOrderSettings -> COUIIcons.Edit
    BottomBarItem.AnywhereSettings -> CoboIcons.Anywhere
    BottomBarItem.ContentFilter -> COUIIcons.Filter
    BottomBarItem.About -> COUIIcons.Info
    BottomBarItem.Changelog -> CoboIcons.UpdateOutline
}

private fun circlePath(cx: Float, cy: Float, r: Float): String =
    "M${cx - r},$cy A$r,$r 0 1,0 ${cx + r},$cy A$r,$r 0 1,0 ${cx - r},$cy Z"

private fun outlineVector(name: String, vararg strokes: Pair<Float, String>): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        strokes.forEach { (strokeWidth, pathData) ->
            addPath(
                pathData = addPathNodes(pathData),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

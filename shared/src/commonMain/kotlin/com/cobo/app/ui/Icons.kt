package com.cobo.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.cobo.app.data.NotificationTab
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Email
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

    /** anywhere：四角星形快捷指令触发图标。 */
    val Anywhere: ImageVector by lazy {
        outlineVector(
            "CoboAnywhere",
            1.8f to "M12 3 L14.1 9.9 L21 12 L14.1 14.1 L12 21 L9.9 14.1 L3 12 L9.9 9.9 Z",
            1.6f to "M18.5 4.5 V7.5 M17 6 H20",
        )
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

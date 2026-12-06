package com.cobo.app.ui

import androidx.compose.ui.graphics.vector.ImageVector
import com.cobo.app.data.NotificationTab
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Email
import io.github.suqi8.coui.kmp.icon.extended.ReplyAll
import io.github.suqi8.coui.kmp.icon.extended.Send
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
import io.github.suqi8.coui.kmp.icon.line.Feed
import io.github.suqi8.coui.kmp.icon.line.FloatingWindow
import io.github.suqi8.coui.kmp.icon.line.Follow
import io.github.suqi8.coui.kmp.icon.line.Globe
import io.github.suqi8.coui.kmp.icon.line.Heart
import io.github.suqi8.coui.kmp.icon.line.History
import io.github.suqi8.coui.kmp.icon.line.Image
import io.github.suqi8.coui.kmp.icon.line.Location
import io.github.suqi8.coui.kmp.icon.line.Messages
import io.github.suqi8.coui.kmp.icon.line.PictureInPicture
import io.github.suqi8.coui.kmp.icon.line.Poll
import io.github.suqi8.coui.kmp.icon.line.Profile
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
import io.github.suqi8.coui.kmp.icon.solid.Feed as SolidFeed
import io.github.suqi8.coui.kmp.icon.solid.HeartFill
import io.github.suqi8.coui.kmp.icon.solid.Messages as SolidMessages
import io.github.suqi8.coui.kmp.icon.solid.Profile as SolidProfile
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

    val FeedOutline: ImageVector get() = COUIIcons.Line.Feed
    val FeedFilled: ImageVector get() = COUIIcons.Solid.SolidFeed
    val MessagesOutline: ImageVector get() = COUIIcons.Line.Messages
    val MessagesFilled: ImageVector get() = COUIIcons.Solid.SolidMessages
    val ProfileOutline: ImageVector get() = COUIIcons.Line.Profile
    val ProfileFilled: ImageVector get() = COUIIcons.Solid.SolidProfile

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
}

/** 通知标签页与底栏「更多菜单」共用的分类图标映射。 */
fun notificationTabIcon(tab: NotificationTab): ImageVector = when (tab) {
    NotificationTab.AtWeibo -> CoboIcons.At
    NotificationTab.AtComment -> COUIIcons.ReplyAll
    NotificationTab.Comment -> CoboIcons.Comment
    NotificationTab.SentComment -> COUIIcons.Send
    NotificationTab.Like -> CoboIcons.ThumbUp
    NotificationTab.DirectMessage -> COUIIcons.Email
}

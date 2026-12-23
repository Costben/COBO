package com.cobo.app.screen

import com.cobo.app.data.ProfileHeaderStyle
import com.cobo.app.data.User
import com.cobo.app.ui.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileDirectMessageTest {

    @Test
    fun visibilityRequiresNonBlankOtherUidAndSignedInUser() {
        assertTrue(
            shouldShowProfileDirectMessageAction(
                targetUid = "20002",
                sessionUid = "10001",
                guest = false,
            ),
        )
        assertFalse(
            shouldShowProfileDirectMessageAction(
                targetUid = "10001",
                sessionUid = "10001",
                guest = false,
            ),
        )
        assertFalse(
            shouldShowProfileDirectMessageAction(
                targetUid = "20002",
                sessionUid = "10001",
                guest = true,
            ),
        )
        assertFalse(
            shouldShowProfileDirectMessageAction(
                targetUid = "",
                sessionUid = "10001",
                guest = false,
            ),
        )
        assertFalse(
            shouldShowProfileDirectMessageAction(
                targetUid = "   ",
                sessionUid = "10001",
                guest = false,
            ),
        )
        assertFalse(
            shouldShowProfileDirectMessageAction(
                targetUid = null,
                sessionUid = "10001",
                guest = false,
            ),
        )
        assertFalse(
            shouldShowProfileDirectMessageAction(
                targetUid = " 10001 ",
                sessionUid = "10001",
                guest = false,
            ),
        )
    }

    @Test
    fun routePrefersRemarkThenUserNameThenEmptyFallback() {
        val user = User(id = "20002", name = "微博用户", avatar = "")
        assertEquals(
            Route.Chat(uid = "20002", name = "备注名"),
            resolveProfileDirectMessageRoute(targetUid = "20002", user = user, remark = "  备注名  "),
        )
        assertEquals(
            Route.Chat(uid = "20002", name = "微博用户"),
            resolveProfileDirectMessageRoute(targetUid = "20002", user = user, remark = "   "),
        )
        assertEquals(
            Route.Chat(uid = "20002", name = ""),
            resolveProfileDirectMessageRoute(targetUid = "20002", user = null, remark = null),
        )
        assertNull(
            resolveProfileDirectMessageRoute(targetUid = "   ", user = user, remark = null),
        )
    }

    @Test
    fun placementFollowsSchemeA1AcrossAllHeaderStyles() {
        ProfileHeaderStyle.entries.forEach { style ->
            assertEquals(
                ProfileDirectMessagePlacement.None,
                resolveProfileDirectMessagePlacement(headerStyle = style, canDirectMessage = false),
            )
        }
        assertEquals(
            ProfileDirectMessagePlacement.MoreMenu,
            resolveProfileDirectMessagePlacement(
                headerStyle = ProfileHeaderStyle.RightSingleRow,
                canDirectMessage = true,
            ),
        )
        assertEquals(
            ProfileDirectMessagePlacement.HeaderBesideFollow,
            resolveProfileDirectMessagePlacement(
                headerStyle = ProfileHeaderStyle.RightStacked,
                canDirectMessage = true,
            ),
        )
        assertEquals(
            ProfileDirectMessagePlacement.HeaderBesideFollow,
            resolveProfileDirectMessagePlacement(
                headerStyle = ProfileHeaderStyle.CoverAction,
                canDirectMessage = true,
            ),
        )
        assertEquals(
            ProfileDirectMessagePlacement.HeaderBesideFollow,
            resolveProfileDirectMessagePlacement(
                headerStyle = ProfileHeaderStyle.Centered,
                canDirectMessage = true,
            ),
        )
    }
}

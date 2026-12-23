package com.cobo.app.screen

import com.cobo.app.data.Account
import com.cobo.app.data.LOGIN_TYPE_CLIENT
import com.cobo.app.data.LOGIN_TYPE_WEB
import com.cobo.app.data.Session
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountsScreenTest {

    @Test
    fun matchesCurrentAccountByUidEvenAfterCookieRotation() {
        val active = Account(
            uid = "1001",
            name = "当前账号",
            avatar = "",
            cookie = "SUB=stale_cookie",
            gsid = "gsid_1001",
        )
        val other = Account(
            uid = "1002",
            name = "备用账号",
            avatar = "",
            cookie = "SUB=other_cookie",
        )

        assertTrue(isCurrentAccount(active, currentUid = "1001", currentCookie = "SUB=rotated_cookie", guest = false))
        assertFalse(isCurrentAccount(other, currentUid = "1001", currentCookie = "SUB=rotated_cookie", guest = false))
        assertFalse(isCurrentAccount(active, currentUid = "1001", currentCookie = "SUB=stale_cookie", guest = true))
    }

    @Test
    fun fallsBackToCookieOnlyWhenUidUnavailable() {
        val account = Account(
            uid = "1001",
            name = "当前账号",
            avatar = "",
            cookie = "SUB=matched_cookie",
        )

        assertTrue(isCurrentAccount(account, currentUid = null, currentCookie = "SUB=matched_cookie", guest = false))
        assertFalse(isCurrentAccount(account, currentUid = "", currentCookie = "SUB=other_cookie", guest = false))
    }

    @Test
    fun detectsWebLoginAccountsByGsidAndActiveSession() {
        val clientAccount = Account(
            uid = "1001",
            name = "客户端账号",
            avatar = "",
            cookie = "SUB=client_cookie",
            gsid = "gsid_1001",
        )
        val webAccount = Account(
            uid = "1002",
            name = "网页账号",
            avatar = "",
            cookie = "SUB=web_cookie",
        )
        val missingUidAccount = Account(
            uid = "",
            name = "异常账号",
            avatar = "",
            cookie = "SUB=client_cookie",
            gsid = "gsid_missing_uid",
        )

        assertFalse(isWebLoginAccount(clientAccount))
        assertTrue(isWebLoginAccount(webAccount))
        assertTrue(isWebLoginAccount(missingUidAccount))

        val activeClientSession = Session(
            cookie = "SUB=client_cookie",
            uid = "1001",
            savedAt = 0L,
            gsid = "gsid_1001",
            loginType = LOGIN_TYPE_CLIENT,
        )
        val activeWebSession = Session(
            cookie = "SUB=web_cookie",
            uid = "1001",
            savedAt = 0L,
            gsid = "stale_gsid",
            loginType = LOGIN_TYPE_WEB,
        )
        val legacySession = Session(
            cookie = "SUB=legacy_cookie",
            uid = "1001",
            savedAt = 0L,
            gsid = "legacy_gsid",
            loginType = 0,
        )

        assertFalse(isWebLoginAccount(clientAccount, activeClientSession, isCurrent = true))
        assertTrue(isWebLoginAccount(clientAccount, activeWebSession, isCurrent = true))
        assertTrue(isWebLoginAccount(clientAccount, legacySession, isCurrent = true))
        assertTrue(isWebLoginAccount(webAccount, activeClientSession, isCurrent = false))
    }
}

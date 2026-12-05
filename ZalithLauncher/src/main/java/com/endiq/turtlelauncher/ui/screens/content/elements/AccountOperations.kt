/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.ui.screens.content.elements

import com.endiq.turtlelauncher.game.account.Account
import com.endiq.turtlelauncher.game.account.auth_server.data.AuthServer
import com.endiq.turtlelauncher.game.account.auth_server.models.AuthResult

/** 账号登录菜单操作状态 */
sealed interface LoginMenuOperation {
    data object None : LoginMenuOperation

    /** 呼出登陆账号菜单，将所有登录方式放到一个对话框中展示 */
    data object Login : LoginMenuOperation
}

/**
 * 微软登录的操作状态
 */
sealed interface MicrosoftLoginOperation {
    data object None : MicrosoftLoginOperation

    /** 微软账号相关提示Dialog流程 */
    data object Tip : MicrosoftLoginOperation

    /** 选择微软登录验证方式的Dialog流程 */
    data object SelectBrowser : MicrosoftLoginOperation
}

/**
 * 离线登陆的操作状态
 */
sealed interface LocalLoginOperation {
    data object None : LocalLoginOperation

    /** 编辑用户名流程 */
    data object Edit : LocalLoginOperation

    /** 创建账号流程 */
    data class Create(val userName: String, val userUUID: String?) : LocalLoginOperation

    /** 警告非法用户名流程 */
    data class Alert(val userName: String, val userUUID: String?) : LocalLoginOperation
}

/**
 * 添加认证服务器时的状态
 */
sealed interface ServerOperation {
    data object None : ServerOperation
    /** 添加认证服务器对话框 */
    data object AddNew : ServerOperation
    /** 删除认证服务器对话框 */
    data class Delete(val server: AuthServer) : ServerOperation
    data class OnThrowable(val throwable: Throwable) : ServerOperation
}

/**
 * 账号操作的状态
 */
sealed interface AccountOperation {
    data object None : AccountOperation
    data class Delete(val account: Account) : AccountOperation
    data class OnFailed(val th: Throwable) : AccountOperation

    /** 账号凭据已被服务端拒绝，需要重新登录 */
    data class OnRelogin(
        val account: Account,
        val logging: Boolean = false,
        val error: Throwable? = null
    ) : AccountOperation
}

/**
 * 更换账号皮肤的状态
 */
sealed interface AccountSkinOperation {
    data object None : AccountSkinOperation

    /** 修改皮肤主对话框 */
    data class ChangeSkin(val account: Account) : AccountSkinOperation
}

/**
 * 认证服务器登陆时的状态
 */
sealed interface OtherLoginOperation {
    data object None : OtherLoginOperation

    /** 账号登陆（输入账号密码Dialog）流程 */
    data class OnLogin(val server: AuthServer) : OtherLoginOperation

    /** 登陆失败流程 */
    data class OnFailed(val th: Throwable) : OtherLoginOperation

    /** 账号存在多角色的情况，多角色处理流程 */
    data class SelectRole(
        val profiles: List<AuthResult.AvailableProfiles>,
        val selected: (AuthResult.AvailableProfiles) -> Unit
    ) : OtherLoginOperation
}

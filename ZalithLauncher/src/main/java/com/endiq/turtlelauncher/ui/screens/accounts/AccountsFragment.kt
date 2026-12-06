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

package com.endiq.turtlelauncher.ui.screens.accounts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentAccountsBinding
import com.endiq.turtlelauncher.game.account.Account
import com.endiq.turtlelauncher.game.account.AccountsManager
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.endiq.turtlelauncher.ui.screens.content.FirstLoginMenu
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.imageview.ShapeableImageView
import kotlinx.coroutines.launch

/**
 * Accounts screen.
 *
 * XML/View replacement for the Compose `AccountManageScreen`. Selecting a row makes it the
 * active account; the overflow menu offers delete.
 */
        private val DIFF = object : DiffUtil.ItemCallback<Account>() {
            override fun areItemsTheSame(oldItem: Account, newItem: Account) =
                oldItem.uniqueUUID == newItem.uniqueUUID

            override fun areContentsTheSame(oldItem: Account, newItem: Account) =
                oldItem == newItem
        }

class AccountsFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentAccountsBinding
    private val adapter by lazy { AccountAdapter() }

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentAccountsBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        binding.accountsList.adapter = adapter
        binding.accountsList.itemAnimator = null

        binding.fabAddAccount.setOnClickListener {
            showAddAccountDialog()
        }
        binding.accountsEmpty.setOnActionClickListener {
            showAddAccountDialog()
        }

        observeAccounts()
    }

    private fun observeAccounts() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    AccountsManager.accountsFlow.collect { accounts ->
                        adapter.submitList(accounts)
                        val empty = accounts.isEmpty()
                        binding.accountsEmpty.isVisible = empty
                        binding.accountsList.isVisible = !empty
                    }
                }
                launch {
                    AccountsManager.currentAccountFlow.collect { current ->
                        adapter.setSelected(current?.uniqueUUID)
                    }
                }
            }
        }
    }

    /**
     * Account creation entry point.
     *
     * The original login flow (Microsoft OAuth / authlib-injector / offline) lives in
     * `com.endiq.turtlelauncher.ui.screens.content.elements.*LoginOperation`. Those helpers
     * emit an [com.endiq.turtlelauncher.viewmodel.EventViewModel.Event] which the activity
     * handles. This dialog mirrors the Compose `FirstLoginMenu` choice.
     */
    private fun showAddAccountDialog() {
        val options = arrayOf("Microsoft", "Offline")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.xml_accounts_action_add)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openLoginMenu(FirstLoginMenu.MICROSOFT)
                    1 -> openLoginMenu(FirstLoginMenu.NORMAL)
                }
            }
            .setNegativeButton(R.string.generic_cancel, null)
            .show()
    }

    private fun openLoginMenu(menu: FirstLoginMenu) {
        // Reuses the navigation key the Compose screen used, so the login operations are
        // unchanged; the host activity routes it to the matching Fragment.
        findNavController().navigate(
            com.endiq.turtlelauncher.R.id.nav_accounts,
            bundleOf("loginMenu" to menu.name)
        )
    }

    private inner class AccountAdapter :
        ListAdapter<Account, AccountAdapter.VH>(DIFF) {

        private var selectedUuid: String? = null

        fun setSelected(uuid: String?) {
            val previous = selectedUuid
            selectedUuid = uuid
            currentList.indexOfFirst { it.uniqueUUID == previous }.takeIf { it >= 0 }
                ?.let(::notifyItemChanged)
            currentList.indexOfFirst { it.uniqueUUID == uuid }.takeIf { it >= 0 }
                ?.let(::notifyItemChanged)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_account, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

        inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val avatar: ShapeableImageView = itemView.findViewById(R.id.account_item_avatar)
            private val name: TextView = itemView.findViewById(R.id.account_item_name)
            private val type: TextView = itemView.findViewById(R.id.account_item_type)
            private val selected: ImageView = itemView.findViewById(R.id.account_item_selected)
            private val more: MaterialButton = itemView.findViewById(R.id.account_item_more)
            private val card: View = itemView.findViewById(R.id.account_item_card)

            fun bind(account: Account) {
                name.text = account.username
                type.text = account.accountType ?: getString(R.string.xml_version_tag_unknown)
                selected.isVisible = account.uniqueUUID == selectedUuid

                // Skin head if downloaded, otherwise the placeholder icon.
                if (account.hasSkinFile) {
                    avatar.setImageBitmap(android.graphics.BitmapFactory.decodeFile(
                        account.getSkinFile().absolutePath
                    ))
                } else {
                    avatar.setImageResource(R.drawable.ic_person_filled)
                }

                card.setOnClickListener { AccountsManager.setCurrentAccount(account) }
                more.setOnClickListener { showItemMenu(account) }
            }

            private fun showItemMenu(account: Account) {
                MaterialAlertDialogBuilder(itemView.context)
                    .setTitle(account.username)
                    .setItems(arrayOf(getString(R.string.generic_delete))) { _, _ ->
                        AccountsManager.deleteAccount(account)
                    }
                    .show()
            }
        }

    }
}

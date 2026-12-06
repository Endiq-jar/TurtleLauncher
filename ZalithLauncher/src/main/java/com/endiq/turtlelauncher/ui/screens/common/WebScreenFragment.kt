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

package com.endiq.turtlelauncher.ui.screens.common

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.isVisible
import com.endiq.turtlelauncher.databinding.DialogWebBinding
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment

/**
 * In-app web view screen.
 *
 * XML/View replacement for the Compose `WebViewScreen`. Opened with a `url` argument,
 * e.g. `findNavController().navigate(R.id.nav_web, bundleOf("url" to url))`.
 */
class WebScreenFragment : BaseScreenFragment() {

    private lateinit var binding: DialogWebBinding

    private val url: String
        get() = arguments?.getString(ARG_URL).orEmpty()

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        DialogWebBinding.inflate(inflater, container, false).also { binding = it }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onViewReady(savedInstanceState: Bundle?) {
        // Captured outside `apply` so WebView.getUrl() (String?) cannot shadow it.
        val targetUrl = url
        binding.webView.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    binding.webProgress.isVisible = false
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    binding.webProgress.progress = newProgress
                    binding.webProgress.isVisible = newProgress < 100
                }
            }
            if (targetUrl.isNotEmpty()) loadUrl(targetUrl)
        }
    }

    override fun onViewDestroyed() {
        binding.webView.stopLoading()
        binding.webView.destroy()
    }

    companion object {
        const val ARG_URL = "url"
    }
}

package com.nourgad.sahtein.shared

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** Called from Swift as MainViewControllerKt.MainViewController(deepLinkHost:),
 *  with the deep-link host (calories/workout/plan) or null. Kept in its own
 *  file so the Swift-visible facade class name stays MainViewControllerKt. */
fun MainViewController(deepLinkHost: String?): UIViewController =
    ComposeUIViewController(configure = { enforceStrictPlistSanityCheck = false }) { SahteinApp(tabForDeepLink(deepLinkHost)) }

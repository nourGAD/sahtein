package com.nourgad.sahtein.shared

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import platform.AuthenticationServices.*
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.NSError
import platform.UIKit.UIApplication
import platform.UIKit.UIWindow
import platform.darwin.NSObject

private fun keyWindow(): UIWindow? = UIApplication.sharedApplication.keyWindow

private class AppleDelegate(val onResult: (String?, String?) -> Unit) : NSObject(),
    ASAuthorizationControllerDelegateProtocol, ASAuthorizationControllerPresentationContextProvidingProtocol {

    @OptIn(BetaInteropApi::class)
    @ObjCSignatureOverride
    override fun authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization: ASAuthorization) {
        val cred = didCompleteWithAuthorization.credential as? ASAuthorizationAppleIDCredential
        val token = cred?.identityToken?.let { NSString.create(data = it, encoding = NSUTF8StringEncoding)?.toString() }
        val n = cred?.fullName
        val name = listOfNotNull(n?.givenName, n?.familyName).joinToString(" ").ifBlank { null }
        onResult(token, name)
    }

    @ObjCSignatureOverride
    override fun authorizationController(controller: ASAuthorizationController, didCompleteWithError: NSError) = onResult(null, null)

    override fun presentationAnchorForAuthorizationController(controller: ASAuthorizationController): ASPresentationAnchor = keyWindow()!!
}

actual object AppleSignIn {
    private var delegate: AppleDelegate? = null // kept alive while the sheet is open
    actual val available = true

    actual fun start(onResult: (idToken: String?, name: String?) -> Unit) {
        val request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = listOf(ASAuthorizationScopeFullName, ASAuthorizationScopeEmail)
        val d = AppleDelegate { t, n -> delegate = null; onResult(t, n) }
        delegate = d
        val controller = ASAuthorizationController(listOf(request))
        controller.delegate = d
        controller.presentationContextProvider = d
        controller.performRequests()
    }
}

private class WebAnchor : NSObject(), ASWebAuthenticationPresentationContextProvidingProtocol {
    override fun presentationAnchorForWebAuthenticationSession(session: ASWebAuthenticationSession): ASPresentationAnchor = keyWindow()!!
}

private var webSession: ASWebAuthenticationSession? = null
private val webAnchor = WebAnchor()

actual fun webAuth(url: String, callbackScheme: String, onResult: (String?) -> Unit) {
    val u = NSURL.URLWithString(url) ?: return onResult(null)
    val session = ASWebAuthenticationSession(uRL = u, callbackURLScheme = callbackScheme) { callback, _ ->
        webSession = null
        onResult(callback?.absoluteString)
    }
    session.presentationContextProvider = webAnchor
    session.prefersEphemeralWebBrowserSession = false
    webSession = session
    session.start()
}

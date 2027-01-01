package com.nourgad.sahtein.shared

import androidx.compose.ui.graphics.toComposeImageBitmap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSDateComponents
import platform.Foundation.NSMutableData
import platform.Foundation.NSValue
import platform.Foundation.setValue
import platform.UIKit.valueWithCGRect
import platform.Foundation.base64EncodedStringWithOptions
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfURL
import platform.Foundation.writeToURL
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.UniformTypeIdentifiers.UTTypePlainText
import platform.UIKit.*
import platform.AVFoundation.*
import platform.StoreKit.SKStoreReviewController
import platform.darwin.dispatch_get_global_queue
import platform.Foundation.NSSelectorFromString
import platform.UserNotifications.*
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private fun topController(): UIViewController? {
    var vc = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (vc?.presentedViewController != null) vc = vc.presentedViewController
    return vc
}

@OptIn(ExperimentalForeignApi::class)
private fun UIImage.toJpegBase64(maxSide: Double = 1024.0): String? {
    val (w, h) = size.useContents { width to height }
    if (w <= 0 || h <= 0) return null
    val scale = minOf(1.0, maxSide / maxOf(w, h))
    val nw = w * scale; val nh = h * scale
    UIGraphicsBeginImageContextWithOptions(CGSizeMake(nw, nh), true, 1.0)
    drawInRect(CGRectMake(0.0, 0.0, nw, nh)) // also applies the photo's rotation
    val resized = UIGraphicsGetImageFromCurrentImageContext()
    UIGraphicsEndImageContext()
    val data = UIImageJPEGRepresentation(resized ?: this, 0.8) ?: return null
    return data.base64EncodedStringWithOptions(0u)
}

private class PickerDelegate(val onPhoto: (String?) -> Unit) : NSObject(),
    UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        picker.dismissViewControllerAnimated(true, null)
        onPhoto(image?.toJpegBase64())
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, null)
        onPhoto(null)
    }
}

@Composable
actual fun rememberPhotoPicker(onPhoto: (String?) -> Unit): PhotoPicker {
    val callback = rememberUpdatedState(onPhoto)
    return remember {
        object : PhotoPicker {
            private val delegate = PickerDelegate { callback.value(it) }
            override val cameraAvailable =
                UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)

            override fun pick(camera: Boolean) {
                val picker = UIImagePickerController()
                picker.sourceType = if (camera && cameraAvailable) UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
                else UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary
                picker.delegate = delegate
                topController()?.presentViewController(picker, true, null)
            }
        }
    }
}

actual object Reminders {
    private const val PREFIX = "sahtein."

    actual fun schedule(items: List<Reminder>, onResult: (granted: Boolean) -> Unit) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge) { granted, _ ->
            if (granted) {
                cancelAll()
                items.forEach { r ->
                    val content = UNMutableNotificationContent().apply {
                        setTitle(r.title); setBody(r.body); setSound(UNNotificationSound.defaultSound)
                    }
                    val time = NSDateComponents().apply {
                        hour = r.hour.toLong(); minute = r.minute.toLong()
                        r.epochDay?.let { d ->
                            val date = kotlinx.datetime.LocalDate.fromEpochDays(d.toInt())
                            year = date.year.toLong(); month = date.monthNumber.toLong(); day = date.dayOfMonth.toLong()
                        }
                    }
                    val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(time, repeats = r.epochDay == null)
                    center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(PREFIX + r.id, content, trigger), null)
                }
            }
            dispatch_async(dispatch_get_main_queue()) { onResult(granted) }
        }
    }

    actual fun cancelAll() {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.getPendingNotificationRequestsWithCompletionHandler { list ->
            val ids = list.orEmpty().mapNotNull { (it as? UNNotificationRequest)?.identifier }.filter { it.startsWith(PREFIX) }
            center.removePendingNotificationRequestsWithIdentifiers(ids)
        }
    }
}

private fun presentShare(items: List<Any>) {
    val top = topController() ?: return
    val vc = UIActivityViewController(activityItems = items, applicationActivities = null)
    vc.popoverPresentationController?.sourceView = top.view
    top.presentViewController(vc, true, null)
}

actual fun shareText(text: String) = presentShare(listOf(text))

@OptIn(ExperimentalForeignApi::class)
actual fun shareFile(fileName: String, content: String) {
    val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + fileName)
    val ok = (content as NSString).writeToURL(url, true, NSUTF8StringEncoding, null)
    presentShare(listOf(if (ok) url else content))
}

private class DocDelegate(val onText: (String?) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    @OptIn(ExperimentalForeignApi::class)
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
        val access = url?.startAccessingSecurityScopedResource() ?: false
        val text = url?.let { NSString.stringWithContentsOfURL(it, NSUTF8StringEncoding, null) }
        if (access) url?.stopAccessingSecurityScopedResource()
        onText(text)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = onText(null)
}

@Composable
actual fun rememberFilePicker(onText: (String?) -> Unit): FilePicker {
    val callback = rememberUpdatedState(onText)
    return remember {
        object : FilePicker {
            private val delegate = DocDelegate { callback.value(it) }
            override fun pick() {
                val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON, UTTypePlainText), asCopy = true)
                picker.delegate = delegate
                topController()?.presentViewController(picker, true, null)
            }
        }
    }
}

private class ScanDelegate(val onCode: (String?) -> Unit) : NSObject(),
    AVCaptureMetadataOutputObjectsDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
    var session: AVCaptureSession? = null
    var screen: UIViewController? = null
    private var done = false

    fun reset() { done = false }

    override fun captureOutput(output: AVCaptureOutput, didOutputMetadataObjects: List<*>, fromConnection: AVCaptureConnection) {
        val code = (didOutputMetadataObjects.firstOrNull() as? AVMetadataMachineReadableCodeObject)?.stringValue ?: return
        finish(code, dismiss = true)
    }

    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) = finish(null, dismiss = false)

    fun finish(code: String?, dismiss: Boolean) {
        if (done) return
        done = true
        session?.let { s -> dispatch_async(dispatch_get_global_queue(0, 0u)) { s.stopRunning() } }
        if (dismiss) screen?.dismissViewControllerAnimated(true, null)
        onCode(code)
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberBarcodeScanner(onCode: (String?) -> Unit): BarcodeScanner {
    val callback = rememberUpdatedState(onCode)
    return remember {
        object : BarcodeScanner {
            private val delegate = ScanDelegate { callback.value(it) }
            override val available = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) != null

            override fun scan() {
                AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                    dispatch_async(dispatch_get_main_queue()) { if (granted) present() else callback.value(null) }
                }
            }

            private fun present() {
                val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return callback.value(null)
                val input = AVCaptureDeviceInput.deviceInputWithDevice(device, null) as? AVCaptureDeviceInput ?: return callback.value(null)
                val session = AVCaptureSession()
                if (!session.canAddInput(input)) return callback.value(null)
                session.addInput(input)
                val output = AVCaptureMetadataOutput()
                if (!session.canAddOutput(output)) return callback.value(null)
                session.addOutput(output)
                output.setMetadataObjectsDelegate(delegate, dispatch_get_main_queue())
                val wanted = listOf(AVMetadataObjectTypeEAN13Code, AVMetadataObjectTypeEAN8Code, AVMetadataObjectTypeUPCECode, AVMetadataObjectTypeCode128Code)
                output.metadataObjectTypes = wanted.filter { output.availableMetadataObjectTypes.contains(it) }

                val vc = UIViewController()
                vc.view.backgroundColor = UIColor.blackColor
                val preview = AVCaptureVideoPreviewLayer(session = session)
                preview.videoGravity = AVLayerVideoGravityResizeAspectFill
                preview.frame = UIScreen.mainScreen.bounds
                vc.view.layer.addSublayer(preview)
                val hint = UILabel()
                hint.text = "Point at the barcode  •  وجّه الكاميرا على الباركود"
                hint.textColor = UIColor.whiteColor
                hint.textAlignment = NSTextAlignmentCenter
                hint.numberOfLines = 2
                UIScreen.mainScreen.bounds.useContents { hint.setFrame(CGRectMake(16.0, 60.0, size.width - 32.0, 60.0)) }
                vc.view.addSubview(hint)

                delegate.reset(); delegate.session = session; delegate.screen = vc
                topController()?.presentViewController(vc, true, null)
                vc.presentationController?.delegate = delegate
                dispatch_async(dispatch_get_global_queue(0, 0u)) { session.startRunning() }
            }
        }
    }
}

actual fun requestStoreReview() {
    val scene = UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene ?: return
    SKStoreReviewController.requestReviewInScene(scene)
}

actual fun appVersion(): String =
    (platform.Foundation.NSBundle.mainBundle.infoDictionary?.get("CFBundleShortVersionString") as? String).orEmpty()

@OptIn(ExperimentalForeignApi::class)
actual fun sharePdf(fileName: String, html: String) {
    val formatter = UIMarkupTextPrintFormatter(markupText = html)
    val renderer = UIPrintPageRenderer()
    renderer.addPrintFormatter(formatter, startingAtPageAtIndex = 0)
    val page = CGRectMake(0.0, 0.0, 595.2, 841.8) // A4 in points
    val printable = CGRectMake(36.0, 36.0, 523.2, 769.8)
    renderer.setValue(NSValue.valueWithCGRect(page), forKey = "paperRect")
    renderer.setValue(NSValue.valueWithCGRect(printable), forKey = "printableRect")
    val data = NSMutableData()
    UIGraphicsBeginPDFContextToData(data, page, null)
    val pages = renderer.numberOfPages()
    for (i in 0 until pages) {
        UIGraphicsBeginPDFPage()
        renderer.drawPageAtIndex(i, inRect = UIGraphicsGetPDFContextBounds())
    }
    UIGraphicsEndPDFContext()
    val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + fileName)
    data.writeToURL(url, true)
    presentShare(listOf(url))
}

@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
actual fun decodeBase64Image(base64: String): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    val bytes = kotlin.io.encoding.Base64.Default.decode(base64)
    org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
}.getOrNull()

actual fun deviceCheckToken(onToken: (String?) -> Unit) {
    val d = platform.DeviceCheck.DCDevice.currentDevice
    if (!d.supported) { onToken(null); return }
    d.generateTokenWithCompletionHandler { data, _ ->
        val b64 = data?.base64EncodedStringWithOptions(0u)
        platform.darwin.dispatch_async(platform.darwin.dispatch_get_main_queue()) { onToken(b64) }
    }
}

package com.nourgad.sahtein.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSDateComponents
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

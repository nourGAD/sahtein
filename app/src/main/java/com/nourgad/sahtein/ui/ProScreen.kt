package com.nourgad.sahtein.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.billingclient.api.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private const val PRO = "sahtein_pro_monthly"

@Composable
fun ProScreen(vm: AppVM, padding: PaddingValues) {
    val l = LocalLang.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val logs by vm.allLogs.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    var active by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var client by remember { mutableStateOf<BillingClient?>(null) }
    var product by remember { mutableStateOf<ProductDetails?>(null) }
    var message by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(true) }
    val offer = product?.subscriptionOfferDetails?.firstOrNull()
    fun verify(purchases: List<Purchase>) {
        scope.launch {
            checking = true
            active = false
            for (p in purchases.filter { PRO in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }) {
                if (vm.ai.verifySubscription(p.purchaseToken)) { active = true; break }
            }
            checking = false
            message = if (active) l.pick("Membership verified.", "العضوية متأكدة ✅") else l.pick("No verified active membership. If a payment is pending, restore later.", "مفيش عضوية شغالة. لو الدفع لسه معلّق، جرّب ترجّعها بعدين.")
        }
    }
    fun restore(b: BillingClient) {
        checking = true
        b.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) verify(purchases)
            else { checking = false; message = l.pick("Could not restore purchases.", "ماقدرناش نرجّع المشتريات.") }
        }
    }
    LaunchedEffect(Unit) {
        enabled = vm.ai.billingEnabled()
        checking = false
        if (enabled) {
            val b = BillingClient.newBuilder(context).setListener { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) verify(purchases.orEmpty())
                else { checking = false; message = l.pick("Purchase not completed.", "الشراء ماكملش.") }
            }.enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).build()
            client = b
            b.startConnection(object : BillingClientStateListener {
                override fun onBillingServiceDisconnected() { connected = false }
                override fun onBillingSetupFinished(result: BillingResult) {
                    connected = result.responseCode == BillingClient.BillingResponseCode.OK
                    if (!connected) return
                    val p = QueryProductDetailsParams.Product.newBuilder().setProductId(PRO).setProductType(BillingClient.ProductType.SUBS).build()
                    b.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(p)).build()) { r, details ->
                        if (r.responseCode == BillingClient.BillingResponseCode.OK) product = details.productDetailsList.firstOrNull { it.productId == PRO }
                    }
                    restore(b)
                }
            })
        }
    }
    DisposableEffect(Unit) { onDispose { client?.endConnection() } }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null && active) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { w ->
                    w.appendLine("date,food_entries,workouts,workout_minutes")
                    ((vm.today() - 89)..vm.today()).forEach { day ->
                        val date = java.time.LocalDate.ofEpochDay(day)
                        val workout = sessions.filter { it.epochDay == day }
                        w.appendLine("$date,${logs.count { it.epochDay == day }},${workout.size},${workout.sumOf { it.minutes }}")
                    }
                } ?: error("no output")
            }.isSuccess }
            message = if (ok) l.pick("Report exported.", "التقرير اتصدّر.") else l.pick("Export failed.", "التصدير مانجحش.")
        }
    }
    Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BentoHeader("Sahtein Pro", l.pick("Optional membership", "عضوية اختيارية"))
        AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
            Text("Sahtein Pro", style = MaterialTheme.typography.titleLarge)
            Text(l.pick("Optional membership: 90-day activity CSV exports. All existing free features remain free.", "عضوية اختيارية: تصدير تقرير نشاط ٩٠ يوم. وكل المميزات المجانية هتفضل مجانية."))
        }
        if (!enabled && !checking) Text(l.pick("Subscriptions are not open yet. No payment is taken.", "الاشتراكات لسه مش متاحة، ومفيش أي فلوس هتتسحب."))
        if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (active) Button(onClick = { export.launch("sahtein-activity.csv") }) { Text(l.pick("Export activity report", "صدّر تقرير النشاط")) }
        if (enabled && connected) {
            val price = offer?.pricingPhases?.pricingPhaseList?.joinToString(" · ") { "${it.formattedPrice} / ${it.billingPeriod}" }
            if (price != null) Text(price)
            Button(enabled = !active && !checking && product != null && offer != null && context is Activity, onClick = {
                val b = client ?: return@Button
                val details = product ?: return@Button
                val token = offer?.offerToken ?: return@Button
                val activity = context as? Activity ?: return@Button
                val account = MessageDigest.getInstance("SHA-256").digest(vm.ai.installId.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
                val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).setOfferToken(token).build()
                val result = b.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params)).setObfuscatedAccountId(account).build())
                if (result.responseCode != BillingClient.BillingResponseCode.OK) message = l.pick("Purchase unavailable.", "الشراء مش متاح دلوقتي.")
            }) { Text(l.pick("Subscribe with Google Play", "اشترك عبر جوجل بلاي")) }
            OutlinedButton(enabled = !checking, onClick = { client?.let { restore(it) } }) { Text(l.pick("Restore purchases", "رجّع مشترياتك")) }
        }
        TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/account/subscriptions"))) } }) {
            Text(l.pick("Manage subscriptions in Google Play", "إدارة الاشتراك من جوجل بلاي"))
        }
        Text(message)
    }
}

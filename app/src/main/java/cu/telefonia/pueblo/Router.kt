package cu.telefonia.pueblo

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.HttpAuthHandler
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONObject
import java.net.URL

class RouterData(val ip: String, val user: String, val pass: String)

// Usuario y contraseña del router: se guardan cifrados con la clave segura de Android
object RouterStore {
    fun load(context: Context): RouterData? =
        Vault(context).load("router")?.takeIf { it.size == 3 }?.let { RouterData(it[0], it[1], it[2]) }

    fun save(context: Context, data: RouterData) = Vault(context).save("router", listOf(data.ip, data.user, data.pass))

    fun forget(context: Context) = Vault(context).remove("router")
}

// Solo direcciones de una red local: la pantalla del router nunca abre sitios de internet
fun isLocalAddress(host: String): Boolean {
    val parts = host.split(".").mapNotNull { it.toIntOrNull() }
    if (parts.size != 4 || host.split(".").size != 4 || parts.any { it !in 0..255 }) return false
    return parts[0] == 10 || (parts[0] == 172 && parts[1] in 16..31) ||
        (parts[0] == 192 && parts[1] == 168) || (parts[0] == 169 && parts[1] == 254)
}

// Rellena usuario y contraseña de la página de entrada y pulsa "entrar" una sola vez
private fun autofillScript(user: String, pass: String) = """
(function(){
  var pw=document.querySelector('input[type=password]');
  if(!pw) return;
  var userInput=null;
  [].slice.call(document.querySelectorAll('input')).forEach(function(i){
    if((i.type=='text'||i.type=='email'||i.type=='')&&(i.compareDocumentPosition(pw)&4)) userInput=i;
  });
  function put(el,val){
    var d=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value');
    d.set.call(el,val);
    el.dispatchEvent(new Event('input',{bubbles:true}));
    el.dispatchEvent(new Event('change',{bubbles:true}));
  }
  if(userInput) put(userInput,${JSONObject.quote(user)});
  put(pw,${JSONObject.quote(pass)});
  var tried=false;
  try{ tried=!!sessionStorage.getItem('cmTry'); }catch(e){}
  if(!tried){
    try{ sessionStorage.setItem('cmTry','1'); }catch(e){}
    setTimeout(function(){
      var form=pw.form;
      var b=form&&form.querySelector('button[type=submit],input[type=submit],button:not([type])');
      if(b) b.click();
    },500);
  }
})();
"""

@Composable
fun RouterDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val saved = remember { RouterStore.load(context) }
    var ip by rememberSaveable { mutableStateOf(saved?.ip ?: currentGateway(context) ?: "192.168.1.1") }
    var user by rememberSaveable { mutableStateOf(saved?.user ?: "admin") }
    var pass by remember { mutableStateOf(saved?.pass ?: "") }
    var keep by rememberSaveable { mutableStateOf(true) }
    var inside by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var web by remember { mutableStateOf<WebView?>(null) }

    // Con "atrás" se retrocede dentro del router antes de cerrar la ventana
    Dialog(
        onDismissRequest = {
            val page = web
            if (inside && page != null && page.canGoBack()) page.goBack() else onClose()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(10.dp)) {
                if (!inside) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Control del router", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Escriba los datos de acceso de su router. Debe estar conectado a su Wi-Fi. " +
                            "La gestión se abre aquí dentro, sin salir de la aplicación.", color = Soft, fontSize = 13.sp)
                        OutlinedTextField(ip, { ip = it.trim() }, label = { Text("Dirección del router") },
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                        OutlinedTextField(user, { user = it }, label = { Text("Usuario") },
                            singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(pass, { pass = it }, label = { Text("Contraseña") },
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(keep, { keep = it })
                            Text("Guardar en este teléfono (cifrado)", color = Ink, fontSize = 13.sp)
                        }
                        if (error.isNotEmpty()) Text(error, color = Coral, fontSize = 13.sp)
                        Button(modifier = Modifier.fillMaxWidth(), onClick = {
                            when {
                                !isLocalAddress(ip) -> error = "Escriba la dirección local del router, por ejemplo 192.168.1.1"
                                else -> {
                                    error = ""
                                    if (keep) RouterStore.save(context, RouterData(ip, user, pass)) else RouterStore.forget(context)
                                    inside = true
                                }
                            }
                        }) { Text("Entrar al router") }
                        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Cerrar") }
                    }
                } else {
                    RouterWeb(RouterData(ip, user, pass), onWeb = { web = it },
                        onBack = { inside = false }, onClose = onClose)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun RouterWeb(data: RouterData, onWeb: (WebView?) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            page?.apply { stopLoading(); clearCache(true); destroy() }
            onWeb(null)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { val p = page; if (p != null && p.canGoBack()) p.goBack() else onBack() }) { Text("‹", fontSize = 20.sp) }
            TextButton(onClick = { failed = false; loading = true; page?.reload() }) { Text("Recargar") }
            Text("Router · ${data.ip}", color = Soft, fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1)
            TextButton(onClick = onClose) { Text("Cerrar") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    webViewClient = object : WebViewClient() {
                        private var authTried = false

                        // Todo se queda dentro de la aplicación y solo en la dirección del router
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                            request.url.host != data.ip

                        @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
                        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                            runCatching { URL(url).host != data.ip }.getOrDefault(true)

                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            loading = true
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            loading = false
                            if (runCatching { URL(url).host == data.ip }.getOrDefault(false) && data.pass.isNotEmpty()) {
                                view.evaluateJavascript(autofillScript(data.user, data.pass), null)
                            }
                        }

                        override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String?, realm: String?) {
                            if (!authTried && host == data.ip) {
                                authTried = true
                                handler.proceed(data.user, data.pass)
                            } else handler.cancel()
                        }

                        // Los routers usan certificados propios: solo se aceptan en la dirección local indicada
                        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                            if (runCatching { URL(error.url).host == data.ip }.getOrDefault(false)) handler.proceed()
                            else handler.cancel()
                        }

                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame) {
                                failed = true
                                loading = false
                            }
                        }
                    }
                    loadUrl("http://${data.ip}/")
                    page = this
                    onWeb(this)
                }
            })
            if (failed) Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No se pudo abrir el router", color = Ink, fontWeight = FontWeight.Bold)
                Text("Compruebe que está conectado al Wi-Fi del router y que la dirección es correcta.",
                    color = Soft, fontSize = 13.sp, textAlign = TextAlign.Center)
                TextButton(onClick = onBack) { Text("Cambiar datos") }
            }
        }
    }
}

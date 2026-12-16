package com.smartvoicelock.app
<manifest xmlns:android="http://https://android.com/apk/res/android"
import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.android.billingclient.api.*
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var speechRecognizer: SpeechRecognizer
    private lateinit var billingClient: BillingClient

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        ActivityCompat.requestPermissions(this, perms.toTypedArray(), 101)

        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webViewClient = WebViewClient()
        webView.addJavascriptInterface(ZorexBridge(), "ZorexApp")
        setContentView(webView)

        setupSpeech()
        setupBilling()
        webView.loadDataWithBaseURL(null, getAppHtml(), "text/html", "UTF-8", null)
    }

    private fun setupSpeech() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.lowercase() ?: ""
                webView.evaluateJavascript("onVoiceResult('$text')", null)
                if (text.contains("insta")) openApp("com.instagram.android")
                else if (text.contains("whatsapp")) openApp("com.whatsapp")
                else if (text.contains("youtube")) openApp("com.google.android.youtube")
            }
            override fun onError(error: Int) {
                webView.evaluateJavascript("onVoiceResult('Error: Try Again')", null)
            }
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(r: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(e: Int, p: Bundle?) {}
        })
    }

    private fun openApp(pkg: String) {
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
            ?: Toast.makeText(this, "App not installed", Toast.LENGTH_SHORT).show()
    }

    private fun setupBilling() {
        billingClient = BillingClient.newBuilder(this)
            .setListener { res, list ->
                if (res.responseCode == BillingClient.BillingResponseCode.OK && list != null) {
                    webView.evaluateJavascript("activatePro()", null)
                }
            }.enablePendingPurchases().build()
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(r: BillingResult) {}
            override fun onBillingServiceDisconnected() {}
        })
    }

    inner class ZorexBridge {
        @JavascriptInterface
        fun startMic() {
            runOnUiThread {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                }
                speechRecognizer.startListening(intent)
            }
        }

        @JavascriptInterface
        fun faceUnlock() {
            runOnUiThread {
                val prompt = BiometricPrompt(this@MainActivity, ContextCompat.getMainExecutor(this@MainActivity),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) {
                            webView.evaluateJavascript("unlockSuccess()", null)
                        }
                    })
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Zorex Face / Fingerprint Lock")
                    .setNegativeButtonText("Cancel").build()
                prompt.authenticate(info)
            }
        }

        @JavascriptInterface
        fun toggleService(enable: Boolean) {
            runOnUiThread {
                if (enable && !Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    return@runOnUiThread
                }
                val i = Intent(this@MainActivity, LockMonitorService::class.java)
                if (enable) ContextCompat.startForegroundService(this@MainActivity, i) else stopService(i)
            }
        }

        @JavascriptInterface
        fun openAppLockSettings() {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        @JavascriptInterface
        fun buyPro() {
            runOnUiThread {
                Toast.makeText(this@MainActivity, "Play Console 'zorex_pro_monthly_37' (₹2 Trial -> ₹37/mo)", Toast.LENGTH_LONG).show()
            }
        }
    }
        private fun getAppHtml(): String = """
<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>
body{margin:0;font-family:sans-serif;background:#0d0d12;color:#fff;text-align:center;padding:18px;transition:0.4s}
.card{background:rgba(255,255,255,0.07);border-radius:16px;padding:16px;margin:12px 0}
.btn{background:#ffd700;color:#000;border:none;padding:12px 20px;border-radius:10px;font-weight:bold;width:100%;font-size:15px;margin-top:8px}
.btn-out{background:transparent;color:#ffd700;border:1px solid #ffd700}
input,select{width:90%;padding:10px;margin:6px 0;border-radius:8px;border:none;background:#1e1e2a;color:#fff;font-size:15px}
.mic{width:85px;height:85px;border-radius:50%;background:#ffd700;font-size:34px;border:none;box-shadow:0 0 20px #ffd700}
.hidden{display:none}
</style></head><body>

<div id="loginScreen">
  <div style="text-align:right"><button onclick="skipLogin()" style="background:none;border:none;color:#ffd700;font-size:16px">Skip →</button></div>
  <h1 style="color:#ffd700;margin-top:40px">Zorex Voice Locks</h1>
  <p style="color:#aaa">Voice Lock • Face Lock • App Locker</p>
  <button class="btn" onclick="skipLogin()">Continue with Google</button>
  <p style="font-size:12px;color:#777">₹2 (1-Day Trial) और 15 Themes सेव रखने के लिए लॉगिन करें</p>
</div>

<div id="homeScreen" class="hidden">
  <h2 style="color:#ffd700;margin:4px">Zorex Voice Locks</h2>
  <div class="card" style="border:1px solid #ffd700">
    <b>👑 ZOREX PRO PLAN</b><br><small>1 दिन के लिए ₹2, फिर ₹37/माह (15 Themes + Ad-Free)</small>
    <button class="btn" onclick="ZorexApp.buyPro()">Start 1-Day Trial for ₹2</button>
  </div>
  <div class="card">
    <input id="vPass" placeholder="Voice Password (जैसे: open phone)" value="open phone">
    <input id="pPass" type="password" maxlength="4" placeholder="4-Digit PIN" value="1234">
    <button class="btn" onclick="savePass()">Save Password & PIN</button>
    <button class="btn btn-out" onclick="ZorexApp.toggleService(true)">Enable Background Lock</button>
    <button class="btn btn-out" onclick="ZorexApp.openAppLockSettings()">Setup App Lock (Insta/WhatsApp)</button>
  </div>
  <div class="card">
    <b>15 Premium Themes</b>
    <select id="themeSel" onchange="changeTheme(this.value)">
      <option value="#0d0d12">1. Midnight Black (Free)</option>
      <option value="#090a1a">2. Cyberpunk Neon (Free)</option>
      <option value="#1c1c1c">3. Minimal Dark (Free)</option>
      <option value="#2b2100">4. Royal Gold-Black (Pro)</option>
      <option value="#001a33">5. Electric Blue (Pro)</option>
      <option value="#002611">6. Matrix Green (Pro)</option>
      <option value="#2b0009">7. Crimson Red (Pro)</option>
      <option value="#24002b">8. Purple Sunset (Pro)</option>
      <option value="#00242b">9. Ocean Wave (Pro)</option>
      <option value="#1a1a2e">10. Glassmorphism (Pro)</option>
      <option value="#2e151b">11. Rose Gold (Pro)</option>
      <option value="#0b2e26">12. Aurora Borealis (Pro)</option>
      <option value="#070b19">13. Starry Night (Pro)</option>
      <option value="#132618">14. Forest Mist (Pro)</option>
      <option value="#332200">15. Golden Hour (Pro)</option>
    </select>
    <button class="btn" style="background:#2e7d32;color:#fff" onclick="showLock()">👁️ Open Lock Screen</button>
  </div>
</div>

<div id="lockScreen" class="hidden">
  <h1 id="clock" style="font-size:48px;margin:20px 0 4px">00:00</h1>
  <div id="dateStr" style="color:#ffd700;margin-bottom:30px"></div>
  <p id="status">माइक दबाएं और पासवर्ड बोलें</p>
  <button class="mic" onclick="ZorexApp.startMic()">🎤</button><br><br>
  <button class="btn btn-out" style="width:auto" onclick="ZorexApp.faceUnlock()">Face / Fingerprint से खोलें</button>
  <div style="margin-top:40px">
    <input id="pinIn" type="password" maxlength="4" placeholder="PIN" style="width:120px;text-align:center">
    <button class="btn" style="width:auto" onclick="checkPin()">Unlock</button>
  </div>
</div>

<script>
let savedV="open phone", savedP="1234";
function skipLogin(){document.getElementById('loginScreen').classList.add('hidden');document.getElementById('homeScreen').classList.remove('hidden');}
function savePass(){savedV=document.getElementById('vPass').value.toLowerCase();savedP=document.getElementById('pPass').value;alert('Saved!');}
function changeTheme(c){document.body.style.background=c;}
function showLock(){document.getElementById('homeScreen').classList.add('hidden');document.getElementById('lockScreen').classList.remove('hidden');}
function unlockSuccess(){document.getElementById('lockScreen').classList.add('hidden');document.getElementById('homeScreen').classList.remove('hidden');}
function checkPin(){if(document.getElementById('pinIn').value===savedP)unlockSuccess();else alert('Wrong PIN');}
function onVoiceResult(t){document.getElementById('status').innerText="Heard: "+t;if(t.includes(savedV))unlockSuccess();}
setInterval(()=>{let d=new Date();document.getElementById('clock').innerText=d.toLocaleTimeString([],{hour:'2-digit',minute:'2-digit'});document.getElementById('dateStr').innerText=d.toDateString();},1000);
</script></body></html>
"""
}

package com.koreksiotomatis.portal

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnBack: ImageButton
    private lateinit var btnForward: ImageButton
    private lateinit var btnRefresh: ImageButton
    private lateinit var btnHome: ImageButton

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingFileChooserParams: WebChromeClient.FileChooserParams? = null
    private var openPickerAfterPermission = false

    private val portalUrl =
        "https://script.google.com/macros/s/AKfycbxFwZc1ItrgngGXEfO_xU8OMCilG5DqMMo3RehJCok29OY2-JXoQV56-0hXjJUAzeQ/exec"

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (openPickerAfterPermission) {
                openPickerAfterPermission = false
                launchFileChooser(pendingFileChooserParams)
                pendingFileChooserParams = null
            }
        }

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = filePathCallback ?: return@registerForActivityResult
            var results: Array<Uri>? = null

            if (result.resultCode == RESULT_OK && result.data != null) {
                val data = result.data!!
                val clipData = data.clipData
                if (clipData != null && clipData.itemCount > 0) {
                    results = Array(clipData.itemCount) { index ->
                        clipData.getItemAt(index).uri
                    }
                } else if (data.data != null) {
                    results = arrayOf(data.data!!)
                }
            }

            callback.onReceiveValue(results)
            filePathCallback = null
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.portalWebView)
        progressBar = findViewById(R.id.progressBar)
        btnBack = findViewById(R.id.btnBack)
        btnForward = findViewById(R.id.btnForward)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnHome = findViewById(R.id.btnHome)

        setupNavigationButtons()
        requestMediaPermissionsIfNeeded(fromFilePicker = false)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            loadWithOverviewMode = true
            useWideViewPort = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        webView.addJavascriptInterface(AndroidDownloader(this), "AndroidDownloader")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val urlString = uri.toString()
                val host = (uri.host ?: "").lowercase()
                val scheme = (uri.scheme ?: "").lowercase()

                // Keep WhatsApp, telephone, mailto, and custom intent links opening externally
                val isWhatsApp =
                    host == "wa.me" ||
                        host.endsWith(".wa.me") ||
                        host == "api.whatsapp.com" ||
                        host == "chat.whatsapp.com" ||
                        scheme == "whatsapp"

                if (isWhatsApp || scheme == "tel" || scheme == "mailto") {
                    openExternalUri(uri)
                    return true
                }

                if (scheme == "intent") {
                    handleIntentScheme(urlString)
                    return true
                }

                // Returning false keeps portal, Google Apps Script, Google Accounts, and Drive links inside WebView
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                updateNavigationButtons()
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                updateNavigationButtons()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress < 100) {
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = newProgress
                } else {
                    progressBar.visibility = View.GONE
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                if (!hasMediaPermissions()) {
                    pendingFileChooserParams = fileChooserParams
                    openPickerAfterPermission = true
                    requestMediaPermissionsIfNeeded(fromFilePicker = true)
                    return true
                }

                return launchFileChooser(fileChooserParams)
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            if (url.isNullOrBlank()) return@setDownloadListener
            handleDownload(url, userAgent, contentDisposition, mimetype)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    finish()
                }
            }
        })

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl(portalUrl)
        }

        updateNavigationButtons()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    private fun setupNavigationButtons() {
        btnBack.setOnClickListener {
            if (webView.canGoBack()) {
                webView.goBack()
            }
        }

        btnForward.setOnClickListener {
            if (webView.canGoForward()) {
                webView.goForward()
            }
        }

        btnRefresh.setOnClickListener {
            webView.reload()
        }

        btnHome.setOnClickListener {
            webView.loadUrl(portalUrl)
        }
    }

    private fun updateNavigationButtons() {
        val canBack = webView.canGoBack()
        val canForward = webView.canGoForward()

        btnBack.isEnabled = canBack
        btnBack.alpha = if (canBack) 1.0f else 0.35f

        btnForward.isEnabled = canForward
        btnForward.alpha = if (canForward) 1.0f else 0.35f
    }

    private fun requiredMediaPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasMediaPermissions(): Boolean {
        return requiredMediaPermissions().all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestMediaPermissionsIfNeeded(fromFilePicker: Boolean) {
        val missing = requiredMediaPermissions().filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        } else if (fromFilePicker) {
            openPickerAfterPermission = false
            launchFileChooser(pendingFileChooserParams)
            pendingFileChooserParams = null
        }
    }

    private fun launchFileChooser(fileChooserParams: WebChromeClient.FileChooserParams?): Boolean {
        val rawAcceptTypes = fileChooserParams?.acceptTypes ?: emptyArray()
        val normalizedMimeTypes = rawAcceptTypes
            .flatMap { it.split(",") }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .map { type ->
                when (type) {
                    ".jpg", ".jpeg" -> "image/jpeg"
                    ".png" -> "image/png"
                    ".pdf" -> "application/pdf"
                    else -> type
                }
            }
            .distinct()

        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            if (normalizedMimeTypes.size > 1) {
                type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, normalizedMimeTypes.toTypedArray())
            } else if (normalizedMimeTypes.size == 1) {
                type = normalizedMimeTypes.first()
            } else {
                type = "*/*"
                putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    arrayOf("image/jpeg", "image/png", "image/*", "application/pdf")
                )
            }

            val allowMultiple =
                fileChooserParams?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
        }

        val chooser = Intent.createChooser(intent, "Pilih File atau Foto")
        return try {
            fileChooserLauncher.launch(chooser)
            true
        } catch (_: Exception) {
            filePathCallback?.onReceiveValue(null)
            filePathCallback = null
            Toast.makeText(this, "Tidak ada aplikasi galeri atau file yang tersedia.", Toast.LENGTH_SHORT).show()
            false
        }
    }

    private fun handleDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimetype: String?
    ) {
        val safeMime = if (mimetype.isNullOrBlank()) "application/pdf" else mimetype
        val guessedName = URLUtil.guessFileName(url, contentDisposition, safeMime)

        when {
            url.startsWith("blob:") -> {
                val urlArg = JSONObject.quote(url)
                val nameArg = JSONObject.quote(guessedName)
                val mimeArg = JSONObject.quote(safeMime)
                val js = """
                    (function() {
                      fetch($urlArg)
                        .then(function(res) { return res.blob(); })
                        .then(function(blob) {
                          var reader = new FileReader();
                          reader.onloadend = function() {
                            if (window.AndroidDownloader && reader.result) {
                              window.AndroidDownloader.saveDataUrl(reader.result, $nameArg, blob.type || $mimeArg);
                            }
                          };
                          reader.readAsDataURL(blob);
                        })
                        .catch(function() {});
                    })();
                """.trimIndent()
                webView.evaluateJavascript(js, null)
            }

            url.startsWith("data:") -> {
                saveDataUrlToDownloads(this, url, guessedName, safeMime)
            }

            else -> {
                try {
                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                        setMimeType(safeMime)
                        val cookies = CookieManager.getInstance().getCookie(url)
                        if (!cookies.isNullOrBlank()) {
                            addRequestHeader("Cookie", cookies)
                        }
                        if (!userAgent.isNullOrBlank()) {
                            addRequestHeader("User-Agent", userAgent)
                        }
                        setTitle(guessedName)
                        setDescription("Mengunduh file...")
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, guessedName)
                    }

                    val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    dm.enqueue(request)
                    Toast.makeText(this, "Mengunduh $guessedName...", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    openExternalUri(Uri.parse(url))
                }
            }
        }
    }

    private fun openExternalUri(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            Toast.makeText(this, "Tidak dapat membuka tautan eksternal.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleIntentScheme(urlString: String) {
        try {
            val intent = Intent.parseUri(urlString, Intent.URI_INTENT_SCHEME)
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
                return
            }
            val fallbackUrl = intent.getStringExtra("browser_fallback_url")
            if (!fallbackUrl.isNullOrBlank()) {
                webView.loadUrl(fallbackUrl)
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Aplikasi tujuan tidak ditemukan.", Toast.LENGTH_SHORT).show()
        }
    }

    class AndroidDownloader(private val context: Context) {
        @JavascriptInterface
        fun saveDataUrl(dataUrl: String, fileName: String, mimeType: String) {
            saveDataUrlToDownloads(context, dataUrl, fileName, mimeType)
        }
    }

    companion object {
        fun saveDataUrlToDownloads(
            context: Context,
            dataUrl: String,
            fileName: String,
            fallbackMime: String
        ) {
            try {
                val commaIndex = dataUrl.indexOf(',')
                if (commaIndex == -1) return

                val header = dataUrl.substring(0, commaIndex)
                val payload = dataUrl.substring(commaIndex + 1)

                val detectedMime = header
                    .removePrefix("data:")
                    .substringBefore(';')
                    .ifBlank { fallbackMime }

                val bytes = if (header.contains(";base64", ignoreCase = true)) {
                    Base64.decode(payload, Base64.DEFAULT)
                } else {
                    Uri.decode(payload).toByteArray(Charsets.UTF_8)
                }

                val cleanName = fileName.ifBlank { "unduhan.pdf" }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
                        put(MediaStore.Downloads.MIME_TYPE, detectedMime)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    }
                } else {
                    val downloadsDir =
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    if (!downloadsDir.exists()) {
                        downloadsDir.mkdirs()
                    }
                    val outFile = File(downloadsDir, cleanName)
                    FileOutputStream(outFile).use { it.write(bytes) }
                }

                (context as? MainActivity)?.runOnUiThread {
                    Toast.makeText(context, "Tersimpan di Download: $cleanName", Toast.LENGTH_LONG).show()
                }
            } catch (_: Exception) {
                (context as? MainActivity)?.runOnUiThread {
                    Toast.makeText(context, "Gagal menyimpan file unduhan.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

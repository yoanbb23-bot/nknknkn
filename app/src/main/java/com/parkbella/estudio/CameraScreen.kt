package com.parkbella.estudio

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Range
import android.view.Surface
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CameraScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(has(context, Manifest.permission.CAMERA)) }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) askCamera.launch(Manifest.permission.CAMERA) }

    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var video by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val loaded = withContext(Dispatchers.IO) { load(context, uri) }
            if (loaded != null) photo = loaded else toast(context, "No se pudo abrir la foto")
        }
    }

    BackHandler(enabled = photo != null) { photo = null }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Cámara Pro", onBack)
        val taken = photo
        when {
            taken != null -> FilterEditor(taken) { photo = null }
            else -> {
                if (!granted) AppButton("Permitir usar la cámara", Modifier.fillMaxWidth().padding(20.dp)) {
                    askCamera.launch(Manifest.permission.CAMERA)
                }
                else key(video) {
                    LiveCamera(
                        video,
                        onMode = { video = it },
                        onGallery = {
                            pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) { photo = it }
                }
            }
        }
    }
}

private class Session(
    val camera: Camera,
    val image: ImageCapture?,
    val video: VideoCapture<Recorder>?,
    val info: String
)

@SuppressLint("RestrictedApi")
private fun bind(
    provider: ProcessCameraProvider,
    owner: androidx.lifecycle.LifecycleOwner,
    view: PreviewView,
    front: Boolean,
    videoMode: Boolean,
    want4k: Boolean,
    want60: Boolean
): Session {
    val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
    provider.unbindAll()
    if (!videoMode) {
        val image = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
        return Session(provider.bindToLifecycle(owner, selector, preview, image), image, null, "")
    }
    // Se pregunta a la cámara qué soporta antes de pedirlo
    val info = provider.bindToLifecycle(owner, selector, preview).cameraInfo
    val qualities = Recorder.getVideoCapabilities(info).getSupportedQualities(DynamicRange.SDR)
    val uhd = want4k && Quality.UHD in qualities
    val fast = want60 && info.supportedFrameRateRanges.any { it.upper >= 60 }
    val quality = if (uhd) Quality.UHD else Quality.FHD
    val recorder = Recorder.Builder()
        .setQualitySelector(QualitySelector.from(quality, FallbackStrategy.lowerQualityOrHigherThan(quality)))
        .build()
    val fps = if (fast) 60 else 30
    val range = info.supportedFrameRateRanges.filter { it.upper == fps }.maxByOrNull { it.lower }
    val builder = VideoCapture.Builder(recorder)
    if (range != null) builder.setTargetFrameRate(Range(range.lower, range.upper))
    val capture = builder.build()
    provider.unbindAll()
    var message = "Pedido: " + (if (uhd) "4K" else "1080p o menor") + " a $fps fps"
    if (want4k && !uhd) message += " · este lente no ofrece 4K"
    if (want60 && !fast) message += " · este lente no ofrece 60 fps"
    return try {
        Session(provider.bindToLifecycle(owner, selector, preview, capture), null, capture, message)
    } catch (e: IllegalArgumentException) {
        val basic = VideoCapture.withOutput(Recorder.Builder().build())
        provider.unbindAll()
        Session(provider.bindToLifecycle(owner, selector, preview, basic), null, basic,
            "El teléfono no admite esa combinación; se usa la calidad normal")
    }
}

@Composable
private fun LiveCamera(
    videoMode: Boolean,
    onMode: (Boolean) -> Unit,
    onGallery: () -> Unit,
    onPhoto: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val view = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var session by remember { mutableStateOf<Session?>(null) }
    var front by remember { mutableStateOf(!videoMode) }
    var want4k by remember { mutableStateOf(true) }
    var want60 by remember { mutableStateOf(true) }
    var hdr by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf(false) }
    var grid by remember { mutableStateOf(false) }
    var timer by remember { mutableStateOf(0) }
    var countdown by remember { mutableStateOf(0) }
    var zoom by remember { mutableStateOf(1f) }
    var blink by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var seconds by remember { mutableStateOf(0L) }
    var status by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            provider = ProcessCameraProvider.getInstance(context).await(context)
        } catch (e: Exception) {
            status = "No se pudo abrir la cámara"
        }
    }
    LaunchedEffect(provider, front, want4k, want60) {
        val p = provider ?: return@LaunchedEffect
        try {
            val s = bind(p, owner, view, front, videoMode, want4k, want60)
            session = s
            zoom = 1f
            status = s.info
        } catch (e: Exception) {
            session = null
            status = "No se pudo usar esta cámara"
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            recording?.stop()
            provider?.unbindAll()
        }
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        toast(context, if (it) "Micrófono listo, toca Grabar" else "Se grabará sin sonido")
    }
    var micAsked by remember { mutableStateOf(false) }
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        toast(context, if (it) "Listo, vuelve a tocar el botón" else "Sin permiso no se puede guardar")
    }

    fun record() {
        val capture = session?.video ?: return
        if (Build.VERSION.SDK_INT < 29 && !has(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        if (!has(context, Manifest.permission.RECORD_AUDIO) && !micAsked) {
            micAsked = true
            askMic.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        capture.targetRotation = view.display?.rotation ?: Surface.ROTATION_0
        recording = startRecording(context, capture) { event ->
            if (event is VideoRecordEvent.Status) {
                seconds = event.recordingStats.recordedDurationNanos / 1_000_000_000
            } else if (event is VideoRecordEvent.Finalize) {
                recording = null
                seconds = 0
                status = if (event.hasError() && event.outputResults.outputUri == Uri.EMPTY) "No se pudo grabar el video"
                else "Video guardado: " + describe(context, event.outputResults.outputUri)
            }
        }
    }

    fun shoot() {
        val s = session ?: return
        val image = s.image ?: return
        busy = true
        scope.launch {
            try {
                for (t in timer downTo 1) {
                    countdown = t
                    delay(1000)
                }
                countdown = 0
                blink = true
                launch { delay(90); blink = false }
                image.targetRotation = view.display?.rotation ?: Surface.ROTATION_0
                image.flashMode = if (flash && !hdr) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                val result = if (hdr) takeHdr(context, s.camera, image, front) { status = it }
                else takePhoto(context, image, front, photoSide(context))
                status = ""
                onPhoto(result)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                status = "No se pudo tomar la foto"
            } finally {
                countdown = 0
                busy = false
            }
        }
    }

    val idle = !busy && recording == null
    Column(Modifier.fillMaxSize()) {
        // Barra superior
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            if (videoMode) {
                TopToggle("LUZ", flash) {
                    flash = !flash
                    session?.camera?.cameraControl?.enableTorch(flash)
                }
                TopToggle("4K", want4k, idle) { want4k = !want4k }
                TopToggle("60 FPS", want60, idle) { want60 = !want60 }
            } else {
                TopToggle("FLASH", flash, idle && !hdr) { flash = !flash }
                TopToggle("HDR", hdr, idle) { hdr = !hdr }
                TopToggle(if (timer == 0) "RELOJ" else "$timer SEG", timer > 0, idle) {
                    timer = when (timer) { 0 -> 3; 3 -> 10; else -> 0 }
                }
            }
            TopToggle("GUÍAS", grid) { grid = !grid }
        }
        // Visor
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
            if (grid) Canvas(Modifier.fillMaxSize()) {
                val line = Color.White.copy(alpha = 0.5f)
                for (i in 1..2) {
                    drawLine(line, Offset(size.width * i / 3, 0f), Offset(size.width * i / 3, size.height), 2f)
                    drawLine(line, Offset(0f, size.height * i / 3), Offset(size.width, size.height * i / 3), 2f)
                }
            }
            if (blink) Box(Modifier.fillMaxSize().background(Color.Black))
            if (countdown > 0) Text("$countdown", color = Color.White, fontSize = 96.sp)
            if (recording != null) Text(
                "● %02d:%02d".format(seconds / 60, seconds % 60),
                color = Color.White, fontSize = 18.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
                    .background(Color(0xFFFF3B30), Corner).padding(horizontal = 10.dp, vertical = 2.dp)
            )
            // Botones de zoom sobre el visor
            val camera = session?.camera
            val limits = camera?.cameraInfo?.zoomState?.value
            if (camera != null && limits != null) Row(
                Modifier.align(Alignment.BottomCenter).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val steps = listOf(limits.minZoomRatio, 1f, 2f, 5f)
                    .filter { it >= limits.minZoomRatio && it <= limits.maxZoomRatio }
                    .distinct()
                steps.forEach { z ->
                    val label = if (z < 1f) "%.1f".format(z) else "${z.toInt()}"
                    ZoomDot(if (zoom == z) "${label}x" else label, zoom == z) {
                        zoom = z
                        camera.cameraControl.setZoomRatio(z)
                    }
                }
            }
        }
        if (status.isNotEmpty()) Text(
            status, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )
        // Modos
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center) {
            ModeLabel("VIDEO", videoMode, idle) { if (!videoMode) onMode(true) }
            ModeLabel("FOTO", !videoMode, idle) { if (videoMode) onMode(false) }
        }
        // Galería, disparador y girar cámara
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GalleryButton(idle) { onGallery() }
            Shutter(
                videoMode, recording != null,
                enabled = if (videoMode) session?.video != null else !busy && session?.image != null
            ) {
                if (!videoMode) shoot()
                else {
                    val current = recording
                    if (current != null) current.stop() else record()
                }
            }
            FlipButton(idle) { front = !front; flash = false }
        }
    }
}

@SuppressLint("MissingPermission")
private fun startRecording(
    context: Context,
    capture: VideoCapture<Recorder>,
    onEvent: (VideoRecordEvent) -> Unit
): Recording {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "ParkBella_${System.currentTimeMillis()}.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/ParkBella")
        }
    }
    val options = MediaStoreOutputOptions.Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        .setContentValues(values)
        .build()
    var pending = capture.output.prepareRecording(context, options)
    if (has(context, Manifest.permission.RECORD_AUDIO)) pending = pending.withAudioEnabled()
    return pending.start(ContextCompat.getMainExecutor(context)) { onEvent(it) }
}

// Lee el archivo grabado para mostrar la calidad real
private fun describe(context: Context, uri: Uri): String {
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(context, uri)
        val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        var text = "${w}x$h"
        if (Build.VERSION.SDK_INT >= 28) {
            val frames = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
            val ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toFloatOrNull()
            if (frames != null && ms != null && ms > 0) text += " a ${(frames * 1000 / ms).roundToInt()} fps"
        }
        text
    } catch (e: Exception) {
        "en la galería"
    } finally {
        r.release()
    }
}

private suspend fun <T> ListenableFuture<T>.await(context: Context): T = suspendCancellableCoroutine { c ->
    addListener({
        try {
            c.resume(get())
        } catch (e: Exception) {
            c.resumeWithException(e)
        }
    }, ContextCompat.getMainExecutor(context))
}

private suspend fun takePhoto(context: Context, capture: ImageCapture, mirror: Boolean, maxSide: Int): Bitmap {
    val image = suspendCancellableCoroutine<ImageProxy> { c ->
        capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) = c.resume(image)
            override fun onError(exception: ImageCaptureException) = c.resumeWithException(exception)
        })
    }
    return withContext(Dispatchers.Default) { image.use { prepare(it, mirror, maxSide) } }
}

// Toma tres fotos (oscura, normal y clara) y las une
private suspend fun takeHdr(
    context: Context,
    camera: Camera,
    capture: ImageCapture,
    mirror: Boolean,
    onStatus: (String) -> Unit
): Bitmap {
    val state = camera.cameraInfo.exposureState
    if (!state.isExposureCompensationSupported) {
        toast(context, "Esta cámara no permite HDR; se toma una foto normal")
        return takePhoto(context, capture, mirror, photoSide(context))
    }
    val range = state.exposureCompensationRange
    val step = state.exposureCompensationStep.toFloat()
    val offset = max(1, (1.7f / step).roundToInt())
    val shots = mutableListOf<Bitmap>()
    try {
        listOf(-offset, 0, offset).forEachIndexed { n, value ->
            onStatus("HDR: foto ${n + 1} de 3, no muevas el teléfono")
            camera.cameraControl.setExposureCompensationIndex(value.coerceIn(range.lower, range.upper)).await(context)
            delay(350)
            shots += takePhoto(context, capture, mirror, minOf(1920, photoSide(context)))
        }
    } finally {
        camera.cameraControl.setExposureCompensationIndex(0)
    }
    onStatus("HDR: uniendo las fotos...")
    return withContext(Dispatchers.Default) { mergeHdr(shots) }
}

@Composable
private fun FilterEditor(original: Bitmap, onRetake: () -> Unit) {
    val context = LocalContext.current
    var preset by remember { mutableStateOf("Natural") }
    var look by remember { mutableStateOf(Look()) }
    var applied by remember { mutableStateOf(Look()) }
    var compare by remember { mutableStateOf(false) }
    var retoucher by remember { mutableStateOf<Retoucher?>(null) }
    var result by remember { mutableStateOf<Bitmap?>(null) }
    var rendered by remember { mutableStateOf<Look?>(null) }

    LaunchedEffect(original) { retoucher = withContext(Dispatchers.Default) { Retoucher(original) } }
    LaunchedEffect(retoucher, applied) {
        val r = retoucher ?: return@LaunchedEffect
        val wanted = applied
        result = withContext(Dispatchers.Default) { r.render(wanted) }
        rendered = wanted
    }

    fun save() {
        val bitmap = result ?: return
        toast(context, if (saveToGallery(context, bitmap)) "Foto guardada en la galería" else "No se pudo guardar")
    }
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) save() else toast(context, "Sin permiso no se puede guardar")
    }

    @Composable
    fun Bar(label: String, value: Int, change: (Int) -> Look) {
        Text("$label: $value", color = Color.White, fontSize = 13.sp)
        Slider(
            value = value.toFloat(),
            onValueChange = { look = change(it.roundToInt()) },
            onValueChangeFinished = { applied = look },
            valueRange = 0f..100f,
            modifier = Modifier.height(32.dp)
        )
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val shown = if (compare) original else result
            if (shown != null) Image(shown.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
            if (!compare && rendered != applied) CircularProgressIndicator()
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (name, value) ->
                AppButton(name, Modifier.width(112.dp), name == preset) {
                    preset = name
                    look = value
                    applied = value
                }
            }
        }
        Column(Modifier.height(190.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Bar("Alisado de piel", look.smooth) { look.copy(smooth = it) }
            Bar("Aclarar piel", look.whiten) { look.copy(whiten = it) }
            Bar("Brillo", look.bright) { look.copy(bright = it) }
            Bar("Contraste", look.contrast) { look.copy(contrast = it) }
            Bar("Color", look.color) { look.copy(color = it) }
            Bar("Calidez", look.warmth) { look.copy(warmth = it) }
            Bar("Viñeta", look.vignette) { look.copy(vignette = it) }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton("Otra foto", Modifier.weight(1f), false) { onRetake() }
            AppButton(if (compare) "Ver retoque" else "Ver original", Modifier.weight(1f), compare) { compare = !compare }
            AppButton("Guardar", Modifier.weight(1f), enabled = result != null && rendered == applied && look == applied) {
                if (Build.VERSION.SDK_INT < 29 && !has(context, Manifest.permission.WRITE_EXTERNAL_STORAGE))
                    askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                else save()
            }
        }
    }
}

// Los teléfonos con poca memoria trabajan con fotos más pequeñas
private fun photoSide(context: Context): Int {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    return if (manager.isLowRamDevice || manager.largeMemoryClass < 256) 1600 else 2560
}

private fun has(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

// Endereza la foto, la refleja si es selfie y limita su tamaño
private fun prepare(image: ImageProxy, mirror: Boolean, maxSide: Int): Bitmap {
    val source = image.toBitmap()
    val scale = minOf(1f, maxSide.toFloat() / max(source.width, source.height))
    val m = Matrix()
    m.postScale(scale, scale)
    m.postRotate(image.imageInfo.rotationDegrees.toFloat())
    if (mirror) m.postScale(-1f, 1f)
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
}

// Abre una foto de la galería, reducida para poder retocarla
private fun load(context: Context, uri: Uri): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val limit = photoSide(context)
            val side = max(info.size.width, info.size.height)
            if (side > limit) decoder.setTargetSize(info.size.width * limit / side, info.size.height * limit / side)
        }.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > photoSide(context)) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }
    }
} catch (e: Exception) {
    null
}

private fun saveToGallery(context: Context, bitmap: Bitmap): Boolean = try {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "ParkBella_${System.currentTimeMillis()}.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ParkBella")
        }
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
    context.contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it) }
} catch (e: Exception) {
    false
}

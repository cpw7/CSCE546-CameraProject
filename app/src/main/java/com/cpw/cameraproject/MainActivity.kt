package com.cpw.cameraproject

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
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
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var statusText: TextView
    private lateinit var recordButton: Button
    private lateinit var torchButton: Button
    private lateinit var switchButton: Button

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var camera: Camera? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK
    private var torchOn = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] == true
        if (cameraGranted) {
            updateStatus("Camera permission granted. Starting camera...")
            startCamera()
        } else {
            updateStatus("Camera permission is required for this project.")
            toast("Camera permission is required.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUserInterface()
        requestNeededPermissions()
    }

    override fun onDestroy() {
        activeRecording?.stop()
        activeRecording = null
        super.onDestroy()
    }

    private fun buildUserInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val title = TextView(this).apply {
            text = "Camera Project"
            setTextColor(Color.WHITE)
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 18)
        }

        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        statusText = TextView(this).apply {
            text = "Requesting camera permissions..."
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(24, 16, 24, 16)
        }

        val firstRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(16, 8, 16, 8)
        }

        val photoButton = Button(this).apply {
            text = "Take Photo"
            setOnClickListener { takePhoto() }
        }

        recordButton = Button(this).apply {
            text = "Start Video"
            setOnClickListener { toggleVideoRecording() }
        }

        firstRow.addView(photoButton, buttonLayoutParams())
        firstRow.addView(recordButton, buttonLayoutParams())

        val secondRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(16, 4, 16, 20)
        }

        torchButton = Button(this).apply {
            text = "Torch Off"
            setOnClickListener { toggleTorch() }
        }

        switchButton = Button(this).apply {
            text = "Use Front"
            setOnClickListener { switchCamera() }
        }

        secondRow.addView(torchButton, buttonLayoutParams())
        secondRow.addView(switchButton, buttonLayoutParams())

        root.addView(title)
        root.addView(previewView)
        root.addView(statusText)
        root.addView(firstRow)
        root.addView(secondRow)
        setContentView(root)
    }

    private fun buttonLayoutParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(8, 0, 8, 0)
        }
    }

    private fun requestNeededPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (!hasPermission(Manifest.permission.CAMERA)) {
            permissionsToRequest.add(Manifest.permission.CAMERA)
        }
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            permissionsToRequest.add(Manifest.permission.RECORD_AUDIO)
        }

        if (permissionsToRequest.isEmpty()) {
            updateStatus("Permissions granted. Starting camera...")
            startCamera()
        } else {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val selector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()

            if (!cameraProvider.hasCamera(selector)) {
                toast("This device does not have that camera.")
                return@addListener
            }

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            val qualitySelector = QualitySelector.from(
                Quality.HD,
                FallbackStrategy.higherQualityOrLowerThan(Quality.HD)
            )
            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()
            videoCapture = VideoCapture.withOutput(recorder)

            try {
                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    this,
                    selector,
                    preview,
                    imageCapture,
                    videoCapture
                )

                torchOn = false
                updateCameraButtons()
                val cameraName = if (lensFacing == CameraSelector.LENS_FACING_BACK) "rear" else "front"
                updateStatus("Ready. Using $cameraName camera.")
            } catch (exception: Exception) {
                updateStatus("Camera failed to start: ${exception.message}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture
        if (capture == null) {
            toast("Camera is not ready yet.")
            return
        }

        val name = "CameraProject_${timeStamp()}"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CameraProject")
            }
        }

        val outputOptions = ImageCapture.OutputFileOptions.Builder(
            contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        ).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val savedUri = outputFileResults.savedUri
                    updateStatus("Photo saved: $savedUri")
                    toast("Photo saved to Pictures/CameraProject")
                }

                override fun onError(exception: ImageCaptureException) {
                    updateStatus("Photo failed: ${exception.message}")
                    toast("Photo failed.")
                }
            }
        )
    }

    private fun toggleVideoRecording() {
        val capture = videoCapture
        if (capture == null) {
            toast("Camera is not ready yet.")
            return
        }

        val currentRecording = activeRecording
        if (currentRecording != null) {
            currentRecording.stop()
            activeRecording = null
            recordButton.isEnabled = false
            updateStatus("Stopping video recording...")
            return
        }

        val name = "CameraProjectVideo_${timeStamp()}"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CameraProject")
            }
        }

        val outputOptions = MediaStoreOutputOptions.Builder(
            contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(contentValues).build()

        var pendingRecording = capture.output.prepareRecording(this, outputOptions)
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
            pendingRecording = pendingRecording.withAudioEnabled()
        }

        recordButton.text = "Stop Video"
        updateStatus("Recording video...")

        activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(this)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    recordButton.isEnabled = true
                    recordButton.text = "Stop Video"
                    updateStatus("Recording video. Tap Stop Video to finish.")
                }

                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    recordButton.isEnabled = true
                    recordButton.text = "Start Video"

                    if (event.hasError()) {
                        updateStatus("Video failed: error code ${event.error}")
                        toast("Video recording failed.")
                    } else {
                        val savedUri = event.outputResults.outputUri
                        updateStatus("Video saved: $savedUri")
                        toast("Video saved to Movies/CameraProject")
                    }
                }
            }
        }
    }

    private fun toggleTorch() {
        val currentCamera = camera
        if (currentCamera == null) {
            toast("Camera is not ready yet.")
            return
        }

        if (!currentCamera.cameraInfo.hasFlashUnit()) {
            torchOn = false
            updateCameraButtons()
            toast("This camera does not have a flash/torch.")
            return
        }

        torchOn = !torchOn
        currentCamera.cameraControl.enableTorch(torchOn)
        updateCameraButtons()
        updateStatus(if (torchOn) "Torch turned on." else "Torch turned off.")
    }

    private fun switchCamera() {
        if (activeRecording != null) {
            toast("Stop the video before switching cameras.")
            return
        }

        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        startCamera()
    }

    private fun updateCameraButtons() {
        torchButton.text = if (torchOn) "Torch On" else "Torch Off"
        switchButton.text = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
            "Use Front"
        } else {
            "Use Rear"
        }
    }

    private fun updateStatus(message: String) {
        statusText.text = message
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun timeStamp(): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
    }
}

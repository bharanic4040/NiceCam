package com.example.nicecam

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.camera.view.PreviewView
import androidx.compose.foundation.border
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SudokuBoard() {

    val board = remember {
        mutableStateListOf<MutableList<Int?>>().apply {
            repeat(9) {
                add(MutableList(9) { (1..9).random() })
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        for (row in 0 until 9) {

            Row {

                for (col in 0 until 9) {

                    Box(
                        modifier = Modifier
                            //.size(40.dp)
                            .width(40.dp)
                            .height(70.dp)
                            .border(1.dp, Color.Black)
                            .clickable {

                                val current = board[row][col]
                                board[row][col] =
                                    when (current) {
                                        null -> 1
                                        9 -> null
                                        else -> current + 1
                                    }

                            },
                        contentAlignment = Alignment.Center
                    ) {

                        Text(
                            text = board[row][col]?.toString() ?: "",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )

                    }
                }
            }
        }
    }
}

@Composable
fun RecorderScreen() {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var recording by remember { mutableStateOf<Recording?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var isRecording by remember { mutableStateOf(false) }

    val cameraProviderFuture = remember {
        ProcessCameraProvider.getInstance(context)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {

        // Tiny 1x1 preview (almost invisible)
        AndroidView(
            modifier = Modifier.size(1.dp),
            factory = { ctx ->

                val previewView = PreviewView(ctx)

                val cameraProvider = cameraProviderFuture.get()


                previewView.setBackgroundColor(android.graphics.Color.WHITE)

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(Quality.UHD)
                    )
                    .build()

                val capture = VideoCapture.withOutput(recorder)

                videoCapture = capture

                //front or back camera
                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                cameraProvider.unbindAll()

                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    capture
                )

                previewView
            }
        )

        SudokuBoard()

        // Small recording button
        Button(
            onClick = {

                val capture = videoCapture ?: return@Button

                if (!isRecording) {

                    startRecording(
                        context = context,
                        videoCapture = capture
                    ) { rec ->
                        recording = rec
                        isRecording = true
                    }

                } else {

                    recording?.stop()
                    recording = null
                    isRecording = false
                }

            },
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 30.dp)
                .width(130.dp)
                .height(40.dp)
        ) {
            Text(if (isRecording) "Sudoku..." else "Sudoku") // Removed the button text
        }

    }
}

fun startRecording(
    context: Context,
    videoCapture: VideoCapture<Recorder>,
    onStart: (Recording) -> Unit
) {

    val name = SimpleDateFormat(
        "yyyyMMdd_HHmmss",
        Locale.US
    ).format(System.currentTimeMillis())

    val contentValues = ContentValues().apply {

        put(MediaStore.MediaColumns.DISPLAY_NAME, name)

        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")

        put(
            MediaStore.Video.Media.RELATIVE_PATH,
            "Movies/MyRecorder"
        )
    }

    val mediaStoreOutput = MediaStoreOutputOptions
        .Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        )
        .setContentValues(contentValues)
        .build()

    val recorder = videoCapture.output.prepareRecording(
        context,
        mediaStoreOutput
    )

    // Safe audio permission check
    if (ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    ) {
        recorder.withAudioEnabled()
    }

    val recording = recorder.start(
        ContextCompat.getMainExecutor(context)
    ) { event ->

        when (event) {

            is VideoRecordEvent.Start -> {
                // recording started
            }

            is VideoRecordEvent.Finalize -> {
                if (!event.hasError()) {
                    println("Video saved to gallery")
                }
            }
        }
    }

    onStart(recording)
}
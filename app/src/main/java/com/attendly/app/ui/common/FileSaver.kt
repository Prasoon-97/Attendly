package com.attendly.app.ui.common

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.attendly.app.util.FileUtils
import com.attendly.app.util.toast
import java.io.File

/**
 * Returns a function that saves a private file to the phone's public storage:
 * Android 10+ → straight into Download/Attendly (or Pictures/Attendly for images),
 * Android 8–9 → system "Save as" picker.
 */
@Composable
fun rememberFileSaver(): (file: File, displayName: String, mime: String) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<File?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val file = pending
        pending = null
        if (uri != null && file != null) {
            context.toast(if (FileUtils.copyToUri(context, file, uri)) "Saved" else "Couldn't save the file")
        }
    }
    return remember(launcher) {
        { file: File, displayName: String, mime: String ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val where = FileUtils.saveToPublic(context, file, displayName, mime)
                context.toast(if (where != null) "Saved to $where" else "Couldn't save the file")
            } else {
                pending = file
                launcher.launch(displayName)
            }
        }
    }
}

package com.careerpilot

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.careerpilot.navigation.CareerPilotRoot
import com.careerpilot.ui.theme.CareerPilotTheme
import com.careerpilot.ui.theme.Ink
import com.careerpilot.workflow.TaskScheduler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var scheduler: TaskScheduler

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        runCatching { scheduler.ensureScheduled() }

        setContent {
            CareerPilotTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
                    CareerPilotRoot()
                }
            }
        }
    }
}

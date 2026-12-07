package dev.flagboot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import dev.flagboot.ui.AppViewModel
import dev.flagboot.ui.Root

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { Root(vm) }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }
}

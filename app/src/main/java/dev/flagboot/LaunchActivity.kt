package dev.flagboot

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import dev.flagboot.data.Store
import dev.flagboot.system.Roblox

class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val roblox = Roblox(this)
        val pkg = roblox.resolve(Store(this).loadSettings().target)
        if (pkg == null || !roblox.launch(pkg)) {
            val ru = resources.configuration.locales[0].language == "ru"
            Toast.makeText(this, if (ru) "Roblox не найден" else "Roblox not found", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}

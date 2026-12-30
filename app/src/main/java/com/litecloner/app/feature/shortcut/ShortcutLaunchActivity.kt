package com.litecloner.app.feature.shortcut

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.litecloner.app.LiteClonerApp
import com.litecloner.core.result.AppResult
import kotlinx.coroutines.launch

/**
 * Transparent trampoline Activity launched when tapping a pinned Home screen clone shortcut.
 */
class ShortcutLaunchActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cloneId = intent?.getStringExtra(EXTRA_CLONE_ID)
        if (cloneId.isNullOrBlank()) {
            finish()
            return
        }

        val container = (application as LiteClonerApp).container
        lifecycleScope.launch {
            val record = container.database.cloneDao().getById(cloneId)
            if (record == null) {
                Toast.makeText(this@ShortcutLaunchActivity, "Clone no longer exists.", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            val engine = container.engines[record.mode]
            val result = engine?.launch(record.cloneId)
            if (result is AppResult.Error) {
                Toast.makeText(this@ShortcutLaunchActivity, result.message, Toast.LENGTH_LONG).show()
            } else {
                // Give the target/virtual activity a brief moment to move to foreground
                kotlinx.coroutines.delay(350L)
            }
            finish()
        }
    }

    companion object {
        const val EXTRA_CLONE_ID = "extra_clone_id"
    }
}

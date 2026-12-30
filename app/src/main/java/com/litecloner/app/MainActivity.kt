package com.litecloner.app

import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.google.android.material.color.DynamicColors
import com.litecloner.app.databinding.ActivityMainBinding
import com.litecloner.app.feature.activity.ActivityFragment
import com.litecloner.app.feature.apppicker.AppPickerFragment
import com.litecloner.app.feature.home.HomeFragment
import com.litecloner.app.feature.settings.SettingsFragment

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private var currentTab: Int = TAB_HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = (application as LiteClonerApp).container.themePreferences
        if (prefs.dynamicColorEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            DynamicColors.applyToActivityIfAvailable(this)
        }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            binding.fragmentContainer.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right
            )
            binding.floatingNav.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = bars.bottom + dp(14)
            }
            insets
        }

        binding.navTabHome.setOnClickListener { selectTab(TAB_HOME) }
        binding.navTabApps.setOnClickListener { selectTab(TAB_APPS) }
        binding.navTabPrivacy.setOnClickListener { selectTab(TAB_PRIVACY) }
        binding.navTabSettings.setOnClickListener { selectTab(TAB_SETTINGS) }

        val initialTab = savedInstanceState?.getInt(KEY_TAB, TAB_HOME) ?: TAB_HOME
        selectTab(initialTab, force = true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, currentTab)
    }

    fun openAppPicker() {
        selectTab(TAB_APPS)
    }

    private fun selectTab(tab: Int, force: Boolean = false) {
        if (!force && tab == currentTab) return
        currentTab = tab

        val tag = "tab_$tab"
        val fm = supportFragmentManager
        val tx = fm.beginTransaction()

        for (i in 0..3) {
            val existing = fm.findFragmentByTag("tab_$i")
            if (existing != null && i != tab) {
                tx.hide(existing)
            }
        }

        val target = fm.findFragmentByTag(tag)
        if (target != null) {
            tx.show(target)
        } else {
            val created: Fragment = when (tab) {
                TAB_HOME -> HomeFragment()
                TAB_APPS -> AppPickerFragment()
                TAB_PRIVACY -> ActivityFragment()
                TAB_SETTINGS -> SettingsFragment()
                else -> HomeFragment()
            }
            tx.add(R.id.fragmentContainer, created, tag)
        }
        tx.commit()

        updateTabVisual(binding.navTabHome, binding.ivNavHome, binding.tvNavHome, tab == TAB_HOME)
        updateTabVisual(binding.navTabApps, binding.ivNavApps, binding.tvNavApps, tab == TAB_APPS)
        updateTabVisual(binding.navTabPrivacy, binding.ivNavPrivacy, binding.tvNavPrivacy, tab == TAB_PRIVACY)
        updateTabVisual(binding.navTabSettings, binding.ivNavSettings, binding.tvNavSettings, tab == TAB_SETTINGS)
    }

    private fun updateTabVisual(
        container: android.view.View,
        icon: android.widget.ImageView,
        label: android.widget.TextView,
        selected: Boolean
    ) {
        if (selected) {
            container.setBackgroundResource(R.drawable.bg_pill)
            container.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.pill_lavender))
            icon.imageTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.pill_lavender_text))
            label.isVisible = true
        } else {
            container.background = null
            icon.imageTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.md_on_surface_variant))
            label.isVisible = false
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val KEY_TAB = "key_tab"
        private const val TAB_HOME = 0
        private const val TAB_APPS = 1
        private const val TAB_PRIVACY = 2
        private const val TAB_SETTINGS = 3
    }
}

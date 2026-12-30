package com.litecloner.app.feature.settings

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.litecloner.app.BuildConfig
import com.litecloner.app.LiteClonerApp
import com.litecloner.app.R
import com.litecloner.app.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = (requireActivity().application as LiteClonerApp).container.themePreferences

        binding.tvAboutBody.text = getString(R.string.settings_about_body, BuildConfig.VERSION_NAME)

        when (prefs.nightMode) {
            AppCompatDelegate.MODE_NIGHT_NO -> binding.rbThemeLight.isChecked = true
            AppCompatDelegate.MODE_NIGHT_YES -> binding.rbThemeDark.isChecked = true
            else -> binding.rbThemeSystem.isChecked = true
        }

        binding.rgTheme.setOnCheckedChangeListener { _, checkedId ->
            prefs.nightMode = when (checkedId) {
                R.id.rbThemeLight -> AppCompatDelegate.MODE_NIGHT_NO
                R.id.rbThemeDark -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        }

        val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        binding.switchDynamicColor.isVisible = supportsDynamic
        if (supportsDynamic) {
            binding.switchDynamicColor.isChecked = prefs.dynamicColorEnabled
            binding.switchDynamicColor.setOnCheckedChangeListener { _, isChecked ->
                prefs.dynamicColorEnabled = isChecked
                requireActivity().recreate()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

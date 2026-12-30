package com.litecloner.app.feature.apppicker

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.litecloner.app.LiteClonerApp
import com.litecloner.app.R
import com.litecloner.app.databinding.FragmentAppPickerBinding
import com.litecloner.app.feature.modesheet.ModeSheetBottomSheet
import com.litecloner.core.model.InstalledAppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class AppPickerFragment : Fragment() {
    private var _binding: FragmentAppPickerBinding? = null
    private val binding get() = _binding!!

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(Filter.ALL)
    private val appsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private var loaded = false

    private enum class Filter { ALL, CLONED, SOCIAL, WORK }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAppPickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val container = (requireActivity().application as LiteClonerApp).container

        val adapter = AppPickerAdapter(
            iconLoader = container.iconLoader,
            scope = viewLifecycleOwner.lifecycleScope,
            onAppSelected = { app ->
                ModeSheetBottomSheet.newInstance(
                    packageName = app.packageName,
                    appName = app.appName,
                    existingCloneCount = app.existingCloneCount
                ).show(childFragmentManager, ModeSheetBottomSheet.TAG)
            }
        )

        binding.rvApps.layoutManager = LinearLayoutManager(requireContext())
        binding.rvApps.adapter = adapter
        binding.etSearch.doAfterTextChanged { text ->
            queryFlow.value = text?.toString().orEmpty().trim()
        }

        binding.chipGroupFilters.setOnCheckedStateChangeListener { _, checkedIds ->
            filterFlow.value = when (checkedIds.firstOrNull()) {
                R.id.chipCloned -> Filter.CLONED
                R.id.chipSocial -> Filter.SOCIAL
                R.id.chipWork -> Filter.WORK
                else -> Filter.ALL
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            binding.progressLoading.isVisible = true
            appsFlow.value = container.installedAppsRepository.loadLaunchableApps()
            loaded = true
            _binding?.progressLoading?.isVisible = false
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    appsFlow,
                    container.database.cloneDao().observeCloneCounts(),
                    queryFlow,
                    filterFlow
                ) { apps, counts, query, filter ->
                    val countMap = counts.associate { it.originalPackageName to it.cloneCount }
                    val q = query.lowercase()
                    apps.map { it.copy(existingCloneCount = countMap[it.packageName] ?: 0) }
                        .filter { app ->
                            val matchesSearch = q.isEmpty() ||
                                app.appName.lowercase().contains(q) ||
                                app.packageName.lowercase().contains(q)
                            val pkg = app.packageName.lowercase()
                            val matchesChip = when (filter) {
                                Filter.ALL -> true
                                Filter.CLONED -> app.existingCloneCount > 0
                                Filter.SOCIAL -> SOCIAL_KEYWORDS.any { pkg.contains(it) }
                                Filter.WORK -> WORK_KEYWORDS.any { pkg.contains(it) }
                            }
                            matchesSearch && matchesChip
                        }
                }.collect { filtered ->
                    adapter.submitList(filtered)
                    binding.appsEmptyState.isVisible = loaded && filtered.isEmpty()
                    binding.rvApps.isVisible = filtered.isNotEmpty()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private val SOCIAL_KEYWORDS = listOf(
            "whatsapp", "telegram", "instagram", "facebook", "messenger",
            "threads", "snapchat", "twitter", "tiktok", "discord", "viber", "imo", "aura"
        )
        private val WORK_KEYWORDS = listOf(
            "gmail", "outlook", "slack", "teams", "zoom", "docs", "sheets", "drive", "notion", "office", "mail"
        )
    }
}

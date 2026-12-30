package com.litecloner.app.feature.home

import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.litecloner.app.LiteClonerApp
import com.litecloner.app.MainActivity
import com.litecloner.app.R
import com.litecloner.app.databinding.FragmentHomeBinding
import com.litecloner.app.feature.shortcut.ShortcutHelper
import com.litecloner.core.model.ActivityLogEntry
import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneRecord
import com.litecloner.core.model.CloneStatus
import com.litecloner.core.result.AppResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private var manageMode = false
    private val queryFlow = MutableStateFlow("")

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val container = (requireActivity().application as LiteClonerApp).container

        val gridAdapter = CloneGridAdapter(
            iconLoader = container.iconLoader,
            scope = viewLifecycleOwner.lifecycleScope,
            onTileClick = { record -> handleLaunch(record) },
            onTileLongClick = { record -> showTileOptions(record) }
        )

        val listAdapter = CloneListAdapter(
            iconLoader = container.iconLoader,
            scope = viewLifecycleOwner.lifecycleScope,
            onLaunch = { record -> handleLaunch(record) },
            onDelete = { record -> confirmDelete(record) },
            onRegenerateId = { record -> handleRegenerateId(record) }
        )

        fun applyLayoutMode() {
            if (manageMode) {
                binding.rvClones.layoutManager = LinearLayoutManager(requireContext())
                binding.rvClones.adapter = listAdapter
                binding.btnManageToggle.text = "Grid"
            } else {
                binding.rvClones.layoutManager = GridLayoutManager(requireContext(), 4)
                binding.rvClones.adapter = gridAdapter
                binding.btnManageToggle.text = "Manage"
            }
        }
        applyLayoutMode()

        updateStorageCard()

        binding.btnTopAdd.setOnClickListener { (activity as? MainActivity)?.openAppPicker() }
        binding.fabCreateClone.setOnClickListener { (activity as? MainActivity)?.openAppPicker() }
        binding.btnManageToggle.setOnClickListener {
            manageMode = !manageMode
            applyLayoutMode()
        }
        binding.etHomeSearch.doAfterTextChanged { text ->
            queryFlow.value = text?.toString().orEmpty().trim().lowercase()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    container.database.cloneDao().observeAll(),
                    queryFlow
                ) { clones, q ->
                    clones to clones.filter {
                        q.isEmpty() ||
                            it.displayLabel.lowercase().contains(q) ||
                            it.originalPackageName.lowercase().contains(q)
                    }
                }.collect { (allClones, filtered) ->
                    gridAdapter.submitList(filtered)
                    listAdapter.submitList(filtered)

                    val hasAny = allClones.isNotEmpty()
                    binding.emptyState.isVisible = !hasAny
                    binding.etHomeSearch.isVisible = hasAny
                    binding.cardStatus.isVisible = hasAny
                    binding.sectionRow.isVisible = hasAny
                    binding.rvClones.isVisible = hasAny

                    binding.tvCloneCount.text = when (allClones.size) {
                        1 -> "1 copy"
                        else -> "${allClones.size} copies"
                    }
                }
            }
        }
    }

    private fun updateStorageCard() {
        viewLifecycleOwner.lifecycleScope.launch {
            val pct = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val stat = StatFs(Environment.getDataDirectory().path)
                    val total = stat.totalBytes.coerceAtLeast(1L)
                    val used = (total - stat.availableBytes).coerceAtLeast(0L)
                    ((used * 100L) / total).toInt().coerceIn(0, 100)
                }.getOrDefault(0)
            }
            _binding?.let { b ->
                b.progressStorage.progress = pct
                b.tvStoragePercent.text = "$pct% of phone used"
            }
        }
    }

    private fun showTileOptions(record: CloneRecord) {
        val options = mutableListOf("Open copy", "Add to Home screen")
        if (record.mode == CloneMode.VIRTUAL && !record.androidId.isNullOrBlank()) {
            options.add("New ANDROID_ID")
        }
        options.add("Delete copy")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("${record.displayLabel} (${record.mode.displayName})")
            .setItems(options.toTypedArray()) { _, which ->
                when (options[which]) {
                    "Open copy" -> handleLaunch(record)
                    "Add to Home screen" -> handlePinShortcut(record)
                    "New ANDROID_ID" -> handleRegenerateId(record)
                    "Delete copy" -> confirmDelete(record)
                }
            }
            .show()
    }

    private fun handlePinShortcut(record: CloneRecord) {
        val container = (requireActivity().application as LiteClonerApp).container
        viewLifecycleOwner.lifecycleScope.launch {
            val icon = container.iconLoader.load(record.originalPackageName)
            val requested = ShortcutHelper.requestPinShortcut(requireContext(), record, icon)
            if (!requested) {
                Snackbar.make(
                    binding.root,
                    "Your launcher does not support pinned Home screen shortcuts.",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun handleRegenerateId(record: CloneRecord) {
        val container = (requireActivity().application as LiteClonerApp).container
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = container.virtualEngine.regenerateAndroidId(record.cloneId)) {
                is AppResult.Success -> {
                    container.database.activityLogDao().insert(
                        ActivityLogEntry(
                            cloneId = record.cloneId,
                            mode = record.mode,
                            action = "REGENERATE_ID",
                            outcome = "SUCCESS",
                            message = "${record.displayLabel} new ANDROID_ID: ${result.data}",
                            timestampEpochMs = System.currentTimeMillis()
                        )
                    )
                    Snackbar.make(binding.root, "New ANDROID_ID: ${result.data}", Snackbar.LENGTH_LONG).show()
                }
                is AppResult.Error -> {
                    Snackbar.make(binding.root, result.message, Snackbar.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun handleLaunch(record: CloneRecord) {
        if (record.status == CloneStatus.PENDING_USER_ACTION || record.status == CloneStatus.CREATING) {
            Snackbar.make(binding.root, "${record.displayLabel} is still installing…", Snackbar.LENGTH_SHORT).show()
            return
        }
        val container = (requireActivity().application as LiteClonerApp).container
        val engine = container.engines[record.mode] ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val result = engine.launch(record.cloneId)
            if (result is AppResult.Error) {
                Snackbar.make(binding.root, result.message, Snackbar.LENGTH_LONG).show()
                container.database.activityLogDao().insert(
                    ActivityLogEntry(
                        cloneId = record.cloneId,
                        mode = record.mode,
                        action = "LAUNCH",
                        outcome = "FAILED",
                        message = result.message,
                        timestampEpochMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private fun confirmDelete(record: CloneRecord) {
        val extraHint = when (record.mode) {
            CloneMode.WORK_PROFILE ->
                "\n\nTo uninstall the copy inside your Work Profile, remove it from Android Settings > Work profile apps."
            CloneMode.REPACKAGE ->
                "\n\nThis removes the record from LiteCloner only. Uninstall the clone app from Android Settings if desired."
            CloneMode.VIRTUAL ->
                "\n\nThis stops and removes the virtual slot. Your original app is untouched."
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Remove copy?")
            .setMessage("Remove \"${record.displayLabel}\"? Original app and data are never deleted.$extraHint")
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                val container = (requireActivity().application as LiteClonerApp).container
                val engine = container.engines[record.mode]
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = engine?.delete(record.cloneId)
                    if (result is AppResult.Error) {
                        Snackbar.make(binding.root, result.message, Snackbar.LENGTH_LONG).show()
                    } else {
                        container.database.cloneDao().deleteById(record.cloneId)
                        container.database.activityLogDao().insert(
                            ActivityLogEntry(
                                cloneId = record.cloneId,
                                mode = record.mode,
                                action = "DELETE_RECORD",
                                outcome = "SUCCESS",
                                message = "Removed ${record.displayLabel}.",
                                timestampEpochMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

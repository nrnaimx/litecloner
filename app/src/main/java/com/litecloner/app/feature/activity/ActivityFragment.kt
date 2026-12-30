package com.litecloner.app.feature.activity

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import com.litecloner.app.LiteClonerApp
import com.litecloner.app.R
import com.litecloner.app.databinding.FragmentActivityBinding
import kotlinx.coroutines.launch

class ActivityFragment : Fragment() {
    private var _binding: FragmentActivityBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentActivityBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val container = (requireActivity().application as LiteClonerApp).container
        val adapter = ActivityLogAdapter()

        val snapshot = container.environmentInspector.inspect(
            workProfileEngineImplemented = true,
            repackageEngineImplemented = true,
            virtualEngineImplemented = true
        )
        val managedLabel = if (snapshot.supportsManagedUsersFeature) "yes" else "no"
        val profileOwnerLabel = when {
            snapshot.isCurrentAppProfileOwner -> "LiteCloner"
            snapshot.hasExistingWorkProfile -> "another app"
            else -> "none"
        }
        binding.tvDiagnosticsSummary.text =
            "Android ${Build.VERSION.RELEASE ?: "?"} (API ${Build.VERSION.SDK_INT}) • " +
                "${snapshot.availableStorageMb} MB free • " +
                "Managed users: $managedLabel • Work profile owner: $profileOwnerLabel • Offline-only"
        binding.rvLogs.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLogs.adapter = adapter

        binding.btnClearLogs.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                container.database.activityLogDao().clearAll()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.database.activityLogDao().observeRecent().collect { logs ->
                    adapter.submitList(logs)
                    binding.tvLogsEmpty.isVisible = logs.isEmpty()
                    binding.rvLogs.isVisible = logs.isNotEmpty()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

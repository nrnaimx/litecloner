package com.litecloner.app.feature.modesheet

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.litecloner.app.LiteClonerApp
import com.litecloner.app.databinding.BottomSheetModeBinding
import com.litecloner.core.common.IdGenerator
import com.litecloner.core.model.ActivityLogEntry
import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneRequest
import com.litecloner.core.result.CapabilityStatus
import com.litecloner.core.result.CloneOperationEvent
import kotlinx.coroutines.launch

class ModeSheetBottomSheet : BottomSheetDialogFragment() {
    private var _binding: BottomSheetModeBinding? = null
    private val binding get() = _binding!!

    private val provisionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val app = activity?.application as? LiteClonerApp ?: return@registerForActivityResult
        val outcome = if (result.resultCode == Activity.RESULT_OK) "SUCCESS" else "CANCELLED"
        val message = if (result.resultCode == Activity.RESULT_OK) {
            "Work Profile provisioning finished. Wait a moment for Android to enable it, then try cloning again."
        } else {
            "Work Profile provisioning was cancelled or blocked by device policy."
        }
        lifecycleScope.launch {
            app.container.database.activityLogDao().insert(
                ActivityLogEntry(
                    mode = CloneMode.WORK_PROFILE,
                    action = "PROVISION_WORK_PROFILE",
                    outcome = outcome,
                    message = message,
                    timestampEpochMs = System.currentTimeMillis()
                )
            )
            if (isAdded) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Work Profile setup — $outcome")
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetModeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val packageName = requireArguments().getString(ARG_PACKAGE_NAME).orEmpty()
        val appName = requireArguments().getString(ARG_APP_NAME).orEmpty()
        val existingCount = requireArguments().getInt(ARG_CLONE_COUNT, 0)

        binding.tvSheetTitle.text = "New copy of $appName"
        binding.tvCopyBadgeNum.text = "${existingCount + 2}"
        binding.tvSelectedApp.text = "It will be copy ${existingCount + 2}"

        binding.tvWorkProfileLimit.text = CloneMode.WORK_PROFILE.oneLineLimitation
        binding.tvRepackageLimit.text = CloneMode.REPACKAGE.oneLineLimitation
        binding.tvVirtualLimit.text = CloneMode.VIRTUAL.oneLineLimitation

        binding.cardWorkProfile.setOnClickListener {
            handleWorkProfileSelected(appName, packageName)
        }
        binding.cardRepackage.setOnClickListener {
            handleRepackageSelected(appName, packageName)
        }
        binding.cardVirtual.setOnClickListener {
            handleVirtualSelected(appName, packageName)
        }
    }

    private fun handleWorkProfileSelected(appName: String, packageName: String) {
        val container = (requireActivity().application as LiteClonerApp).container
        val wpEngine = container.workProfileEngine

        lifecycleScope.launch {
            val capability = wpEngine.isSupported(packageName)
            container.database.activityLogDao().insert(
                ActivityLogEntry(
                    mode = CloneMode.WORK_PROFILE,
                    action = "CAPABILITY_CHECK",
                    outcome = capability.status.name,
                    message = "$appName ($packageName): ${capability.summary} — ${capability.details}",
                    timestampEpochMs = System.currentTimeMillis()
                )
            )
            if (!isAdded) return@launch

            when (capability.status) {
                CapabilityStatus.SUPPORTED_WITH_USER_ACTION -> {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle(capability.summary)
                        .setMessage(capability.details)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton("Set up Work Profile") { _, _ ->
                            runCatching {
                                provisionLauncher.launch(wpEngine.buildProvisioningIntent())
                            }.onFailure { error ->
                                MaterialAlertDialogBuilder(requireContext())
                                    .setTitle("Provisioning failed")
                                    .setMessage(error.message ?: "Unable to open Work Profile setup.")
                                    .setPositiveButton(android.R.string.ok, null)
                                    .show()
                            }
                        }
                        .show()
                }

                CapabilityStatus.SUPPORTED -> {
                    val nextIndex = container.database.cloneDao().maxInstanceIndex(packageName) + 1
                    val request = CloneRequest(
                        originalPackageName = packageName,
                        originalAppName = appName,
                        desiredDisplayLabel = IdGenerator.buildDefaultLabel(appName, nextIndex),
                        instanceIndex = nextIndex,
                        mode = CloneMode.WORK_PROFILE
                    )
                    wpEngine.create(request).collect { event ->
                        when (event) {
                            is CloneOperationEvent.Progress -> Unit
                            is CloneOperationEvent.PendingUserAction -> showDialog(
                                "User action needed",
                                event.message
                            )
                            is CloneOperationEvent.Completed -> {
                                container.database.activityLogDao().insert(
                                    ActivityLogEntry(
                                        cloneId = event.cloneId,
                                        mode = CloneMode.WORK_PROFILE,
                                        action = "CREATE_CLONE",
                                        outcome = "SUCCESS",
                                        message = event.message,
                                        timestampEpochMs = System.currentTimeMillis()
                                    )
                                )
                                showDialog("Clone created", event.message)
                            }
                            is CloneOperationEvent.Failed -> {
                                container.database.activityLogDao().insert(
                                    ActivityLogEntry(
                                        mode = CloneMode.WORK_PROFILE,
                                        action = "CREATE_CLONE",
                                        outcome = "FAILED",
                                        message = event.message,
                                        timestampEpochMs = System.currentTimeMillis()
                                    )
                                )
                                showDialog("Could not clone app", event.message)
                            }
                        }
                    }
                }

                else -> {
                    val alternativesText = if (capability.suggestedAlternatives.isNotEmpty()) {
                        "\n\nSuggested alternatives: " +
                            capability.suggestedAlternatives.joinToString(", ") { it.displayName }
                    } else {
                        ""
                    }
                    showDialog(
                        "Work Profile — ${capability.summary}",
                        capability.details + alternativesText
                    )
                }
            }
        }
    }

    private fun handleRepackageSelected(appName: String, packageName: String) {
        val container = (requireActivity().application as LiteClonerApp).container
        val repackageEngine = container.repackageEngine

        lifecycleScope.launch {
            val capability = repackageEngine.isSupported(packageName)
            if (capability.status == CapabilityStatus.NOT_SUPPORTED ||
                capability.status == CapabilityStatus.REQUIRES_CONFIGURATION ||
                capability.status == CapabilityStatus.FAILED
            ) {
                showDialog("Repackage — ${capability.summary}", capability.details)
                return@launch
            }

            if (!isAdded) return@launch
            val nextIndex = findNextFreeCloneIndex(
                packageName = packageName,
                dbMax = container.database.cloneDao().maxInstanceIndex(packageName)
            )
            val defaultLabel = IdGenerator.buildDefaultLabel(appName, nextIndex)
            val suffix = IdGenerator.buildPackageSuffix(nextIndex)
            val targetPkg = "$packageName.$suffix"

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Create Repackaged Clone")
                .setMessage(
                    "Clone \"$appName\" as \"$defaultLabel\" ($targetPkg).\n\n" +
                        "Warning: Independently signed variant with a unique key. " +
                        "Google Sign-In, push notifications, Play Integrity, banking, and some games may break. " +
                        "Only clone apps you have the right to copy for personal use."
                )
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Repackage & Install") { dialog, _ ->
                    dialog.dismiss()
                    // Disable cards to prevent double-tapping while repackaging runs
                    binding.cardWorkProfile.isEnabled = false
                    binding.cardRepackage.isEnabled = false
                    binding.cardVirtual.isEnabled = false
                    binding.tvSelectedApp.text = "Repackaging $defaultLabel…"

                    lifecycleScope.launch {
                        val request = CloneRequest(
                            originalPackageName = packageName,
                            originalAppName = appName,
                            desiredDisplayLabel = defaultLabel,
                            instanceIndex = nextIndex,
                            mode = CloneMode.REPACKAGE,
                            customPackageSuffix = suffix
                        )
                        repackageEngine.create(request).collect { event ->
                            when (event) {
                                is CloneOperationEvent.Progress -> {
                                    _binding?.tvSelectedApp?.text = "${event.percent}% — ${event.message}"
                                }
                                is CloneOperationEvent.PendingUserAction -> {
                                    // Dismiss sheet cleanly so Android's system Install prompt is unobstructed
                                    if (isAdded) dismissAllowingStateLoss()
                                }
                                is CloneOperationEvent.Completed -> {
                                    if (isAdded) {
                                        showDialog("Clone created", event.message)
                                    }
                                }
                                is CloneOperationEvent.Failed -> {
                                    _binding?.cardWorkProfile?.isEnabled = true
                                    _binding?.cardRepackage?.isEnabled = true
                                    _binding?.cardVirtual?.isEnabled = true
                                    showDialog("Repackage failed", event.message)
                                }
                            }
                        }
                    }
                }
                .show()
        }
    }

    private fun findNextFreeCloneIndex(packageName: String, dbMax: Int): Int {
        val pm = requireContext().packageManager
        var candidate = dbMax + 1
        while (candidate < dbMax + 50) {
            val targetPkg = "$packageName.${IdGenerator.buildPackageSuffix(candidate)}"
            val alreadyInstalled = runCatching {
                pm.getPackageInfo(targetPkg, 0)
                true
            }.getOrDefault(false)
            if (!alreadyInstalled) return candidate
            candidate++
        }
        return candidate
    }

    private fun handleVirtualSelected(appName: String, packageName: String) {
        val container = (requireActivity().application as LiteClonerApp).container
        val virtualEngine = container.virtualEngine

        lifecycleScope.launch {
            val capability = virtualEngine.isSupported(packageName)
            if (capability.status == CapabilityStatus.NOT_SUPPORTED ||
                capability.status == CapabilityStatus.REQUIRES_CONFIGURATION ||
                capability.status == CapabilityStatus.FAILED
            ) {
                showDialog("Virtual — ${capability.summary}", capability.details)
                return@launch
            }

            if (!isAdded) return@launch
            val nextIndex = container.database.cloneDao().maxInstanceIndex(packageName) + 1
            val defaultLabel = IdGenerator.buildDefaultLabel(appName, nextIndex)

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Create Virtual Clone")
                .setMessage(
                    "Clone \"$appName\" as \"$defaultLabel\" inside an isolated virtual slot with its own random 16-hex ANDROID_ID.\n\n" +
                        "Warning: Mode A runs inside LiteCloner and shares its permissions. Avoid banking or sensitive accounts."
                )
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Create Clone") { dialog, _ ->
                    dialog.dismiss()
                    binding.cardWorkProfile.isEnabled = false
                    binding.cardRepackage.isEnabled = false
                    binding.cardVirtual.isEnabled = false
                    binding.tvSelectedApp.text = "Creating $defaultLabel…"

                    lifecycleScope.launch {
                        val request = CloneRequest(
                            originalPackageName = packageName,
                            originalAppName = appName,
                            desiredDisplayLabel = defaultLabel,
                            instanceIndex = nextIndex,
                            mode = CloneMode.VIRTUAL
                        )
                        virtualEngine.create(request).collect { event ->
                            when (event) {
                                is CloneOperationEvent.Progress -> {
                                    _binding?.tvSelectedApp?.text = "${event.percent}% — ${event.message}"
                                }
                                is CloneOperationEvent.PendingUserAction -> showDialog(
                                    "Action required",
                                    event.message
                                )
                                is CloneOperationEvent.Completed -> {
                                    container.database.activityLogDao().insert(
                                        ActivityLogEntry(
                                            cloneId = event.cloneId,
                                            mode = CloneMode.VIRTUAL,
                                            action = "CREATE_CLONE",
                                            outcome = "SUCCESS",
                                            message = event.message,
                                            timestampEpochMs = System.currentTimeMillis()
                                        )
                                    )
                                    if (isAdded) {
                                        val ctx = requireContext()
                                        val createdRecord = container.database.cloneDao().getById(event.cloneId)
                                        MaterialAlertDialogBuilder(ctx)
                                            .setTitle("Virtual clone ready")
                                            .setMessage(event.message)
                                            .setNeutralButton("Add to Home") { _, _ ->
                                                if (createdRecord != null) {
                                                    lifecycleScope.launch {
                                                        val icon = container.iconLoader.load(createdRecord.originalPackageName)
                                                        com.litecloner.app.feature.shortcut.ShortcutHelper.requestPinShortcut(
                                                            ctx.applicationContext,
                                                            createdRecord,
                                                            icon
                                                        )
                                                    }
                                                }
                                            }
                                            .setPositiveButton("Done", null)
                                            .show()
                                        dismissAllowingStateLoss()
                                    }
                                }
                                is CloneOperationEvent.Failed -> {
                                    _binding?.cardWorkProfile?.isEnabled = true
                                    _binding?.cardRepackage?.isEnabled = true
                                    _binding?.cardVirtual?.isEnabled = true
                                    container.database.activityLogDao().insert(
                                        ActivityLogEntry(
                                            mode = CloneMode.VIRTUAL,
                                            action = "CREATE_CLONE",
                                            outcome = "FAILED",
                                            message = event.message,
                                            timestampEpochMs = System.currentTimeMillis()
                                        )
                                    )
                                    showDialog("Virtual clone failed", event.message)
                                }
                            }
                        }
                    }
                }
                .show()
        }
    }

    private fun reportCapabilityStatus(mode: CloneMode, appName: String, packageName: String) {
        val container = (requireActivity().application as LiteClonerApp).container
        lifecycleScope.launch {
            val existingInMode = container.database.cloneDao()
                .countForPackageAndMode(packageName, mode)
            val snapshot = container.environmentInspector.inspect(
                workProfileEngineImplemented = true,
                repackageEngineImplemented = true
            )
            val capability = container.capabilityEngine.evaluate(
                mode = mode,
                snapshot = snapshot,
                existingClonesInModeForPackage = existingInMode
            )
            container.database.activityLogDao().insert(
                ActivityLogEntry(
                    mode = mode,
                    action = "CAPABILITY_CHECK",
                    outcome = capability.status.name,
                    message = "$appName ($packageName): ${capability.summary} — ${capability.details}",
                    timestampEpochMs = System.currentTimeMillis()
                )
            )
            val alternativesText = if (capability.suggestedAlternatives.isNotEmpty()) {
                "\n\nSuggested alternatives: " +
                    capability.suggestedAlternatives.joinToString(", ") { it.displayName }
            } else {
                ""
            }
            showDialog(
                "${mode.displayName} — ${capability.summary}",
                capability.details + alternativesText
            )
        }
    }

    private fun showDialog(title: String, message: String) {
        if (!isAdded) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "ModeSheetBottomSheet"
        private const val ARG_PACKAGE_NAME = "arg_package_name"
        private const val ARG_APP_NAME = "arg_app_name"
        private const val ARG_CLONE_COUNT = "arg_clone_count"

        fun newInstance(packageName: String, appName: String, existingCloneCount: Int) =
            ModeSheetBottomSheet().apply {
                arguments = bundleOf(
                    ARG_PACKAGE_NAME to packageName,
                    ARG_APP_NAME to appName,
                    ARG_CLONE_COUNT to existingCloneCount
                )
            }
    }
}

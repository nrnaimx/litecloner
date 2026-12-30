package com.litecloner.app.feature.home

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.litecloner.app.R
import com.litecloner.app.data.AppIconLoader
import com.litecloner.app.databinding.ItemCloneBinding
import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneRecord
import com.litecloner.core.model.CloneStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CloneListAdapter(
    private val iconLoader: AppIconLoader,
    private val scope: CoroutineScope,
    private val onLaunch: (CloneRecord) -> Unit,
    private val onDelete: (CloneRecord) -> Unit,
    private val onRegenerateId: (CloneRecord) -> Unit
) : ListAdapter<CloneRecord, CloneListAdapter.CloneViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CloneViewHolder {
        val binding = ItemCloneBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CloneViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CloneViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: CloneViewHolder) {
        super.onViewRecycled(holder)
        holder.clearIconJob()
    }

    inner class CloneViewHolder(
        private val binding: ItemCloneBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        private var iconJob: Job? = null

        fun bind(record: CloneRecord) {
            val ctx = binding.root.context
            binding.tvLabel.text = record.displayLabel
            binding.tvPackage.text = record.targetPackageName ?: record.originalPackageName

            // Mode pill styling
            val (modeFg, modeBg) = when (record.mode) {
                CloneMode.VIRTUAL -> R.color.badge_virtual to R.color.badge_virtual_bg
                CloneMode.REPACKAGE -> R.color.badge_repackage to R.color.badge_repackage_bg
                CloneMode.WORK_PROFILE -> R.color.badge_workprofile to R.color.badge_workprofile_bg
            }
            binding.tvModeBadge.text = record.mode.displayName.uppercase()
            binding.tvModeBadge.setTextColor(ContextCompat.getColor(ctx, modeFg))
            binding.tvModeBadge.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, modeBg))

            // Status pill styling
            val (statusText, statusFg, statusBg) = when (record.status) {
                CloneStatus.INSTALLED -> Triple("INSTALLED", R.color.status_success, R.color.status_success_bg)
                CloneStatus.PENDING_USER_ACTION -> Triple("INSTALLING", R.color.status_pending, R.color.status_pending_bg)
                CloneStatus.CREATING -> Triple("CREATING", R.color.status_pending, R.color.status_pending_bg)
                CloneStatus.NEEDS_SETUP -> Triple("NEEDS SETUP", R.color.status_pending, R.color.status_pending_bg)
                CloneStatus.FAILED -> Triple("FAILED", R.color.status_error, R.color.status_error_bg)
                CloneStatus.REMOVED -> Triple("REMOVED", R.color.md_on_surface_variant, R.color.md_surface_variant)
            }
            binding.tvStatusBadge.text = statusText
            binding.tvStatusBadge.setTextColor(ContextCompat.getColor(ctx, statusFg))
            binding.tvStatusBadge.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, statusBg))

            // Disable Launch while installation is still pending user approval / processing
            val isInstalling = record.status == CloneStatus.PENDING_USER_ACTION ||
                record.status == CloneStatus.CREATING
            binding.btnLaunch.isEnabled = !isInstalling
            binding.btnLaunch.alpha = if (isInstalling) 0.55f else 1.0f
            binding.btnLaunch.text = if (isInstalling) "Installing…" else ctx.getString(R.string.action_launch)

            clearIconJob()
            val cached = iconLoader.getCached(record.originalPackageName)
            if (cached != null) {
                binding.ivIcon.setImageDrawable(cached)
            } else {
                binding.ivIcon.setImageResource(R.drawable.ic_launcher_placeholder)
                iconJob = scope.launch {
                    val drawable = iconLoader.load(record.originalPackageName)
                    if (drawable != null && bindingAdapterPosition != RecyclerView.NO_POSITION) {
                        binding.ivIcon.setImageDrawable(drawable)
                    }
                }
            }

            val showVirtualId = record.mode == CloneMode.VIRTUAL && !record.androidId.isNullOrBlank()
            binding.tvAndroidId.isVisible = showVirtualId
            binding.btnRegenerateId.isVisible = showVirtualId
            if (showVirtualId) {
                binding.tvAndroidId.text = "ANDROID_ID: ${record.androidId}  •  Slot #${record.virtualUserId ?: "?"}"
            }

            binding.btnLaunch.setOnClickListener { onLaunch(record) }
            binding.btnDelete.setOnClickListener { onDelete(record) }
            binding.btnRegenerateId.setOnClickListener { onRegenerateId(record) }
        }

        fun clearIconJob() {
            iconJob?.cancel()
            iconJob = null
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CloneRecord>() {
        override fun areItemsTheSame(oldItem: CloneRecord, newItem: CloneRecord): Boolean =
            oldItem.cloneId == newItem.cloneId

        override fun areContentsTheSame(oldItem: CloneRecord, newItem: CloneRecord): Boolean =
            oldItem == newItem
    }
}

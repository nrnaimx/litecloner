package com.litecloner.app.feature.apppicker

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
import com.litecloner.app.databinding.ItemInstalledAppBinding
import com.litecloner.core.model.InstalledAppInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class AppPickerAdapter(
    private val iconLoader: AppIconLoader,
    private val scope: CoroutineScope,
    private val onAppSelected: (InstalledAppInfo) -> Unit
) : ListAdapter<InstalledAppInfo, AppPickerAdapter.AppViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemInstalledAppBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: AppViewHolder) {
        super.onViewRecycled(holder)
        holder.clearIconJob()
    }

    inner class AppViewHolder(
        private val binding: ItemInstalledAppBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        private var iconJob: Job? = null

        fun bind(app: InstalledAppInfo) {
            val ctx = binding.root.context
            binding.tvAppName.text = app.appName
            binding.tvPackageName.text = app.packageName

            val hasClones = app.existingCloneCount > 0
            binding.tvExistingClones.isVisible = hasClones
            if (hasClones) {
                binding.tvExistingClones.text = if (app.existingCloneCount == 1) {
                    "✓ 1 copy"
                } else {
                    "✓ ${app.existingCloneCount} copies"
                }
                binding.btnClonePill.text = "+ Clone again"
                binding.btnClonePill.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.md_primary))
                binding.btnClonePill.setTextColor(ContextCompat.getColor(ctx, R.color.md_on_primary))
            } else {
                binding.btnClonePill.text = "Clone"
                binding.btnClonePill.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.pill_lavender))
                binding.btnClonePill.setTextColor(ContextCompat.getColor(ctx, R.color.pill_lavender_text))
            }

            clearIconJob()
            val cached = iconLoader.getCached(app.packageName)
            if (cached != null) {
                binding.ivAppIcon.setImageDrawable(cached)
            } else {
                binding.ivAppIcon.setImageResource(R.drawable.ic_launcher_placeholder)
                iconJob = scope.launch {
                    val drawable = iconLoader.load(app.packageName)
                    if (drawable != null && bindingAdapterPosition != RecyclerView.NO_POSITION) {
                        binding.ivAppIcon.setImageDrawable(drawable)
                    }
                }
            }

            binding.root.setOnClickListener { onAppSelected(app) }
            binding.btnClonePill.setOnClickListener { onAppSelected(app) }
        }

        fun clearIconJob() {
            iconJob?.cancel()
            iconJob = null
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<InstalledAppInfo>() {
        override fun areItemsTheSame(oldItem: InstalledAppInfo, newItem: InstalledAppInfo): Boolean =
            oldItem.packageName == newItem.packageName

        override fun areContentsTheSame(oldItem: InstalledAppInfo, newItem: InstalledAppInfo): Boolean =
            oldItem == newItem
    }
}

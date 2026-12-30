package com.litecloner.app.feature.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.litecloner.app.R
import com.litecloner.app.data.AppIconLoader
import com.litecloner.app.databinding.ItemCloneGridBinding
import com.litecloner.core.model.CloneRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CloneGridAdapter(
    private val iconLoader: AppIconLoader,
    private val scope: CoroutineScope,
    private val onTileClick: (CloneRecord) -> Unit,
    private val onTileLongClick: (CloneRecord) -> Unit
) : ListAdapter<CloneRecord, CloneGridAdapter.GridViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GridViewHolder {
        val binding = ItemCloneGridBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return GridViewHolder(binding)
    }

    override fun onBindViewHolder(holder: GridViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: GridViewHolder) {
        super.onViewRecycled(holder)
        holder.clearIconJob()
    }

    inner class GridViewHolder(
        private val binding: ItemCloneGridBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        private var iconJob: Job? = null

        fun bind(record: CloneRecord) {
            binding.tvGridLabel.text = record.displayLabel
            binding.tvInstanceBadge.text = "${record.instanceIndex + 1}"

            clearIconJob()
            val cached = iconLoader.getCached(record.originalPackageName)
            if (cached != null) {
                binding.ivGridIcon.setImageDrawable(cached)
            } else {
                binding.ivGridIcon.setImageResource(R.drawable.ic_launcher_placeholder)
                iconJob = scope.launch {
                    val drawable = iconLoader.load(record.originalPackageName)
                    if (drawable != null && bindingAdapterPosition != RecyclerView.NO_POSITION) {
                        binding.ivGridIcon.setImageDrawable(drawable)
                    }
                }
            }

            binding.root.setOnClickListener { onTileClick(record) }
            binding.root.setOnLongClickListener {
                onTileLongClick(record)
                true
            }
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

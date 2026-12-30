package com.litecloner.app.feature.activity

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.litecloner.app.R
import com.litecloner.app.databinding.ItemActivityLogBinding
import com.litecloner.core.model.ActivityLogEntry
import java.text.DateFormat
import java.util.Date

class ActivityLogAdapter :
    ListAdapter<ActivityLogEntry, ActivityLogAdapter.LogViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LogViewHolder {
        val binding = ItemActivityLogBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return LogViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LogViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class LogViewHolder(
        private val binding: ItemActivityLogBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(entry: ActivityLogEntry) {
            val ctx = binding.root.context
            val modeLabel = entry.mode?.displayName?.let { " • $it" }.orEmpty()
            binding.tvLogHeader.text = "${entry.action}$modeLabel"
            binding.tvLogOutcome.text = entry.outcome

            val (fg, bg) = when (entry.outcome.uppercase()) {
                "SUCCESS" -> R.color.status_success to R.color.status_success_bg
                "FAILED" -> R.color.status_error to R.color.status_error_bg
                else -> R.color.status_pending to R.color.status_pending_bg
            }
            binding.tvLogOutcome.setTextColor(ContextCompat.getColor(ctx, fg))
            binding.tvLogOutcome.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, bg))

            binding.tvLogMessage.text = entry.message
            binding.tvLogTime.text = DateFormat.getDateTimeInstance(
                DateFormat.SHORT,
                DateFormat.MEDIUM
            ).format(Date(entry.timestampEpochMs))
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ActivityLogEntry>() {
        override fun areItemsTheSame(oldItem: ActivityLogEntry, newItem: ActivityLogEntry): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: ActivityLogEntry, newItem: ActivityLogEntry): Boolean =
            oldItem == newItem
    }
}

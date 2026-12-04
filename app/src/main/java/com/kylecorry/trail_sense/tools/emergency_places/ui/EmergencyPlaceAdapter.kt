package com.kylecorry.trail_sense.tools.emergency_places.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.kylecorry.trail_sense.databinding.ItemEmergencyPlaceBinding
import com.kylecorry.trail_sense.tools.emergency_places.domain.NearbyEmergencyPlace

class EmergencyPlaceAdapter(
    private val onClick: (View, NearbyEmergencyPlace) -> Unit
) : ListAdapter<NearbyEmergencyPlace, EmergencyPlaceAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemEmergencyPlaceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(
        private val binding: ItemEmergencyPlaceBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(nearby: NearbyEmergencyPlace) {
            EmergencyPlaceItemBinder.bind(binding, nearby.place, nearby)
            binding.root.setOnClickListener { onClick(it, nearby) }
        }
    }

    object DiffCallback : DiffUtil.ItemCallback<NearbyEmergencyPlace>() {
        override fun areItemsTheSame(
            oldItem: NearbyEmergencyPlace,
            newItem: NearbyEmergencyPlace
        ): Boolean {
            return oldItem.place.id == newItem.place.id
        }

        override fun areContentsTheSame(
            oldItem: NearbyEmergencyPlace,
            newItem: NearbyEmergencyPlace
        ): Boolean {
            return oldItem == newItem
        }
    }
}

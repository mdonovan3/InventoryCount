package com.lhrc.inventorycount.ui.restaurant

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.lhrc.inventorycount.config.RestaurantConfig
import com.lhrc.inventorycount.databinding.ItemRestaurantBinding

class RestaurantAdapter(
    private val items: List<RestaurantConfig>,
    private val onClick: (RestaurantConfig) -> Unit
) : RecyclerView.Adapter<RestaurantAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemRestaurantBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemRestaurantBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val config = items[position]
        holder.binding.textName.text = config.displayName
        holder.binding.cardView.setCardBackgroundColor(Color.parseColor(config.theme.titleBar))
        holder.binding.root.setOnClickListener { onClick(config) }
    }
}

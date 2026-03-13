package com.lhrc.inventorycount.ui.restaurant

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.lhrc.inventorycount.databinding.ItemRestaurantBinding
import com.lhrc.inventorycount.db.RestaurantDb

class RestaurantAdapter(
    private val items: List<RestaurantDb>,
    private val onClick: (RestaurantDb) -> Unit
) : RecyclerView.Adapter<RestaurantAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemRestaurantBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRestaurantBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val r = items[position]
        holder.binding.textName.text = r.name
        holder.binding.cardView.setCardBackgroundColor(Color.parseColor(r.themeColor))
        holder.binding.root.setOnClickListener { onClick(r) }
    }

    override fun getItemCount() = items.size
}

package com.lhrc.inventorycount.ui.restaurant

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.lhrc.inventorycount.databinding.ActivityRestaurantSelectBinding
import com.lhrc.inventorycount.db.DbConfig

class RestaurantSelectActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRestaurantSelectBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DbConfig.load(this)

        binding = ActivityRestaurantSelectBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val restaurants = DbConfig.databases.values.toList()
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = RestaurantAdapter(restaurants) { restaurant ->
            // TODO: open inventory screen for selected restaurant
        }
    }
}

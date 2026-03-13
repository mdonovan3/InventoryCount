package com.lhrc.inventorycount.ui.restaurant

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.lhrc.inventorycount.config.RestaurantRegistry
import com.lhrc.inventorycount.databinding.ActivityRestaurantSelectBinding
import com.lhrc.inventorycount.db.DbConfig
import com.lhrc.inventorycount.ui.login.LoginActivity

class RestaurantSelectActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRestaurantSelectBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DbConfig.load(this)

        binding = ActivityRestaurantSelectBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.title = "Select Restaurant"

        val restaurants = RestaurantRegistry.all.values.toList()
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = RestaurantAdapter(restaurants) { config ->
            val intent = Intent(this, LoginActivity::class.java).apply {
                putExtra(LoginActivity.EXTRA_RESTAURANT_ID, config.id)
            }
            startActivity(intent)
        }
    }
}

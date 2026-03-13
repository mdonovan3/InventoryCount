package com.lhrc.inventorycount.ui.login

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.lhrc.inventorycount.config.RestaurantRegistry
import com.lhrc.inventorycount.databinding.ActivityLoginBinding
import com.lhrc.inventorycount.model.User
import com.lhrc.inventorycount.ui.room.RoomSelectActivity

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var viewModel: LoginViewModel

    companion object {
        const val EXTRA_RESTAURANT_ID = "restaurant_id"
        const val RESULT_USER_ID      = "user_id"
        const val RESULT_USERNAME     = "username"
        const val RESULT_IS_ADMIN     = "is_admin"
        const val RESULT_CAN_COUNT    = "can_count"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val restaurantId = intent.getStringExtra(EXTRA_RESTAURANT_ID) ?: finish().let { return }
        val config = RestaurantRegistry.get(restaurantId)

        // Apply restaurant theme to title bar
        binding.titleBar.setBackgroundColor(Color.parseColor(config.theme.titleBar))
        binding.textRestaurantName.text = config.displayName
        binding.btnSignIn.setBackgroundColor(Color.parseColor(config.theme.accent))

        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>) =
                LoginViewModel(restaurantId) as T
        })[LoginViewModel::class.java]

        binding.btnSignIn.setOnClickListener {
            viewModel.login(
                binding.editEmail.text.toString(),
                binding.editPassword.text.toString()
            )
        }

        viewModel.state.observe(this) { state ->
            when (state) {
                is LoginState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.btnSignIn.isEnabled = false
                    binding.textError.visibility = View.GONE
                }
                is LoginState.Success -> {
                    binding.progressBar.visibility = View.GONE
                    navigateToRoomSelect(restaurantId, state.user)
                }
                is LoginState.Error -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSignIn.isEnabled = true
                    binding.textError.text = state.message
                    binding.textError.visibility = View.VISIBLE
                }
                else -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSignIn.isEnabled = true
                }
            }
        }
    }

    private fun navigateToRoomSelect(restaurantId: String, user: User) {
        val intent = Intent(this, RoomSelectActivity::class.java).apply {
            putExtra(RoomSelectActivity.EXTRA_RESTAURANT_ID, restaurantId)
            putExtra(RoomSelectActivity.EXTRA_USER_ID,       user.id)
            putExtra(RoomSelectActivity.EXTRA_USERNAME,      user.username)
            putExtra(RoomSelectActivity.EXTRA_IS_ADMIN,      user.isAdmin)
            putExtra(RoomSelectActivity.EXTRA_CAN_COUNT,     user.canCount)
        }
        startActivity(intent)
        finish()
    }
}

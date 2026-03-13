package com.lhrc.inventorycount.ui.room

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.lhrc.inventorycount.R
import com.lhrc.inventorycount.config.RestaurantRegistry
import com.lhrc.inventorycount.databinding.ActivityRoomSelectBinding
import com.lhrc.inventorycount.model.CountSession
import com.lhrc.inventorycount.model.RoomAssignment
import com.lhrc.inventorycount.model.SessionStatus
import com.lhrc.inventorycount.ui.count.CountEntryActivity
import java.time.LocalDate
import java.util.Calendar

class RoomSelectActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RESTAURANT_ID = "restaurant_id"
        const val EXTRA_USER_ID       = "user_id"
        const val EXTRA_USERNAME      = "username"
        const val EXTRA_IS_ADMIN      = "is_admin"
        const val EXTRA_CAN_COUNT     = "can_count"
    }

    private lateinit var binding: ActivityRoomSelectBinding
    private lateinit var viewModel: RoomSelectViewModel
    private lateinit var adapter: RoomAdapter

    private lateinit var restaurantId: String
    private var userId     = 0
    private var isAdmin    = false
    private var canCount   = false
    private var currentSession: CountSession? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRoomSelectBinding.inflate(layoutInflater)
        setContentView(binding.root)

        restaurantId = intent.getStringExtra(EXTRA_RESTAURANT_ID)!!
        userId       = intent.getIntExtra(EXTRA_USER_ID, 0)
        isAdmin      = intent.getBooleanExtra(EXTRA_IS_ADMIN, false)
        canCount     = intent.getBooleanExtra(EXTRA_CAN_COUNT, false)

        val config = RestaurantRegistry.get(restaurantId)
        supportActionBar?.title = config.displayName
        supportActionBar?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(Color.parseColor(config.theme.titleBar))
        )

        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(c: Class<T>) =
                RoomSelectViewModel(restaurantId) as T
        })[RoomSelectViewModel::class.java]

        adapter = RoomAdapter(
            items         = emptyList(),
            isAdmin       = isAdmin,
            canCount      = canCount,
            currentUserId = userId,
            themeColor    = config.theme.titleBar,
            onClaim       = ::claimRoom,
            onAdminRelease = ::showAdminReleaseDialog
        )
        binding.recyclerRooms.layoutManager = LinearLayoutManager(this)
        binding.recyclerRooms.adapter = adapter

        viewModel.state.observe(this) { state ->
            when (state) {
                is RoomSelectState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.groupContent.visibility = View.GONE
                    binding.textNoSession.visibility = View.GONE
                }
                is RoomSelectState.NoActiveSession -> {
                    binding.progressBar.visibility = View.GONE
                    binding.groupContent.visibility = View.GONE
                    binding.textNoSession.visibility = View.VISIBLE
                    currentSession = null
                    invalidateOptionsMenu()
                }
                is RoomSelectState.Ready -> {
                    binding.progressBar.visibility = View.GONE
                    binding.groupContent.visibility = View.VISIBLE
                    binding.textNoSession.visibility = View.GONE
                    currentSession = state.session
                    binding.textCountDate.text = "Count date: ${state.session.countDate}"
                    binding.textSessionStatus.text = if (state.session.status == SessionStatus.FINAL)
                        "FINALIZED" else "Active"
                    adapter.update(state.rooms)
                    invalidateOptionsMenu()
                }
                is RoomSelectState.Error -> {
                    binding.progressBar.visibility = View.GONE
                    showError(state.message)
                }
            }
        }

        viewModel.claimResult.observe(this) { result ->
            result.onSuccess { assignmentId ->
                val session = currentSession ?: return@onSuccess
                // Navigate to count entry — room was claimed
                val intent = Intent(this, CountEntryActivity::class.java)
                // Room id comes from adapter; find it via the result
                // We pass it via a pending intent pattern — refresh list to find locked room
                viewModel.load()
            }
            result.onFailure { showError(it.message ?: "Could not claim room") }
        }

        viewModel.actionResult.observe(this) { result ->
            result.onFailure { showError(it.message ?: "Action failed") }
        }

        viewModel.load()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (isAdmin) menuInflater.inflate(R.menu.menu_room_select, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        val session = currentSession
        menu.findItem(R.id.action_start_count)?.isVisible    = session == null
        menu.findItem(R.id.action_finalize_count)?.isVisible = session?.status == SessionStatus.ACTIVE
        menu.findItem(R.id.action_reopen_count)?.isVisible   = session?.status == SessionStatus.FINAL
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_start_count    -> { showStartCountDialog();    true }
        R.id.action_finalize_count -> { showFinalizeDialog();      true }
        R.id.action_reopen_count   -> { showReopenDialog();        true }
        R.id.action_refresh        -> { viewModel.load();          true }
        else -> super.onOptionsItemSelected(item)
    }

    private fun claimRoom(room: RoomAssignment) {
        val session = currentSession ?: return
        viewModel.claimRoom(session.countSessionId, room.roomId, userId)
        // Navigate to count entry after claim succeeds (handled in claimResult observer)
        viewModel.claimResult.observeForever { result ->
            result.onSuccess { assignmentId ->
                val intent = Intent(this, CountEntryActivity::class.java).apply {
                    putExtra(CountEntryActivity.EXTRA_RESTAURANT_ID,  restaurantId)
                    putExtra(CountEntryActivity.EXTRA_ASSIGNMENT_ID,  assignmentId)
                    putExtra(CountEntryActivity.EXTRA_INVENTORY_ID,   session.inventoryId)
                    putExtra(CountEntryActivity.EXTRA_ROOM_ID,        room.roomId)
                    putExtra(CountEntryActivity.EXTRA_ROOM_NAME,      room.roomName)
                    putExtra(CountEntryActivity.EXTRA_COUNT_DATE,     session.countDate.toString())
                    putExtra(CountEntryActivity.EXTRA_USER_ID,        userId)
                    putExtra(CountEntryActivity.EXTRA_IS_ADMIN,       isAdmin)
                }
                startActivity(intent)
            }
        }
    }

    private fun showAdminReleaseDialog(room: RoomAssignment) {
        val input = EditText(this).apply { hint = "Reason for release" }
        AlertDialog.Builder(this)
            .setTitle("Release Room: ${room.roomName}")
            .setMessage("This will discard the current count session for this room.")
            .setView(input)
            .setPositiveButton("Release") { _, _ ->
                val reason = input.text.toString().ifBlank { "Admin override" }
                viewModel.adminReleaseRoom(room.countRoomAssignmentId, userId, reason)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showStartCountDialog() {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, y, m, d ->
            val date = LocalDate.of(y, m + 1, d)
            AlertDialog.Builder(this)
                .setTitle("Start Count")
                .setMessage("Start inventory count for ${date}?")
                .setPositiveButton("Start") { _, _ ->
                    viewModel.initiateSession(userId, date)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun showFinalizeDialog() {
        val session = currentSession ?: return
        AlertDialog.Builder(this)
            .setTitle("Finalize Count")
            .setMessage("Mark this inventory count as final? This cannot be undone without admin intervention.")
            .setPositiveButton("Finalize") { _, _ ->
                viewModel.finalizeSession(session, userId)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showReopenDialog() {
        val session = currentSession ?: return
        // Multi-level confirmation: first dialog, then type to confirm
        AlertDialog.Builder(this)
            .setTitle("Reopen Finalized Count")
            .setMessage("This will reopen the finalized count for editing. Continue?")
            .setPositiveButton("Continue") { _, _ -> showReopenConfirmDialog(session) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showReopenConfirmDialog(session: CountSession) {
        val input = EditText(this).apply { hint = "Type REOPEN to confirm" }
        AlertDialog.Builder(this)
            .setTitle("Confirm Reopen")
            .setMessage("Type REOPEN to confirm you want to reopen this finalized count.")
            .setView(input)
            .setPositiveButton("Confirm") { _, _ ->
                if (input.text.toString().trim().uppercase() == "REOPEN") {
                    showReopenDateDialog(session)
                } else {
                    showError("Confirmation text did not match. Count was not reopened.")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showReopenDateDialog(session: CountSession) {
        AlertDialog.Builder(this)
            .setTitle("Change Count Date?")
            .setMessage("Keep original date (${session.countDate}), or pick a new date?")
            .setPositiveButton("Keep Date") { _, _ ->
                viewModel.reopenSession(session.countSessionId, session.inventoryId, null)
            }
            .setNeutralButton("Change Date") { _, _ ->
                val cal = Calendar.getInstance()
                DatePickerDialog(this, { _, y, m, d ->
                    viewModel.reopenSession(session.countSessionId, session.inventoryId,
                        LocalDate.of(y, m + 1, d))
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showError(msg: String) {
        AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", null).show()
    }
}

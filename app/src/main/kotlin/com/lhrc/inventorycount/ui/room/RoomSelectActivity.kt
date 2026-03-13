package com.lhrc.inventorycount.ui.room

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.lhrc.inventorycount.InventoryCountApp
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
            ColorDrawable(Color.parseColor(config.theme.titleBar))
        )

        val localRepo = (application as InventoryCountApp).localCountRepo
        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(c: Class<T>) =
                RoomSelectViewModel(restaurantId, localRepo) as T
        })[RoomSelectViewModel::class.java]

        adapter = RoomAdapter(
            items          = emptyList(),
            isAdmin        = isAdmin,
            canCount       = canCount,
            currentUserId  = userId,
            themeColor     = config.theme.titleBar,
            onClaim        = { room -> startClaimAndPull(room) },
            onAdminRelease = { room -> showAdminReleaseDialog(room) }
        )
        binding.recyclerRooms.layoutManager = LinearLayoutManager(this)
        binding.recyclerRooms.adapter = adapter

        viewModel.state.observe(this) { state ->
            when (state) {
                is RoomSelectState.Loading -> showLoading(true)
                is RoomSelectState.NoActiveSession -> {
                    showLoading(false)
                    binding.groupContent.visibility = View.GONE
                    binding.textNoSession.visibility = View.VISIBLE
                    currentSession = null
                    invalidateOptionsMenu()
                }
                is RoomSelectState.Ready -> {
                    showLoading(false)
                    binding.groupContent.visibility = View.VISIBLE
                    binding.textNoSession.visibility = View.GONE
                    currentSession = state.session
                    binding.textCountDate.text = "Count date: ${state.session.countDate}"
                    binding.textSessionStatus.text =
                        if (state.session.status == SessionStatus.FINAL) "FINALIZED" else "Active"
                    adapter.update(state.rooms)
                    invalidateOptionsMenu()
                }
                is RoomSelectState.Error -> {
                    showLoading(false)
                    showError(state.message)
                }
            }
        }

        viewModel.claimState.observe(this) { state ->
            when (state) {
                is ClaimState.Claiming    -> showClaimProgress("Claiming room…")
                is ClaimState.PullingData -> showClaimProgress("Downloading item data…")
                is ClaimState.Ready       -> {
                    hideClaimProgress()
                    navigateToCount(state)
                    viewModel.resetClaimState()
                    viewModel.load()
                }
                is ClaimState.Error -> {
                    hideClaimProgress()
                    showError(state.message)
                    viewModel.resetClaimState()
                }
                else -> hideClaimProgress()
            }
        }

        viewModel.actionResult.observe(this) { result ->
            result.onFailure { showError(it.message ?: "Action failed") }
        }

        viewModel.load()
    }

    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    private fun startClaimAndPull(room: RoomAssignment) {
        val session = currentSession ?: return
        viewModel.claimAndPull(session, room, userId)
    }

    private fun navigateToCount(state: ClaimState.Ready) {
        val intent = Intent(this, CountEntryActivity::class.java).apply {
            putExtra(CountEntryActivity.EXTRA_RESTAURANT_ID, restaurantId)
            putExtra(CountEntryActivity.EXTRA_ASSIGNMENT_ID, state.assignmentId)
            putExtra(CountEntryActivity.EXTRA_INVENTORY_ID,  state.inventoryId)
            putExtra(CountEntryActivity.EXTRA_ROOM_ID,       state.roomId)
            putExtra(CountEntryActivity.EXTRA_ROOM_NAME,     state.roomName)
            putExtra(CountEntryActivity.EXTRA_COUNT_DATE,    state.countDate)
            putExtra(CountEntryActivity.EXTRA_USER_ID,       userId)
            putExtra(CountEntryActivity.EXTRA_IS_ADMIN,      isAdmin)
        }
        startActivity(intent)
    }

    private fun showClaimProgress(message: String) {
        binding.progressBar.visibility = View.VISIBLE
        binding.textNoSession.text = message
        binding.textNoSession.visibility = View.VISIBLE
        binding.groupContent.visibility = View.GONE
    }

    private fun hideClaimProgress() {
        binding.progressBar.visibility = View.GONE
    }

    private fun showLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun showAdminReleaseDialog(room: RoomAssignment) {
        val input = EditText(this).apply { hint = "Reason for release" }
        AlertDialog.Builder(this)
            .setTitle("Release Room: ${room.roomName}")
            .setMessage("This will discard the current count session for this room.")
            .setView(input)
            .setPositiveButton("Release") { _, _ ->
                viewModel.adminReleaseRoom(
                    room.countRoomAssignmentId, userId,
                    input.text.toString().ifBlank { "Admin override" }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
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

    override fun onOptionsItemSelected(item: MenuItem) = when (item.itemId) {
        R.id.action_start_count    -> { showStartCountDialog(); true }
        R.id.action_finalize_count -> { showFinalizeDialog();   true }
        R.id.action_reopen_count   -> { showReopenDialog();     true }
        R.id.action_refresh        -> { viewModel.load();       true }
        else -> super.onOptionsItemSelected(item)
    }

    private fun showStartCountDialog() {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, y, m, d ->
            val date = LocalDate.of(y, m + 1, d)
            AlertDialog.Builder(this)
                .setTitle("Start Count")
                .setMessage("Start inventory count for $date?")
                .setPositiveButton("Start") { _, _ -> viewModel.initiateSession(userId, date) }
                .setNegativeButton("Cancel", null).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun showFinalizeDialog() {
        val session = currentSession ?: return
        AlertDialog.Builder(this)
            .setTitle("Finalize Count")
            .setMessage("Mark this inventory count as final?")
            .setPositiveButton("Finalize") { _, _ -> viewModel.finalizeSession(session, userId) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showReopenDialog() {
        AlertDialog.Builder(this)
            .setTitle("Reopen Finalized Count")
            .setMessage("This will reopen the finalized count for editing. Continue?")
            .setPositiveButton("Continue") { _, _ -> showReopenConfirmDialog() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showReopenConfirmDialog() {
        val session = currentSession ?: return
        val input = EditText(this).apply { hint = "Type REOPEN to confirm" }
        AlertDialog.Builder(this)
            .setTitle("Confirm Reopen")
            .setView(input)
            .setPositiveButton("Confirm") { _, _ ->
                if (input.text.toString().trim().uppercase() == "REOPEN") {
                    showReopenDateDialog(session)
                } else {
                    showError("Confirmation text did not match.")
                }
            }
            .setNegativeButton("Cancel", null).show()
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
                    viewModel.reopenSession(
                        session.countSessionId, session.inventoryId, LocalDate.of(y, m + 1, d)
                    )
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showError(msg: String) {
        AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", null).show()
    }
}

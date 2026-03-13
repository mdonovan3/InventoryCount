package com.lhrc.inventorycount.ui.count

import android.graphics.Color
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.lhrc.inventorycount.R
import com.lhrc.inventorycount.config.RestaurantRegistry
import com.lhrc.inventorycount.databinding.ActivityCountEntryBinding
import com.lhrc.inventorycount.model.CheckItem
import com.lhrc.inventorycount.model.CheckSummary
import com.lhrc.inventorycount.model.CountEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class CountEntryActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RESTAURANT_ID = "restaurant_id"
        const val EXTRA_ASSIGNMENT_ID = "assignment_id"
        const val EXTRA_INVENTORY_ID  = "inventory_id"
        const val EXTRA_ROOM_ID       = "room_id"
        const val EXTRA_ROOM_NAME     = "room_name"
        const val EXTRA_COUNT_DATE    = "count_date"
        const val EXTRA_USER_ID       = "user_id"
        const val EXTRA_IS_ADMIN      = "is_admin"
    }

    private lateinit var binding: ActivityCountEntryBinding
    private lateinit var viewModel: CountEntryViewModel
    private lateinit var adapter: CountEntryAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCountEntryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val restaurantId = intent.getStringExtra(EXTRA_RESTAURANT_ID)!!
        val assignmentId = intent.getIntExtra(EXTRA_ASSIGNMENT_ID, 0)
        val inventoryId  = intent.getIntExtra(EXTRA_INVENTORY_ID, 0)
        val roomId       = intent.getIntExtra(EXTRA_ROOM_ID, 0)
        val roomName     = intent.getStringExtra(EXTRA_ROOM_NAME) ?: "Room"
        val countDate    = LocalDate.parse(intent.getStringExtra(EXTRA_COUNT_DATE))
        val isAdmin      = intent.getBooleanExtra(EXTRA_IS_ADMIN, false)

        val config = RestaurantRegistry.get(restaurantId)
        supportActionBar?.title = roomName
        supportActionBar?.subtitle = countDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
        supportActionBar?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(Color.parseColor(config.theme.titleBar))
        )

        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(c: Class<T>) =
                CountEntryViewModel(restaurantId, assignmentId, inventoryId, roomId, countDate) as T
        })[CountEntryViewModel::class.java]

        adapter = CountEntryAdapter(
            items       = emptyList(),
            isBinRoom   = false,
            onCountChanged = { entry, v -> viewModel.updateCount(entry, v) },
            onAdd       = { entry, v -> viewModel.addToCount(entry, v) },
            onClear     = { entry -> viewModel.clearCount(entry) },
            onActivityTap = { entry -> showCheckSummaries(entry) }
        )
        binding.recyclerCount.layoutManager = LinearLayoutManager(this)
        binding.recyclerCount.adapter = adapter

        binding.btnSubmitRoom.setBackgroundColor(Color.parseColor(config.theme.titleBar))
        binding.btnSubmitRoom.setOnClickListener { confirmSubmit() }

        binding.btnFilterActivity.setOnClickListener {
            viewModel.toggleFilter()
        }

        viewModel.entries.observe(this) { entries ->
            val displayed = viewModel.displayedEntries
            adapter.update(displayed, viewModel.isBinRoom)
            updateRoomTotals(entries)
        }

        viewModel.filterActive.observe(this) { active ->
            binding.btnFilterActivity.text = if (active) "Show All" else "Activity Only"
            adapter.update(viewModel.displayedEntries, viewModel.isBinRoom)
        }

        viewModel.loading.observe(this) { loading ->
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }

        viewModel.error.observe(this) { msg ->
            if (!msg.isNullOrBlank()) showError(msg)
        }

        viewModel.submitResult.observe(this) { result ->
            result ?: return@observe
            result.onSuccess { finish() }
            result.onFailure { showError(it.message ?: "Submit failed") }
        }

        // Sales drill-down observers
        viewModel.checkSummaries.observe(this) { summaries ->
            summaries ?: return@observe
            showCheckSummaryDialog(summaries)
        }

        viewModel.checkItems.observe(this) { items ->
            items ?: return@observe
            showCheckItemsDialog(items)
        }

        viewModel.load()
    }

    private fun updateRoomTotals(entries: List<CountEntry>) {
        val totalTheor  = entries.sumOf { it.theoreticalOnHand }
        val totalCounted = entries.sumOf { it.quantityCounted }
        val totalVarDollars = entries.sumOf { it.varianceDollars }

        binding.textRoomTotalTheor.text   = "Theor: ${fmtQty(totalTheor)}"
        binding.textRoomTotalCounted.text = "Counted: ${fmtQty(totalCounted)}"
        binding.textRoomTotalVar.text     = "Var $: ${"$%.2f".format(totalVarDollars)}"
    }

    private fun confirmSubmit() {
        AlertDialog.Builder(this)
            .setTitle("Submit Room Count")
            .setMessage("Mark this room as counted and submit? This cannot be undone without admin intervention.")
            .setPositiveButton("Submit") { _, _ -> viewModel.submitRoomCount() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** Level 2: show check summaries for an item */
    private fun showCheckSummaries(entry: CountEntry) {
        viewModel.loadCheckSummaries(entry.productInstanceId)
        // Dialog shown when checkSummaries LiveData updates
    }

    private fun showCheckSummaryDialog(summaries: List<CheckSummary>) {
        if (summaries.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Sales Activity")
                .setMessage("No sales found in this period.")
                .setPositiveButton("OK", null).show()
            viewModel.clearDrillDown()
            return
        }

        val rows = summaries.map { s ->
            "${s.dateOfSale}  Chk#${s.checkNum}  " +
            "${if (s.bottles > 0) "${s.bottles}btl " else ""}${if (s.glasses > 0) "${s.glasses}gl " else ""}" +
            "$${"%.2f".format(s.revenue)}  ${s.servers}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Sales by Check")
            .setItems(rows) { _, idx ->
                val sel = summaries[idx]
                viewModel.loadCheckItems(
                    viewModel.drillDownProductInstanceId,
                    sel.dateOfSale, sel.checkNum
                )
            }
            .setNegativeButton("Close") { _, _ -> viewModel.clearDrillDown() }
            .show()
    }

    private fun showCheckItemsDialog(items: List<CheckItem>) {
        val rows = items.map { i ->
            val voided = if (i.isVoided) " [VOIDED by ${i.delUserFirst} ${i.delUserLast}]" else ""
            "${i.timeOfSale ?: ""}  ${i.serverName}  " +
            "${if (i.bottles > 0) "${i.bottles}btl " else ""}${if (i.glasses > 0) "${i.glasses}gl " else ""}" +
            "$${"%.2f".format(i.revenue)}$voided"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Check Detail")
            .setItems(rows, null)
            .setNegativeButton("Back") { _, _ -> viewModel.clearDrillDown() }
            .show()
    }

    private fun showError(msg: String) {
        AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", null).show()
    }

    private fun fmtQty(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString() else "%.2f".format(v)

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_count_entry, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem) = when (item.itemId) {
        R.id.action_filter_activity -> { viewModel.toggleFilter(); true }
        else -> super.onOptionsItemSelected(item)
    }
}

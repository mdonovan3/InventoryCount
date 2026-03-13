package com.lhrc.inventorycount.ui.count

import android.graphics.Color
import android.graphics.Typeface
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.lhrc.inventorycount.databinding.ItemCountEntryBinding
import com.lhrc.inventorycount.model.CountEntry
import com.lhrc.inventorycount.util.ColorUtil
import java.text.NumberFormat
import java.util.Locale

class CountEntryAdapter(
    private var items: List<CountEntry>,
    private var isBinRoom: Boolean,
    private val onCountChanged: (CountEntry, Double) -> Unit,
    private val onAdd: (CountEntry, Double) -> Unit,
    private val onClear: (CountEntry) -> Unit,
    private val onActivityTap: (CountEntry) -> Unit
) : RecyclerView.Adapter<CountEntryAdapter.ViewHolder>() {

    private val currency = NumberFormat.getCurrencyInstance(Locale.US)

    inner class ViewHolder(val binding: ItemCountEntryBinding) :
        RecyclerView.ViewHolder(binding.root)

    fun update(newItems: List<CountEntry>, binRoom: Boolean) {
        items   = newItems
        isBinRoom = binRoom
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemCountEntryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val entry = items[position]
        val b = holder.binding

        // Location label
        b.textLocation.text = entry.locationLabel(isBinRoom)

        // Item name
        b.textItemName.text = entry.inventoryName

        // Theoretical (non-editable display)
        b.textTheoretical.text = "Theor: ${fmtQty(entry.theoreticalOnHand)}"

        // Count entry — pre-fill with current quantity, avoid re-triggering watcher
        b.editCount.removeTextChangedListener(b.editCount.tag as? TextWatcher)
        b.editCount.setText(fmtQty(entry.quantityCounted))

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) = Unit
            override fun onTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val v = s?.toString()?.toDoubleOrNull() ?: return
                onCountChanged(entry, v)
            }
        }
        b.editCount.addTextChangedListener(watcher)
        b.editCount.tag = watcher

        // += button
        b.btnAdd.setOnClickListener {
            val addVal = b.editCount.text.toString().toDoubleOrNull() ?: 0.0
            onAdd(entry, addVal)
        }

        // Clear button
        b.btnClear.setOnClickListener { onClear(entry) }

        // Variance
        val variance = entry.variance
        val varianceDollars = entry.varianceDollars
        if (variance == 0.0) {
            b.textVarianceQty.text = "Var: 0"
            b.textVarianceDollars.text = "$0.00"
            b.textVarianceDollars.setBackgroundColor(Color.parseColor("#34c759"))
            b.textVarianceDollars.setTextColor(Color.WHITE)
        } else {
            b.textVarianceQty.text = "Var: ${if (variance > 0) "+" else ""}${fmtQty(variance)}"
            val varColor = ColorUtil.varianceColor(varianceDollars)
            b.textVarianceDollars.text = currency.format(varianceDollars)
            b.textVarianceDollars.setBackgroundColor(varColor)
            b.textVarianceDollars.setTextColor(ColorUtil.contrastText(varColor))
        }

        // Activity indicator (subtle highlight + summary text)
        if (entry.hasActivity) {
            b.root.setBackgroundColor(Color.parseColor("#FFF8E7")) // very light amber
            b.textActivity.visibility = View.VISIBLE
            val parts = mutableListOf<String>()
            if (entry.bottleSales > 0) parts.add("Sold ${fmtQty(entry.bottleSales)} btl")
            if (entry.glassSales > 0)  parts.add("${fmtQty(entry.glassSales)} gl")
            if (entry.purchases > 0)   parts.add("Rcvd ${fmtQty(entry.purchases)}")
            b.textActivity.text = parts.joinToString(" · ")
            b.textActivity.setOnClickListener { onActivityTap(entry) }
        } else {
            b.root.setBackgroundColor(Color.WHITE)
            b.textActivity.visibility = View.GONE
        }
    }

    private fun fmtQty(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString()
        else "%.2f".format(v)
}

package com.lhrc.inventorycount.ui.room

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.lhrc.inventorycount.databinding.ItemRoomBinding
import com.lhrc.inventorycount.model.RoomAssignment
import com.lhrc.inventorycount.model.RoomAssignmentStatus

class RoomAdapter(
    private var items: List<RoomAssignment>,
    private val isAdmin: Boolean,
    private val canCount: Boolean,
    private val currentUserId: Int,
    private val themeColor: String,
    private val onClaim: (RoomAssignment) -> Unit,
    private val onAdminRelease: (RoomAssignment) -> Unit
) : RecyclerView.Adapter<RoomAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemRoomBinding) :
        RecyclerView.ViewHolder(binding.root)

    fun update(newItems: List<RoomAssignment>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemRoomBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val room = items[position]
        val b = holder.binding

        b.textRoomName.text = room.roomName

        // Status badge
        when (room.status) {
            RoomAssignmentStatus.AVAILABLE -> {
                b.textStatus.text = "Available"
                b.textStatus.setBackgroundColor(Color.parseColor("#34c759"))
                b.textStatus.setTextColor(Color.WHITE)
                b.textLockedBy.visibility = View.GONE
            }
            RoomAssignmentStatus.LOCKED -> {
                b.textStatus.text = "In Progress"
                b.textStatus.setBackgroundColor(Color.parseColor("#ff9500"))
                b.textStatus.setTextColor(Color.WHITE)
                b.textLockedBy.text = "Counting: ${room.lockedByUsername ?: "Unknown"}"
                b.textLockedBy.visibility = View.VISIBLE
            }
            RoomAssignmentStatus.COMPLETED -> {
                b.textStatus.text = "Counted"
                b.textStatus.setBackgroundColor(Color.parseColor("#007aff"))
                b.textStatus.setTextColor(Color.WHITE)
                b.textLockedBy.visibility = View.GONE
            }
            RoomAssignmentStatus.ADMIN_RELEASED -> {
                b.textStatus.text = "Released"
                b.textStatus.setBackgroundColor(Color.parseColor("#8e8e93"))
                b.textStatus.setTextColor(Color.WHITE)
                b.textLockedBy.visibility = View.GONE
            }
        }

        // Claim button: available rooms for qualified users
        val canClaim = canCount &&
            (room.status == RoomAssignmentStatus.AVAILABLE ||
             room.status == RoomAssignmentStatus.ADMIN_RELEASED)
        b.btnClaim.visibility = if (canClaim) View.VISIBLE else View.GONE
        b.btnClaim.setBackgroundColor(Color.parseColor(themeColor))
        b.btnClaim.setOnClickListener { onClaim(room) }

        // Admin release button: only for locked rooms, only for admins
        val canRelease = isAdmin && room.status == RoomAssignmentStatus.LOCKED
        b.btnAdminRelease.visibility = if (canRelease) View.VISIBLE else View.GONE
        b.btnAdminRelease.setOnClickListener { onAdminRelease(room) }
    }
}

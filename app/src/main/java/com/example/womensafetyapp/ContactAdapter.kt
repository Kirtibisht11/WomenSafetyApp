package com.example.womensafetyapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

// ✅ Data class for each contact
data class EmergencyContact(val name: String, val phone: String)

// ✅ Adapter for RecyclerView
class ContactAdapter(
    private val context: Context,
    private var contacts: MutableList<EmergencyContact>,
    private val onEdit: (EmergencyContact, Int) -> Unit
) : RecyclerView.Adapter<ContactAdapter.ViewHolder>() {

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvName: TextView = itemView.findViewById(R.id.tvName)
        val tvNumber: TextView = itemView.findViewById(R.id.tvNumber)
        val btnCall: ImageButton = itemView.findViewById(R.id.btnCall)
        val btnEdit: ImageButton = itemView.findViewById(R.id.btnEdit)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(context).inflate(R.layout.item_contact, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount() = contacts.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val contact = contacts[position]
        holder.tvName.text = contact.name
        holder.tvNumber.text = contact.phone

        // 📞 Call contact
        holder.btnCall.setOnClickListener {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}"))
            context.startActivity(intent)
        }

        // ✏️ Edit contact
        holder.btnEdit.setOnClickListener {
            onEdit(contact, position)
        }
    }

    // 🔄 Update list dynamically
    fun updateList(newList: MutableList<EmergencyContact>) {
        contacts = newList
        notifyDataSetChanged()
    }
}

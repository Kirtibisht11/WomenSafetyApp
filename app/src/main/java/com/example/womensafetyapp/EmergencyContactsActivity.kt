package com.example.womensafetyapp

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import org.json.JSONArray
import org.json.JSONObject

class EmergencyContactsActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: ContactAdapter
    private lateinit var contacts: MutableList<EmergencyContact>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_emergency_contacts)

        recyclerView = findViewById(R.id.recyclerContacts)
        recyclerView.layoutManager = LinearLayoutManager(this)

        contacts = loadContacts()
        adapter = ContactAdapter(this, contacts) { contact, position ->
            showAddOrEditDialog(contact, position)
        }
        recyclerView.adapter = adapter

        findViewById<FloatingActionButton>(R.id.fabAddContact).setOnClickListener {
            showAddOrEditDialog()
        }
    }

    // 🔹 Add or Edit dialog
    private fun showAddOrEditDialog(contact: EmergencyContact? = null, index: Int? = null) {
        val nameInput = EditText(this).apply {
            hint = "Contact Name"
            inputType = InputType.TYPE_CLASS_TEXT
            setText(contact?.name ?: "")
        }

        val phoneInput = EditText(this).apply {
            hint = "Phone Number"
            inputType = InputType.TYPE_CLASS_PHONE
            setText(contact?.phone ?: "")
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 20, 50, 10)
            addView(nameInput)
            addView(phoneInput)
        }

        AlertDialog.Builder(this)
            .setTitle(if (contact == null) "Add Contact" else "Edit Contact")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val name = nameInput.text.toString().trim()
                val phone = phoneInput.text.toString().trim()

                if (name.isEmpty() || phone.isEmpty()) {
                    Toast.makeText(this, "Please enter both name and number", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (index == null) contacts.add(EmergencyContact(name, phone))
                else contacts[index] = EmergencyContact(name, phone)

                saveContacts(contacts)
                adapter.updateList(contacts)
                Toast.makeText(this, "✅ Contact saved!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // 🔹 Load contacts from SharedPreferences
    private fun loadContacts(): MutableList<EmergencyContact> {
        val prefs = getSharedPreferences("EmergencyContacts", Context.MODE_PRIVATE)
        val list = mutableListOf<EmergencyContact>()

        // Try loading from old JSON format first (for migration)
        val jsonString = prefs.getString("contacts", null)
        if (!jsonString.isNullOrEmpty()) {
            try {
                val jsonArray = JSONArray(jsonString)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    list.add(EmergencyContact(obj.getString("name"), obj.getString("phone")))
                }
                return list
            } catch (e: Exception) {
                // JSON parsing failed, try individual keys
            }
        }

        // Load from individual keys (contact1, contact2, contact3...)
        var index = 1
        while (true) {
            val phone = prefs.getString("contact$index", "")
            if (phone.isNullOrEmpty()) break

            // Try to get name from old format or use default
            val name = prefs.getString("contact${index}_name", "Contact $index") ?: "Contact $index"
            list.add(EmergencyContact(name, phone))
            index++
        }

        return list
    }

    // 💾 Save contacts to SharedPreferences (BOTH formats for compatibility)
    private fun saveContacts(list: List<EmergencyContact>) {
        val prefs = getSharedPreferences("EmergencyContacts", Context.MODE_PRIVATE)
        val editor = prefs.edit()

        // 1️⃣ Save in individual keys format (contact1, contact2, etc.)
        // This is what EmergencyService expects
        for (i in list.indices) {
            editor.putString("contact${i + 1}", list[i].phone)
            editor.putString("contact${i + 1}_name", list[i].name)
        }

        // Clear old entries beyond the current list
        var clearIndex = list.size + 1
        while (prefs.getString("contact$clearIndex", "")?.isNotEmpty() == true) {
            editor.remove("contact$clearIndex")
            editor.remove("contact${clearIndex}_name")
            clearIndex++
        }

        // 2️⃣ Also save as JSON for backup/display
        val jsonArray = JSONArray()
        list.forEach {
            val obj = JSONObject()
            obj.put("name", it.name)
            obj.put("phone", it.phone)
            jsonArray.put(obj)
        }
        editor.putString("contacts", jsonArray.toString())

        editor.apply()
    }
}
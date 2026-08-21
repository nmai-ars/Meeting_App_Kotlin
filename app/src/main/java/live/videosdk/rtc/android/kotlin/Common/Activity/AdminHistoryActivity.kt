package live.videosdk.rtc.android.kotlin.Common.Activity

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import live.videosdk.rtc.android.kotlin.AdminActivity
import live.videosdk.rtc.android.kotlin.GroupCall.Activity.GroupCallActivity
import live.videosdk.rtc.android.kotlin.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AdminHistoryActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private val historyList = ArrayList<CallHistoryModel>()
    private lateinit var adapter: AdminHistoryAdapter

    data class CallHistoryModel(
        val userId: String = "",
        val docId: String = "",
        val meetingId: String = "",
        val timestamp: String = ""
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_history)

        val toolbar = findViewById<Toolbar>(R.id.toolbarAdminHistory)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val rvHistory = findViewById<RecyclerView>(R.id.rvAdminHistory)
        rvHistory.layoutManager = LinearLayoutManager(this)

        // Khởi tạo adapter ở đây
        adapter = AdminHistoryAdapter(historyList)
        rvHistory.adapter = adapter

        loadCallHistory()

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavAdminHistory)
        bottomNav.selectedItemId = R.id.nav_admin_history

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_call -> {
                    startActivity(Intent(this@AdminHistoryActivity, AdminCreateOrJoinActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_admin_users -> {
                    startActivity(Intent(this, AdminActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_admin_history -> {
                    // KHI BẤM VÀO TAB "CÁ NHÂN" THÌ CHUYỂN SANG AdminProfileActivity
                    startActivity(Intent(this, AdminProfileActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }
    }

    private fun loadCallHistory() {
        val viewAllApp = intent.getBooleanExtra("VIEW_ALL_APP", false)
        val targetUid = intent.getStringExtra("TARGET_UID")
        val targetName = intent.getStringExtra("TARGET_NAME")

        val query: Query = when {
            viewAllApp -> {
                supportActionBar?.title = "Cuộc họp toàn App"
                db.collectionGroup("CallHistory").orderBy("timestamp", Query.Direction.DESCENDING)
            }
            targetUid != null -> {
                supportActionBar?.title = "Lịch sử của $targetName"
                db.collection("Users").document(targetUid).collection("CallHistory").orderBy("timestamp", Query.Direction.DESCENDING)
            }
            else -> {
                supportActionBar?.title = "Lịch sử cuộc gọi"
                db.collectionGroup("CallHistory").orderBy("timestamp", Query.Direction.DESCENDING)
            }
        }

        query.get().addOnSuccessListener { documents ->
            historyList.clear()
            for (doc in documents) {
                val ownerUserId = doc.reference.parent.parent?.id ?: ""
                val meetingId = doc.getString("meetingId") ?: "N/A"
                val timestampLong = doc.getLong("timestamp") ?: 0L
                val date = Date(timestampLong)
                val format = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                val timeString = format.format(date)

                historyList.add(CallHistoryModel(ownerUserId, doc.id, meetingId, timeString))
            }
            // Gọi notifyDataSetChanged() thông qua biến adapter đã được khởi tạo
            adapter.notifyDataSetChanged()
        }
    }

    // Đặt Adapter bên trong class nhưng nằm ngoài các hàm khác
    inner class AdminHistoryAdapter(private val list: ArrayList<CallHistoryModel>) :
        RecyclerView.Adapter<AdminHistoryAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvMeetingId: TextView = view.findViewById(R.id.tvMeetingId)
            val tvCallTime: TextView = view.findViewById(R.id.tvCallTime)
            val btnRejoin: Button = view.findViewById(R.id.btnRejoin)
            val btnDelete: Button = view.findViewById(R.id.btnDelete)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_call_history, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = list[position]
            holder.tvMeetingId.text = "Meeting ID: ${item.meetingId}"
            holder.tvCallTime.text = "Thời gian: ${item.timestamp}"
            holder.btnRejoin.setOnClickListener {
                val intent = Intent(this@AdminHistoryActivity, GroupCallActivity::class.java)
                intent.putExtra("meetingId", item.meetingId)
                startActivity(intent)
            }
            holder.btnDelete.setOnClickListener {
                db.collection("Users").document(item.userId).collection("CallHistory").document(item.docId)
                    .delete().addOnSuccessListener {
                        list.removeAt(position)
                        notifyItemRemoved(position)
                    }
            }
        }
        override fun getItemCount(): Int = list.size
    }
}
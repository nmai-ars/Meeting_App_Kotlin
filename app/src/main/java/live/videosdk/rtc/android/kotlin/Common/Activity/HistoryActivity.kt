package live.videosdk.rtc.android.kotlin.Common.Activity

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import live.videosdk.rtc.android.kotlin.GroupCall.Activity.GroupCallActivity
import live.videosdk.rtc.android.kotlin.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Thêm biến docId để biết cần xóa dòng nào trên Firebase
data class CallHistoryModel(
    val docId: String = "",
    val meetingId: String = "",
    val timestamp: String = ""
)

class HistoryActivity : AppCompatActivity() {

    private var rvHistory: RecyclerView? = null
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private val historyList = ArrayList<CallHistoryModel>()
    private var adapter: HistoryAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_history)

            val toolbar = findViewById<Toolbar>(R.id.toolbarHistory)
            if (toolbar != null) {
                setSupportActionBar(toolbar)
                supportActionBar?.setDisplayHomeAsUpEnabled(true)
                supportActionBar?.title = "Lịch sử cuộc gọi"
                toolbar.setNavigationOnClickListener { finish() }
            }

            auth = FirebaseAuth.getInstance()
            db = FirebaseFirestore.getInstance()

            rvHistory = findViewById(R.id.rvHistory)
            if (rvHistory != null) {
                rvHistory?.layoutManager = LinearLayoutManager(this)
                adapter = HistoryAdapter(historyList)
                rvHistory?.adapter = adapter
                loadCallHistory()
            }

            val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigation)
            if (bottomNav != null) {
                bottomNav.selectedItemId = R.id.nav_history
                bottomNav.setOnItemSelectedListener { item ->
                    when (item.itemId) {
                        R.id.nav_call -> {
                            startActivity(Intent(this, CreateOrJoinActivity::class.java))
                            finish()
                            true
                        }
                        R.id.nav_history -> true // Ở đúng trang lịch sử của User
                        R.id.nav_profile -> {
                            startActivity(Intent(this, ProfileActivity::class.java))
                            finish()
                            true
                        }
                        else -> false
                    }
                }            }

        } catch (e: Exception) {
            Toast.makeText(this, "Lỗi khi mở trang: ${e.message}", Toast.LENGTH_LONG).show()
            Log.e("LoiLichSu", "Chi tiết lỗi", e)
        }
    }

    private fun loadCallHistory() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("Users").document(uid).collection("CallHistory")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { documents ->
                historyList.clear()
                for (doc in documents) {
                    val docId = doc.id // Lấy ID của tài liệu trên Firebase để phục vụ việc XÓA
                    val meetingId = doc.getString("meetingId") ?: "N/A"
                    val timestampLong = doc.getLong("timestamp") ?: 0L

                    val date = Date(timestampLong)
                    val format = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    val timeString = format.format(date)

                    // Lưu docId vào danh sách
                    historyList.add(CallHistoryModel(docId, meetingId, timeString))
                }

                if (historyList.isEmpty()) {
                    Toast.makeText(this, "Chưa có lịch sử cuộc gọi", Toast.LENGTH_SHORT).show()
                }

                // Cập nhật lại giao diện danh sách
                adapter?.notifyDataSetChanged()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi tải dữ liệu từ Firebase", Toast.LENGTH_SHORT).show()
            }
    }

    // HÀM XÓA LỊCH SỬ KHỎI FIREBASE
    private fun deleteHistoryRecord(docId: String, position: Int) {
        val uid = auth.currentUser?.uid ?: return

        db.collection("Users").document(uid).collection("CallHistory").document(docId)
            .delete() // Lệnh xóa của Firebase
            .addOnSuccessListener {
                historyList.removeAt(position) // Xóa khỏi danh sách hiển thị
                adapter?.notifyItemRemoved(position) // Cập nhật lại giao diện mượt mà
                Toast.makeText(this, "Đã xóa lịch sử", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi khi xóa", Toast.LENGTH_SHORT).show()
            }
    }

    // ADAPTER QUẢN LÝ DANH SÁCH VÀ NÚT BẤM
    inner class HistoryAdapter(private val list: ArrayList<CallHistoryModel>) :
        RecyclerView.Adapter<HistoryAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvMeetingId: TextView = view.findViewById(R.id.tvMeetingId)
            val tvCallTime: TextView = view.findViewById(R.id.tvCallTime)
            val btnRejoin: Button = view.findViewById(R.id.btnRejoin) // Ánh xạ nút
            val btnDelete: Button = view.findViewById(R.id.btnDelete) // Ánh xạ nút
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_call_history, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = list[position]
            holder.tvMeetingId.text = "Meeting ID: ${item.meetingId}"
            holder.tvCallTime.text = "Thời gian: ${item.timestamp}"

            // 1. SỰ KIỆN BẤM NÚT VÀO LẠI
            holder.btnRejoin.setOnClickListener {
                // Chuyển thẳng sang trang GroupCallActivity và truyền mã meetingId vào
                val intent = Intent(this@HistoryActivity, GroupCallActivity::class.java)
                intent.putExtra("meetingId", item.meetingId)
                startActivity(intent)
            }

            // 2. SỰ KIỆN BẤM NÚT XÓA
            holder.btnDelete.setOnClickListener {
                // Gọi hàm xóa và truyền docId vào
                deleteHistoryRecord(item.docId, position)
            }
        }

        override fun getItemCount(): Int = list.size
    }
}
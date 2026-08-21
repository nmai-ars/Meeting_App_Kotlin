package live.videosdk.rtc.android.kotlin

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.* import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import live.videosdk.rtc.android.kotlin.Common.Activity.AdminHistoryActivity
import live.videosdk.rtc.android.kotlin.Common.Activity.AdminProfileActivity
import live.videosdk.rtc.android.kotlin.Common.Activity.AdminCreateOrJoinActivity
import live.videosdk.rtc.android.kotlin.auth.LoginActivity

data class AdminUserModel(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = ""
)

class AdminActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var rvAdminUsers: RecyclerView

    private val fullUserList = ArrayList<AdminUserModel>()
    private val displayList = ArrayList<AdminUserModel>()
    private var adapter: AdminUserAdapter? = null

    private var currentSearchQuery = ""
    private var currentRoleFilter = "ALL"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin)

        val toolbar = findViewById<Toolbar>(R.id.toolbarAdmin)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Quản Trị Viên"

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        rvAdminUsers = findViewById(R.id.rvAdminUsers)
        rvAdminUsers.layoutManager = LinearLayoutManager(this)
        adapter = AdminUserAdapter(displayList)
        rvAdminUsers.adapter = adapter

        loadAllUsers()

        val etSearchUser = findViewById<EditText>(R.id.etSearchUser)
        etSearchUser.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                currentSearchQuery = s.toString().trim()
                filterData()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        val rgRoleFilter = findViewById<RadioGroup>(R.id.rgRoleFilter)
        rgRoleFilter.setOnCheckedChangeListener { _, checkedId ->
            currentRoleFilter = when (checkedId) {
                R.id.rbFilterAdmin -> "admin"
                R.id.rbFilterUser -> "user"
                else -> "ALL"
            }
            filterData()
        }

        findViewById<Button>(R.id.btnAddUser).setOnClickListener { showAddEditDialog(null) }

        val bottomNavAdmin = findViewById<BottomNavigationView>(R.id.bottomNavAdmin)
        bottomNavAdmin.selectedItemId = R.id.nav_admin_users

        bottomNavAdmin.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_call -> {
                    val intent = Intent(this@AdminActivity, AdminCreateOrJoinActivity::class.java)
                    startActivity(intent)
                    finish()
                    true
                }
                R.id.nav_admin_users -> true
                R.id.nav_admin_history -> {
                    val intent = Intent(this@AdminActivity, AdminProfileActivity::class.java)
                    startActivity(intent)
                    finish()
                    true
                }
                else -> false
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.admin_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_logout) {
            auth.signOut()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun loadAllUsers() {
        db.collection("Users").get().addOnSuccessListener { documents ->
            fullUserList.clear()
            for (doc in documents) {
                fullUserList.add(AdminUserModel(doc.id, doc.getString("name") ?: "", doc.getString("email") ?: "", doc.getString("role") ?: "user"))
            }
            filterData()
        }
    }

    private fun filterData() {
        displayList.clear()
        for (user in fullUserList) {
            val matchRole = (currentRoleFilter == "ALL" || user.role == currentRoleFilter)
            val matchName = user.name.contains(currentSearchQuery, ignoreCase = true)
            if (matchRole && matchName) displayList.add(user)
        }
        adapter?.notifyDataSetChanged()
    }

    // --- HÀM DIALOG ĐÃ ĐƯỢC NÂNG CẤP XỬ LÝ MẬT KHẨU ---
    private fun showAddEditDialog(user: AdminUserModel?) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_user, null)
        val etName = dialogView.findViewById<EditText>(R.id.etDialogName)
        val etEmail = dialogView.findViewById<EditText>(R.id.etDialogEmail)
        val etPassword = dialogView.findViewById<EditText>(R.id.etDialogPassword)
        val rbAdmin = dialogView.findViewById<RadioButton>(R.id.rbAdmin)
        val rbUser = dialogView.findViewById<RadioButton>(R.id.rbUser)

        val isEditMode = (user != null)
        val isSelfEdit = isEditMode && (user?.uid == auth.currentUser?.uid)

        if (isEditMode) {
            etName.setText(user!!.name)
            etEmail.setText(user.email)
            etEmail.isEnabled = false

            if (isSelfEdit) {
                // Nếu tự sửa chính mình, cho phép đổi mật khẩu trực tiếp
                etPassword.visibility = View.VISIBLE
                etPassword.setText("")
                etPassword.hint = "Mật khẩu mới (để trống nếu giữ nguyên)"
            } else {
                // Nếu sửa tài khoản khác, ẩn ô nhập mật khẩu trực tiếp đi
                etPassword.visibility = View.GONE
            }

            if (user.role == "admin") rbAdmin.isChecked = true else rbUser.isChecked = true
        } else {
            etEmail.isEnabled = true
            etPassword.visibility = View.VISIBLE
            etPassword.hint = "Mật khẩu"
        }

        val builder = AlertDialog.Builder(this)
            .setView(dialogView)
            .setNegativeButton("HỦY", null)

        // Nếu sửa tài khoản của người khác, thêm nút Gửi Email đặt lại mật khẩu trực tiếp
        if (isEditMode && !isSelfEdit) {
            builder.setNeutralButton("GỬI LINK RESET MK") { _, _ ->
                auth.sendPasswordResetEmail(user!!.email)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Đã gửi link thiết lập lại mật khẩu tới email: ${user.email}", Toast.LENGTH_LONG).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Lỗi gửi email: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        builder.setPositiveButton("LƯU", null) // Đặt null để xử lý kiểm tra điều kiện không bị tự đóng dialog
        val dialog = builder.create()

        dialog.setOnShowListener {
            val buttonSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            buttonSave.setOnClickListener {
                val name = etName.text.toString().trim()
                val role = if (rbAdmin.isChecked) "admin" else "user"
                val newPassword = etPassword.text.toString().trim()

                if (name.isEmpty()) {
                    Toast.makeText(this, "Tên không được để trống", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                if (isEditMode) {
                    // 1. Cập nhật tên và quyền trên Firestore
                    db.collection("Users").document(user!!.uid)
                        .update(mapOf("name" to name, "role" to role))
                        .addOnSuccessListener {

                            // 2. Nếu tự sửa chính mình và có nhập mật khẩu mới
                            if (isSelfEdit && newPassword.isNotEmpty()) {
                                if (newPassword.length < 6) {
                                    Toast.makeText(this, "Mật khẩu phải từ 6 ký tự trở lên", Toast.LENGTH_SHORT).show()
                                    return@addOnSuccessListener
                                }

                                auth.currentUser?.updatePassword(newPassword)
                                    ?.addOnCompleteListener { task ->
                                        if (task.isSuccessful) {
                                            Toast.makeText(this, "Cập nhật thông tin và mật khẩu thành công!", Toast.LENGTH_SHORT).show()
                                            loadAllUsers()
                                            dialog.dismiss()
                                        } else {
                                            Toast.makeText(this, "Lỗi đổi mật khẩu! Bạn cần Đăng xuất và Đăng nhập lại để thực hiện.", Toast.LENGTH_LONG).show()
                                        }
                                    }
                            } else {
                                Toast.makeText(this, "Cập nhật thông tin thành công!", Toast.LENGTH_SHORT).show()
                                loadAllUsers()
                                dialog.dismiss()
                            }
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "Lỗi cập nhật dữ liệu!", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    // Chế độ thêm tài khoản mới
                    val email = etEmail.text.toString().trim()
                    if (email.isEmpty()) {
                        Toast.makeText(this, "Email không được để trống", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    if (newPassword.length < 6) {
                        Toast.makeText(this, "Mật khẩu phải từ 6 ký tự trở lên", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }

                    auth.createUserWithEmailAndPassword(email, newPassword).addOnSuccessListener { res ->
                        val newUid = res.user?.uid ?: return@addOnSuccessListener
                        db.collection("Users").document(newUid).set(hashMapOf("email" to email, "name" to name, "role" to role))
                            .addOnSuccessListener {
                                loadAllUsers()
                                dialog.dismiss()
                            }
                    }.addOnFailureListener { e ->
                        Toast.makeText(this, "Lỗi tạo tài khoản: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        dialog.show()
    }

    inner class AdminUserAdapter(private val list: ArrayList<AdminUserModel>) : RecyclerView.Adapter<AdminUserAdapter.ViewHolder>() {
        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvName: TextView = view.findViewById(R.id.tvAdminUserName)
            val tvEmail: TextView = view.findViewById(R.id.tvAdminUserEmail)
            val tvRole: TextView = view.findViewById(R.id.tvAdminUserRole)
            val btnEdit: Button = view.findViewById(R.id.btnAdminEdit)
            val btnDelete: Button = view.findViewById(R.id.btnAdminDelete)
            val btnHistory: Button = view.findViewById(R.id.btnAdminHistory)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_admin_user, parent, false))
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = list[position]
            holder.tvName.text = "Tên: ${item.name}"
            holder.tvEmail.text = "Email: ${item.email}"
            holder.tvRole.text = "Quyền: ${item.role}"

            holder.btnEdit.setOnClickListener { showAddEditDialog(item) }
            holder.btnDelete.setOnClickListener {
                if (item.uid == auth.currentUser?.uid) {
                    Toast.makeText(this@AdminActivity, "Bạn không thể tự xóa tài khoản của chính mình!", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                db.collection("Users").document(item.uid).delete().addOnSuccessListener { loadAllUsers() }
            }
            holder.btnHistory.setOnClickListener {
                val intent = Intent(this@AdminActivity, AdminHistoryActivity::class.java)
                intent.putExtra("TARGET_UID", item.uid)
                intent.putExtra("TARGET_NAME", item.name)
                startActivity(intent)
            }
        }
        override fun getItemCount() = list.size
    }
}
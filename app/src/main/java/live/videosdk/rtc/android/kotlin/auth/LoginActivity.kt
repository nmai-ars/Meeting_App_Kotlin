package live.videosdk.rtc.android.kotlin.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import live.videosdk.rtc.android.kotlin.AdminActivity
import live.videosdk.rtc.android.kotlin.Common.Activity.CreateOrJoinActivity
import live.videosdk.rtc.android.kotlin.R

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvGoToRegister = findViewById<TextView>(R.id.tvGoToRegister)

        // Cần ánh xạ nút "Admin Login" trên giao diện của bạn (kiểm tra lại ID trong file XML)
        // Dựa vào ảnh bạn gửi, mình giả định ID là tvGoToAdmin
        //val tvGoToAdmin = findViewById<TextView>(R.id.tvGoToAdmin)

        // Chuyển sang màn hình Đăng ký
        tvGoToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // Nếu bạn muốn chia luồng riêng cho Admin khi bấm vào chữ "Admin Login"
//        tvGoToAdmin?.setOnClickListener {
//            // Tạm thời chuyển sang màn hình Admin (hoặc bạn có thể viết thêm logic đăng nhập riêng)
//            startActivity(Intent(this, AdminActivity::class.java))
//        }

        // Xử lý Đăng nhập chung
        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isNotEmpty() && password.isNotEmpty()) {
                auth.signInWithEmailAndPassword(email, password)
                    .addOnSuccessListener { result ->
                        val uid = result.user?.uid
                        if (uid != null) {
                            // Logic này sẽ tự kiểm tra role từ Firestore
                            // và dẫn đến màn hình tương ứng
                            checkUserRoleAndRoute(uid)
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Sai tài khoản hoặc mật khẩu!", Toast.LENGTH_SHORT).show()
                    }
            } else {
                Toast.makeText(this, "Vui lòng nhập đủ email và mật khẩu", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Kiểm tra quyền Admin/User để mở đúng màn hình
    private fun checkUserRoleAndRoute(uid: String) {
        db.collection("Users").document(uid).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    // Dùng kiểu an toàn để lấy giá trị role
                    val role = document.getString("role") ?: ""

                    if (role.equals("admin", ignoreCase = true)) {
                        startActivity(Intent(this, AdminActivity::class.java))
                    } else {
                        // User bình thường thì vào màn hình Gọi điện
                        startActivity(Intent(this@LoginActivity, CreateOrJoinActivity::class.java))
                    }
                    finish() // Đóng màn hình đăng nhập
                } else {
                    Toast.makeText(this, "Không tìm thấy dữ liệu phân quyền user", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi kết nối máy chủ phân quyền", Toast.LENGTH_SHORT).show()
            }
    }
}
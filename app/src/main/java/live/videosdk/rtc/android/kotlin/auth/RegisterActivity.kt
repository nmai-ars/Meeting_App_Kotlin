package live.videosdk.rtc.android.kotlin.auth

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import live.videosdk.rtc.android.kotlin.R

class RegisterActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val etName = findViewById<EditText>(R.id.etRegName)
        val etEmail = findViewById<EditText>(R.id.etRegEmail)
        val etPassword = findViewById<EditText>(R.id.etRegPassword)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val tvGoToLogin = findViewById<TextView>(R.id.tvGoToLogin)

        // Quay lại màn hình đăng nhập
        tvGoToLogin.setOnClickListener {
            finish()
        }

        btnRegister.setOnClickListener {
            val name = etName.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (name.isNotEmpty() && email.isNotEmpty() && password.length >= 6) {

                // Khóa nút Đăng ký trong lúc xử lý để tránh click nhiều lần
                btnRegister.isEnabled = false

                // 1. Tạo tài khoản trên Firebase Auth
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnSuccessListener { result ->
                        val uid = result.user?.uid

                        if (uid != null) {
                            // 2. Lưu thông tin (Role mặc định là user) lên Firestore
                            val userMap = hashMapOf(
                                "uid" to uid,
                                "name" to name,
                                "email" to email,
                                "role" to "user" // Đóng vai trò quyết định quyền lúc đăng nhập
                            )

                            db.collection("Users").document(uid).set(userMap)
                                .addOnSuccessListener {
                                    Toast.makeText(this, "Đăng ký thành công!", Toast.LENGTH_SHORT).show()
                                    finish() // Đóng form đăng ký, về lại form đăng nhập
                                }
                                .addOnFailureListener { e ->
                                    // Bắt lỗi nếu lưu Database thất bại
                                    Toast.makeText(this, "Lỗi lưu dữ liệu: ${e.message}", Toast.LENGTH_SHORT).show()
                                    btnRegister.isEnabled = true
                                }
                        } else {
                            Toast.makeText(this, "Lỗi: Không lấy được UID", Toast.LENGTH_SHORT).show()
                            btnRegister.isEnabled = true
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Lỗi đăng ký: ${it.message}", Toast.LENGTH_SHORT).show()
                        btnRegister.isEnabled = true
                    }
            } else {
                Toast.makeText(this, "Vui lòng nhập đầy đủ và mật khẩu >= 6 ký tự", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
package live.videosdk.rtc.android.kotlin.Common.Activity

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import live.videosdk.rtc.android.kotlin.AdminActivity
import live.videosdk.rtc.android.kotlin.R
import live.videosdk.rtc.android.kotlin.auth.LoginActivity
import java.io.ByteArrayOutputStream
import java.io.InputStream

class AdminProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var etAdminEmailProfile: EditText
    private lateinit var etAdminNameProfile: EditText
    private lateinit var etAdminNewPassword: EditText
    private lateinit var tvAdminNameHeader: TextView
    private lateinit var tvAdminEmailHeader: TextView
    private lateinit var imgAdminAvatar: ImageView

    // BỘ LỌC CHỌN ẢNH TỪ ĐIỆN THOẠI
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            imgAdminAvatar.setImageURI(uri) // Hiển thị tạm ảnh vừa chọn
            uploadImageToFirestoreAsBase64(uri) // Gọi hàm lưu ảnh dạng Base64
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_profile)

        // 1. Cấu hình Toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbarAdminProfile)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Cá Nhân Quản Trị"
        toolbar.setNavigationOnClickListener { finish() }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance() // KHÔNG CÒN DÙNG STORAGE

        // 2. Ánh xạ View từ XML
        etAdminEmailProfile = findViewById(R.id.etAdminEmailProfile)
        etAdminNameProfile = findViewById(R.id.etAdminNameProfile)
        etAdminNewPassword = findViewById(R.id.etAdminNewPassword)
        tvAdminNameHeader = findViewById(R.id.tvAdminNameHeader)
        tvAdminEmailHeader = findViewById(R.id.tvAdminEmailHeader)
        imgAdminAvatar = findViewById(R.id.imgAdminAvatar)

        val btnSaveAdminProfile = findViewById<Button>(R.id.btnSaveAdminProfile)
        val btnAdminLogout = findViewById<Button>(R.id.btnAdminLogout)

        // SỰ KIỆN CLICK VÀO ẢNH ĐỂ CHỌN ẢNH
        imgAdminAvatar.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        // 3. Tải thông tin Admin từ Firebase
        loadAdminProfile()

        // 4. Sự kiện Lưu thông tin
        btnSaveAdminProfile.setOnClickListener {
            saveAdminProfile()
        }

        // 5. Sự kiện Đăng xuất
        btnAdminLogout.setOnClickListener {
            auth.signOut()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        // 6. Xử lý thanh điều hướng đáy (Bottom Navigation của Admin)
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavAdminProfile)
        bottomNav.selectedItemId = R.id.nav_admin_history // Bật sáng icon Cá nhân

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_call -> {
                    startActivity(Intent(this, AdminCreateOrJoinActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_admin_users -> {
                    startActivity(Intent(this, AdminActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_admin_history -> {
                    true
                }
                else -> false
            }
        }
    }

    private fun loadAdminProfile() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("Users").document(uid).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val email = document.getString("email") ?: auth.currentUser?.email
                    val name = document.getString("name") ?: ""

                    // --- LẤY CHUỖI BASE64 TỪ FIRESTORE VÀ CHUYỂN LẠI THÀNH ẢNH ---
                    val avatarBase64 = document.getString("avatarBase64")
                    if (!avatarBase64.isNullOrEmpty()) {
                        try {
                            val decodedString = Base64.decode(avatarBase64, Base64.DEFAULT)
                            val decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                            imgAdminAvatar.setImageBitmap(decodedByte)
                        } catch (e: Exception) {
                            Toast.makeText(this, "Lỗi hiển thị ảnh", Toast.LENGTH_SHORT).show()
                        }
                    }

                    etAdminEmailProfile.setText(email)
                    etAdminNameProfile.setText(name)
                    tvAdminNameHeader.text = name
                    tvAdminEmailHeader.text = email
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi tải thông tin Admin", Toast.LENGTH_SHORT).show()
            }
    }

    // --- HÀM CHUYỂN ẢNH THÀNH CHUỖI BASE64 VÀ LƯU VÀO FIRESTORE ---
    private fun uploadImageToFirestoreAsBase64(uri: Uri) {
        val uid = auth.currentUser?.uid ?: return

        Toast.makeText(this, "Đang xử lý ảnh...", Toast.LENGTH_SHORT).show()

        try {
            // Đọc ảnh từ Uri
            val imageStream: InputStream? = contentResolver.openInputStream(uri)
            val selectedImage = BitmapFactory.decodeStream(imageStream)

            // Nén ảnh chất lượng 50%
            val baos = ByteArrayOutputStream()
            selectedImage.compress(Bitmap.CompressFormat.JPEG, 50, baos)
            val b = baos.toByteArray()

            // Chuyển thành chuỗi Base64
            val encodedImage = Base64.encodeToString(b, Base64.DEFAULT)

            // Lưu vào Firestore
            db.collection("Users").document(uid).update("avatarBase64", encodedImage)
                .addOnSuccessListener {
                    Toast.makeText(this, "Cập nhật ảnh đại diện thành công!", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Lỗi lưu ảnh vào Database!", Toast.LENGTH_SHORT).show()
                }

        } catch (e: Exception) {
            Toast.makeText(this, "Lỗi khi xử lý ảnh!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveAdminProfile() {
        val uid = auth.currentUser?.uid ?: return
        val newName = etAdminNameProfile.text.toString().trim()
        val newPassword = etAdminNewPassword.text.toString().trim()

        if (newName.isEmpty()) {
            Toast.makeText(this, "Tên không được để trống", Toast.LENGTH_SHORT).show()
            return
        }

        db.collection("Users").document(uid)
            .update("name", newName)
            .addOnSuccessListener {
                tvAdminNameHeader.text = newName

                if (newPassword.isNotEmpty()) {
                    if (newPassword.length < 6) {
                        Toast.makeText(this, "Mật khẩu phải từ 6 ký tự trở lên", Toast.LENGTH_SHORT).show()
                        return@addOnSuccessListener
                    }
                    auth.currentUser?.updatePassword(newPassword)?.addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Toast.makeText(this, "Cập nhật Tên và Mật khẩu Admin thành công!", Toast.LENGTH_SHORT).show()
                            etAdminNewPassword.setText("")
                        } else {
                            Toast.makeText(this, "Lỗi! Bạn cần Đăng xuất và Đăng nhập lại để đổi mật khẩu.", Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    Toast.makeText(this, "Cập nhật thông tin Admin thành công!", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi cập nhật tên Admin!", Toast.LENGTH_SHORT).show()
            }
    }
}
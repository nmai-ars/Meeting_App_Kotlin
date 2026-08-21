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
import live.videosdk.rtc.android.kotlin.R
import live.videosdk.rtc.android.kotlin.auth.LoginActivity
import java.io.ByteArrayOutputStream
import java.io.InputStream

class ProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var etEmailProfile: EditText
    private lateinit var etNameProfile: EditText
    private lateinit var etNewPassword: EditText
    private lateinit var tvUserNameHeader: TextView
    private lateinit var tvUserEmailHeader: TextView
    private lateinit var imgAvatar: ImageView

    // --- BỘ LỌC CHỌN ẢNH TỪ ĐIỆN THOẠI ---
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            imgAvatar.setImageURI(uri) // Hiển thị tạm ảnh vừa chọn
            uploadImageToFirestoreAsBase64(uri) // Gọi hàm lưu ảnh dưới dạng chuỗi
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        val toolbar = findViewById<Toolbar>(R.id.toolbarProfile)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Trang Cá Nhân"
        toolbar.setNavigationOnClickListener { finish() }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance() // KHÔNG CÒN DÙNG STORAGE NỮA

        etEmailProfile = findViewById(R.id.etEmailProfile)
        etNameProfile = findViewById(R.id.etNameProfile)
        etNewPassword = findViewById(R.id.etNewPassword)
        tvUserNameHeader = findViewById(R.id.tvUserNameHeader)
        tvUserEmailHeader = findViewById(R.id.tvUserEmailHeader)

        imgAvatar = findViewById(R.id.imgAvatar)
        imgAvatar.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        val btnSaveProfile = findViewById<Button>(R.id.btnSaveProfile)
        val btnLogout = findViewById<Button>(R.id.btnLogout)

        loadUserProfile()

        btnSaveProfile.setOnClickListener { saveUserProfile() }

        btnLogout.setOnClickListener {
            auth.signOut()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNav.selectedItemId = R.id.nav_profile
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_call -> {
                    startActivity(Intent(this, CreateOrJoinActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_history -> {
                    startActivity(Intent(this, HistoryActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_profile -> true
                else -> false
            }
        }
    }

    private fun loadUserProfile() {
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
                            imgAvatar.setImageBitmap(decodedByte)
                        } catch (e: Exception) {
                            Toast.makeText(this, "Lỗi hiển thị ảnh", Toast.LENGTH_SHORT).show()
                        }
                    }

                    etEmailProfile.setText(email)
                    etNameProfile.setText(name)
                    tvUserNameHeader.text = name
                    tvUserEmailHeader.text = email
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi tải thông tin", Toast.LENGTH_SHORT).show()
            }
    }

    // --- HÀM CHUYỂN ẢNH THÀNH CHUỖI BASE64 VÀ LƯU VÀO FIRESTORE ---
    private fun uploadImageToFirestoreAsBase64(uri: Uri) {
        val uid = auth.currentUser?.uid ?: return

        Toast.makeText(this, "Đang xử lý ảnh...", Toast.LENGTH_SHORT).show()

        try {
            // 1. Đọc ảnh từ Uri
            val imageStream: InputStream? = contentResolver.openInputStream(uri)
            val selectedImage = BitmapFactory.decodeStream(imageStream)

            // 2. Nén ảnh lại (Rất quan trọng vì Firestore giới hạn 1MB mỗi document)
            val baos = ByteArrayOutputStream()
            // Nén chất lượng xuống 50% để đảm bảo chuỗi không quá nặng
            selectedImage.compress(Bitmap.CompressFormat.JPEG, 50, baos)
            val b = baos.toByteArray()

            // 3. Chuyển thành chuỗi Base64
            val encodedImage = Base64.encodeToString(b, Base64.DEFAULT)

            // 4. Lưu chuỗi này vào trường "avatarBase64" trong Firestore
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

    private fun saveUserProfile() {
        val uid = auth.currentUser?.uid ?: return
        val newName = etNameProfile.text.toString().trim()
        val newPassword = etNewPassword.text.toString().trim()

        if (newName.isEmpty()) {
            Toast.makeText(this, "Tên không được để trống", Toast.LENGTH_SHORT).show()
            return
        }

        db.collection("Users").document(uid)
            .update("name", newName)
            .addOnSuccessListener {
                tvUserNameHeader.text = newName

                if (newPassword.isNotEmpty()) {
                    if (newPassword.length < 6) {
                        Toast.makeText(this, "Mật khẩu phải có ít nhất 6 ký tự", Toast.LENGTH_SHORT).show()
                        return@addOnSuccessListener
                    }
                    auth.currentUser?.updatePassword(newPassword)?.addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Toast.makeText(this, "Cập nhật Tên và Mật khẩu thành công!", Toast.LENGTH_SHORT).show()
                            etNewPassword.setText("")
                        } else {
                            Toast.makeText(this, "Lỗi đổi mật khẩu! Bạn cần Đăng xuất và Đăng nhập lại để thực hiện.", Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    Toast.makeText(this, "Cập nhật thông tin thành công!", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi cập nhật tên!", Toast.LENGTH_SHORT).show()
            }
    }
}
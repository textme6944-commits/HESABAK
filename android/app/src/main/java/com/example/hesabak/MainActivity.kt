package com.example.hesabak

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val textView = TextView(this).apply {
            text = "حسابک\n\nسلام! من اولین نسخه هستم."
            textSize = 24f
            setPadding(48, 48, 48, 48)
        }
        setContentView(textView)
    }
}

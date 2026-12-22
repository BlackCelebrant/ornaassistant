package com.lloir.ornaassistant.presentation.ui

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import com.lloir.ornaassistant.domain.language.LanguageManager

abstract class BaseActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        // Hilt activity injection happens after the context is attached.
        super.attachBaseContext(LanguageManager(newBase).applyAppLanguage(newBase))
    }
}

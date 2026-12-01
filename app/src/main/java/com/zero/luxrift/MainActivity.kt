package com.zero.luxrift

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager

class MainActivity : Activity() {
    private lateinit var game: LuxriftView
    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = android.graphics.Color.rgb(5, 7, 16)
        window.navigationBarColor = android.graphics.Color.rgb(5, 7, 16)
        immersive()
        game = LuxriftView(this)
        setContentView(game)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }
    override fun onPause() { super.onPause(); if (::game.isInitialized) game.pauseFromLifecycle() }
    override fun onResume() { super.onResume(); if (::game.isInitialized) game.resumeFromLifecycle(); immersive() }
    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (!::game.isInitialized || !game.handleBack()) super.onBackPressed()
    }
}

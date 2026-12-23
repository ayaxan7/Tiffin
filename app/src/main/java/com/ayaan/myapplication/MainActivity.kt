package com.ayaan.myapplication

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayaan.myapplication.data.*
import com.ayaan.myapplication.ui.theme.TiffinTheme
import java.util.UUID

class MainActivity : ComponentActivity() {
    private lateinit var session: String
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = savedInstanceState?.getString("session_id") ?: UUID.randomUUID().toString()
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val repository = MembershipRepository(applicationContext.membershipStore)
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
                TiffinViewModel(KitchenRepository(assets), repository, extras.createSavedStateHandle(), LogcatAnalytics(), session) as T
        }
        setContent { TiffinTheme { val vm: TiffinViewModel = viewModel(factory = factory); TiffinApp(vm) } }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("session_id", session)
        super.onSaveInstanceState(outState)
    }
}

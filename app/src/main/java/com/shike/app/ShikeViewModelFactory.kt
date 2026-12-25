package com.shike.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.shike.app.feature.reflect.ReflectViewModel
import com.shike.app.feature.today.TodayViewModel
import com.shike.app.feature.vault.VaultViewModel

class ShikeViewModelFactory(
    private val container: ShikeContainer,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(MainViewModel::class.java) -> MainViewModel(container) as T
        modelClass.isAssignableFrom(TodayViewModel::class.java) -> TodayViewModel(container) as T
        modelClass.isAssignableFrom(ReflectViewModel::class.java) -> ReflectViewModel(container) as T
        modelClass.isAssignableFrom(VaultViewModel::class.java) -> VaultViewModel(container) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

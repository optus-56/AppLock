package com.lockly.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import com.lockly.app.LocklyApplication

/**
 * Minimal ViewModel factory that hands each ViewModel the application container.
 */
fun <VM : ViewModel> locklyViewModelFactory(
    create: (LocklyApplication) -> VM,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val application = requireNotNull(extras[APPLICATION_KEY]) {
            "LocklyApplication is missing from CreationExtras"
        } as LocklyApplication
        return create(application) as T
    }
}

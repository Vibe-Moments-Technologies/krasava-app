package com.jetbrains.kmpapp.screens.components

import com.jetbrains.kmpapp.data.storage.AndroidContextProvider
import android.view.inputmethod.InputMethodManager

/** Android: скрыть клавиатуру через InputMethodManager. */
actual fun forceHideKeyboard() {
    val ctx = AndroidContextProvider.context ?: return
    val imm = ctx.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
        as? InputMethodManager ?: return
    // AndroidContextProvider.context — это Application: приведение к Activity
    // всегда даёт null. Берём реальную Activity из lifecycle-холдера.
    val activity = AndroidActivityHolder.current
    val decorView = activity?.window?.decorView
        ?: activity?.currentFocus
    val windowToken = decorView?.windowToken ?: return
    imm.hideSoftInputFromWindow(windowToken, 0)
}

package com.buddyapps.ehreader.ui.reader

/**
 * Ponte entre a Activity e o leitor. As teclas de volume são tratadas pelo
 * sistema antes de chegar à View, então o leitor registra o callback aqui e
 * a Activity consome o evento em [android.app.Activity.dispatchKeyEvent].
 */
object ReaderVolumeKeys {
    @Volatile
    private var onTurn: ((forward: Boolean) -> Unit)? = null

    fun bind(handler: ((forward: Boolean) -> Unit)?) {
        onTurn = handler
    }

    fun isActive(): Boolean = onTurn != null

    fun turn(forward: Boolean): Boolean {
        val handler = onTurn ?: return false
        handler(forward)
        return true
    }
}

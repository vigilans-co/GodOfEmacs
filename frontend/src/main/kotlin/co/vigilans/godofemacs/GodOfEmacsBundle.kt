package co.vigilans.godofemacs

import com.intellij.DynamicBundle
import org.jetbrains.annotations.Nls
import org.jetbrains.annotations.PropertyKey

internal const val BUNDLE = "messages.GodOfEmacsBundle"

internal object GodOfEmacsBundle : DynamicBundle(GodOfEmacsBundle::class.java, BUNDLE) {
    @Nls
    fun message(@PropertyKey(resourceBundle = BUNDLE) key: String, vararg params: Any): String =
        getMessage(key, *params)
}
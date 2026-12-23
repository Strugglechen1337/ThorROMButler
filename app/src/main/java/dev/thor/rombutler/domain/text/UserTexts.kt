package dev.thor.rombutler.domain.text

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import dev.thor.rombutler.R
import java.io.IOException

/**
 * App language for texts created outside of the screens: log entries and
 * error messages. Tests use an implementation without Android.
 */
interface UserTexts {

    fun get(@StringRes id: Int, vararg args: Any): String

    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String

    /** What the user reads about [error]. */
    fun describe(error: Throwable): String =
        if (error is UserFacingException) {
            get(error.textId, *error.args)
        } else {
            error.message ?: get(R.string.error_unknown)
        }
}

/**
 * Failure the user gets to see. Carries a string resource instead of a text,
 * so low-level code stays free of Android and of a fixed language; the
 * message is resolved by [UserTexts.describe].
 */
open class UserFacingException(
    @param:StringRes val textId: Int,
    vararg val args: Any,
    cause: Throwable? = null,
) : IOException("User-facing error ${args.joinToString()}", cause)

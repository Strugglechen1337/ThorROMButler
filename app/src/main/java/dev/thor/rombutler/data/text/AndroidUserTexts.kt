package dev.thor.rombutler.data.text

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.thor.rombutler.domain.text.UserTexts
import javax.inject.Inject
import javax.inject.Singleton

/** [UserTexts] from the string resources, in the language chosen for the app. */
@Singleton
class AndroidUserTexts @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : UserTexts {

    override fun get(id: Int, vararg args: Any): String = context.getString(id, *args)

    override fun plural(id: Int, count: Int, vararg args: Any): String =
        context.resources.getQuantityString(id, count, *args)
}

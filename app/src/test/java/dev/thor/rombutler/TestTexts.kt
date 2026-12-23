package dev.thor.rombutler

import dev.thor.rombutler.domain.text.UserTexts
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** The app's real texts for JVM tests, read from the resource files. */
class TestTexts(resourceDir: String) : UserTexts {

    private val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/res/$resourceDir/strings.xml"))

    override fun get(id: Int, vararg args: Any): String {
        val name = nameOf(R.string::class.java, id)
        return format(element("string", name).textContent, args)
    }

    override fun plural(id: Int, count: Int, vararg args: Any): String {
        val items = element("plurals", nameOf(R.plurals::class.java, id)).getElementsByTagName("item")
        val quantity = if (count == 1) "one" else "other"
        val item = (0 until items.length).map { items.item(it) as Element }
            .first { it.getAttribute("quantity") == quantity }
        return format(item.textContent, args)
    }

    private fun element(tag: String, name: String): Element {
        val elements = document.getElementsByTagName(tag)
        return (0 until elements.length).map { elements.item(it) as Element }
            .first { it.getAttribute("name") == name }
    }

    private fun nameOf(type: Class<*>, id: Int): String =
        type.fields.first { it.getInt(null) == id }.name

    private fun format(text: String, args: Array<out Any>): String =
        text.replace("\\'", "'").let { if (args.isEmpty()) it else String.format(Locale.ROOT, it, *args) }

    companion object {
        val German = TestTexts("values-de")
        val English = TestTexts("values")
    }
}

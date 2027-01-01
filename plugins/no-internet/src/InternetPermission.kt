package nointernet

import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

const val INTERNET_PERMISSION = "android.permission.INTERNET"

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
private val PERMISSION_TAGS = listOf("uses-permission", "uses-permission-sdk-23")

fun declaresInternetPermission(manifestXml: String): Boolean {
  val manifest = parse(manifestXml)
  return PERMISSION_TAGS.any { tag ->
    manifest.elements(tag).any { it.getAttributeNS(ANDROID_NAMESPACE, "name") == INTERNET_PERMISSION }
  }
}

private fun parse(xml: String): Element {
  val factory = DocumentBuilderFactory.newInstance().apply {
    isNamespaceAware = true
    setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
  }
  return factory.newDocumentBuilder().parse(InputSource(StringReader(xml))).documentElement
}

private fun Element.elements(tag: String): List<Element> {
  val nodes = getElementsByTagName(tag)
  return List(nodes.length, nodes::item).filterIsInstance<Element>()
}

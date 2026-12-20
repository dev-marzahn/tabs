import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.w3c.dom.Element
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

object NoInternetPermissionCheck {
  const val FORBIDDEN_PERMISSION = "android.permission.INTERNET"
  private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
  private val PERMISSION_TAGS = setOf("uses-permission", "uses-permission-sdk-23")

  fun verifyManifest(xml: String, modulePath: String) {
    val factory = DocumentBuilderFactory.newInstance().apply {
      isNamespaceAware = true
      setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
      setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }
    val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
    for (tag in PERMISSION_TAGS) {
      val nodes = document.getElementsByTagName(tag)
      for (index in 0 until nodes.length) {
        val element = nodes.item(index) as? Element ?: continue
        val permission = element.getAttributeNS(ANDROID_NS, "name")
        if (permission == FORBIDDEN_PERMISSION) {
          throw GradleException(
            "Merged manifest for $modulePath declares forbidden permission $FORBIDDEN_PERMISSION",
          )
        }
      }
    }
  }
}

@CacheableTask
abstract class VerifyNoInternetPermissionTask : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val mergedManifest: RegularFileProperty

  @get:Input
  abstract val modulePath: Property<String>

  @get:OutputFile
  abstract val reportFile: RegularFileProperty

  @TaskAction
  fun verify() {
    val manifestXml = mergedManifest.get().asFile.readText()
    NoInternetPermissionCheck.verifyManifest(manifestXml, modulePath.get())
    val report = reportFile.get().asFile
    report.parentFile.mkdirs()
    report.writeText("ok\n")
  }
}

internal fun Project.registerNoInternetPermissionCheck(
  variantName: String,
  mergedManifestFile: Provider<RegularFile>,
) {
  val taskName = "verifyNoInternetPermission${variantName.replaceFirstChar(Char::uppercase)}"
  val verifyTask = tasks.register<VerifyNoInternetPermissionTask>(taskName) {
    mergedManifest.set(mergedManifestFile)
    modulePath.set(project.path)
    reportFile.set(layout.buildDirectory.file("reports/no-internet/$variantName.txt"))
  }
  tasks.named("check").configure {
    dependsOn(verifyTask)
  }
  tasks.named("fastCheck").configure {
    dependsOn(verifyTask)
  }
}

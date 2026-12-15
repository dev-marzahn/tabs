import org.gradle.api.JavaVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

internal object JvmLevel {
  val java: JavaVersion = JavaVersion.VERSION_11
  val kotlin: JvmTarget = JvmTarget.JVM_11
}

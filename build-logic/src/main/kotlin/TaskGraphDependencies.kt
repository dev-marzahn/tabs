import org.gradle.api.Task
import org.gradle.api.execution.TaskExecutionGraph

internal fun TaskExecutionGraph.allDependenciesOf(task: Task): Set<Task> {
  val found = mutableSetOf<Task>()
  val unvisited = ArrayDeque(listOf(task))
  while (unvisited.isNotEmpty()) {
    unvisited += getDependencies(unvisited.removeFirst()).filter(found::add)
  }
  return found
}

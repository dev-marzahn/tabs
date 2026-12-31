package dev.marzahn.tabs.ui.stock

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.showPassingSnackbar
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_refill_saved
import dev.marzahn.tabs.ui.resources.add_refill_saved_from_today
import dev.marzahn.tabs.ui.resources.add_refill_stock_stopped
import dev.marzahn.tabs.ui.resources.low_stock_warning_saved
import dev.marzahn.tabs.ui.resources.low_stock_warning_stock_stopped
import dev.marzahn.tabs.ui.resources.stock_count_saved
import dev.marzahn.tabs.ui.resources.stock_medication_gone
import dev.marzahn.tabs.ui.resources.stock_refill_removed
import dev.marzahn.tabs.ui.resources.stock_stopped
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal enum class StockChange(val message: StringResource, val levelWording: StockWording) {
  CountSet(Res.string.stock_count_saved, StockWording.Spoken),
  RefillAdded(Res.string.add_refill_saved, StockWording.Shown),
  RefillRemoved(Res.string.stock_refill_removed, StockWording.Shown),
}

internal sealed interface StockNotice {
  val screen: TabsRoute

  sealed interface NothingSaved : StockNotice

  data class Changed(
    val medicationId: Long,
    val change: StockChange,
    val level: StockLevel,
    val unit: String,
  ) : StockNotice {
    override val screen = Stock(medicationId)
  }

  data class RefillAddedFromToday(val medication: Medication, val level: StockLevel) : StockNotice {
    override val screen = Home
  }

  data class RefillNotAdded(override val screen: TabsRoute) : NothingSaved

  data class LowStockWarningSaved(val medicationId: Long) : StockNotice {
    override val screen = Stock(medicationId)
  }

  data class LowStockWarningNotChanged(val medicationId: Long) : NothingSaved {
    override val screen = EditMedication(medicationId)
  }

  data class Stopped(val medicationId: Long, val medicationName: String) : StockNotice {
    override val screen = EditMedication(medicationId)
  }

  data object MedicationGone : NothingSaved {
    override val screen = Medications
  }
}

internal data class PostedStockNotice(val id: Long, val notice: StockNotice, val screen: TabsRoute = notice.screen)

internal class StockNoticeHolder {
  private var nextId = 1L
  private val _posted = MutableStateFlow<PostedStockNotice?>(null)
  val posted: StateFlow<PostedStockNotice?> = _posted.asStateFlow()

  fun post(notice: StockNotice) {
    _posted.value = PostedStockNotice(id = nextId++, notice = notice)
  }

  fun consume(id: Long) = dropIf { it.id == id }

  fun dropFor(screen: TabsRoute) = dropIf { it.screen == screen }

  fun moveToToday() = _posted.update { current ->
    current?.takeIf { it.screen == Home || it.notice is StockNotice.NothingSaved }?.copy(screen = Home)
  }

  private fun dropIf(isDone: (PostedStockNotice) -> Boolean) = _posted.update { it?.takeUnless(isDone) }
}

internal class ScreenStockNotices(
  private val screen: TabsRoute,
  private val holder: StockNoticeHolder,
) : ViewModel() {
  val posted: Flow<PostedStockNotice?> = holder.posted.map { current ->
    current?.takeIf { it.screen == screen }
  }

  fun consume(id: Long) = holder.consume(id)

  override fun onCleared() = holder.dropFor(screen)
}

@Composable
internal fun StockNoticeSnackbarEffect(
  screen: TabsRoute,
  host: SnackbarHostState,
  holder: StockNoticeHolder = koinInject(),
  notices: ScreenStockNotices = viewModel { ScreenStockNotices(screen, holder) },
) {
  val current by notices.posted.collectAsStateWithLifecycle(initialValue = null)
  val posted = current ?: return
  val message = stockNoticeMessage(posted.notice)
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  LaunchedEffect(lifecycle, posted.id) {
    host.showPassingSnackbar(message, lifecycle) { notices.consume(posted.id) }
  }
}

@Composable
internal fun stockNoticeMessage(notice: StockNotice): String = when (notice) {
  is StockNotice.Changed ->
    stringResource(notice.change.message, formatStockLeft(notice.level, notice.unit, notice.change.levelWording))
  is StockNotice.RefillAddedFromToday -> stringResource(
    Res.string.add_refill_saved_from_today,
    notice.medication.name,
    formatStockLeft(notice.level, notice.medication.unit, StockChange.RefillAdded.levelWording),
  )
  is StockNotice.RefillNotAdded -> stringResource(Res.string.add_refill_stock_stopped)
  is StockNotice.LowStockWarningSaved -> stringResource(Res.string.low_stock_warning_saved)
  is StockNotice.LowStockWarningNotChanged -> stringResource(Res.string.low_stock_warning_stock_stopped)
  is StockNotice.Stopped -> stringResource(Res.string.stock_stopped, notice.medicationName)
  StockNotice.MedicationGone -> stringResource(Res.string.stock_medication_gone)
}

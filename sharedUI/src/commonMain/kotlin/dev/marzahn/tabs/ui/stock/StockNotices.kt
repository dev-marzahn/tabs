package dev.marzahn.tabs.ui.stock

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_count_saved
import dev.marzahn.tabs.ui.resources.stock_medication_gone
import dev.marzahn.tabs.ui.resources.stock_stopped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal enum class StockNoticePlace {
  Stock,
  EditMedication,
  Medications,
}

internal sealed interface StockNotice {
  val place: StockNoticePlace

  data class CountSaved(val level: StockLevel, val unit: String) : StockNotice {
    override val place = StockNoticePlace.Stock
  }

  data class Stopped(val medicationName: String) : StockNotice {
    override val place = StockNoticePlace.EditMedication
  }

  data object MedicationGone : StockNotice {
    override val place = StockNoticePlace.Medications
  }
}

internal data class PostedStockNotice(val id: Long, val notice: StockNotice)

internal class StockNoticeHolder {
  private var nextId = 1L
  private val _posted = MutableStateFlow<PostedStockNotice?>(null)
  val posted: StateFlow<PostedStockNotice?> = _posted.asStateFlow()

  fun post(notice: StockNotice) {
    _posted.value = PostedStockNotice(id = nextId++, notice = notice)
  }

  fun consume(id: Long) {
    _posted.update { current -> current?.takeUnless { it.id == id } }
  }
}

@Composable
internal fun StockNoticeSnackbarEffect(place: StockNoticePlace, host: SnackbarHostState) {
  val holder = koinInject<StockNoticeHolder>()
  val current by holder.posted.collectAsStateWithLifecycle()
  val posted = current?.takeIf { it.notice.place == place } ?: return
  val message = stockNoticeMessage(posted.notice)
  LaunchedEffect(posted.id) {
    try {
      host.showSnackbar(message)
    } finally {
      holder.consume(posted.id)
    }
  }
}

@Composable
private fun stockNoticeMessage(notice: StockNotice): String = when (notice) {
  is StockNotice.CountSaved -> stringResource(
    Res.string.stock_count_saved,
    formatStockLeft(notice.level, notice.unit, StockWording.Spoken),
  )
  is StockNotice.Stopped -> stringResource(Res.string.stock_stopped, notice.medicationName)
  StockNotice.MedicationGone -> stringResource(Res.string.stock_medication_gone)
}

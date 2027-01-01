package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.tabs.logic.stock.StartedStockChangeResult
import dev.marzahn.tabs.logic.stock.StockChangeResult
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal abstract class MedicationStockViewModel<S : Any, State, Effect>(
  private val stock: Flow<MedicationStock<S>>,
  private val noticeHolder: StockNoticeHolder,
  loading: State,
  private val failed: State,
  private val medicationGone: Effect,
) : ViewModel() {
  protected val currentState = MutableStateFlow(loading)
  val uiState: StateFlow<State> = currentState.asStateFlow()

  private val _effects = Channel<Effect>(Channel.BUFFERED)
  val effects: Flow<Effect> = _effects.receiveAsFlow()

  private var following: Job? = null

  protected abstract suspend fun onRead(read: MedicationStock.Kept<S>)

  protected abstract fun leaveWithoutStock()

  protected fun follow() {
    following = viewModelScope.launch {
      runCatchingNonCancellation {
        stock.collect { read ->
          when (read) {
            is MedicationStock.Kept -> onRead(read)
            MedicationStock.MedicationGone -> leaveWithoutMedication()
          }
        }
      }.onFailure { currentState.value = failed }
    }
  }

  protected fun change(
    change: suspend () -> StartedStockChangeResult,
    onSaved: () -> Unit,
    onFailure: () -> Unit,
  ) {
    following?.cancel()
    viewModelScope.launch {
      when (runCatchingNonCancellation { change() }.getOrNull()) {
        StockChangeResult.Saved -> onSaved()
        StockChangeResult.MedicationGone -> leaveWithoutMedication()
        StartedStockChangeResult.StockStopped -> leaveWithoutStock()
        null -> {
          follow()
          onFailure()
        }
      }
    }
  }

  protected fun leave(notice: StockNotice, effect: Effect) {
    post(notice)
    send(effect)
  }

  protected fun post(notice: StockNotice) = noticeHolder.post(notice)

  protected fun send(effect: Effect) {
    _effects.trySend(effect)
  }

  private fun leaveWithoutMedication() = leave(StockNotice.MedicationGone, medicationGone)
}

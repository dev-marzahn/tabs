package dev.marzahn.tabs.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch

@RunWith(AndroidJUnit4::class)
class PlantedHangInstrumentedTest {
  @Test
  fun neverEnds() = CountDownLatch(1).await()
}

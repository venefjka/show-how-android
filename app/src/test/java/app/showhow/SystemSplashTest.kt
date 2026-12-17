package app.showhow

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemSplashTest {
    @Test fun fastStartupMakesTimeForUnfold() {
        assertTrue(keepSystemSplash(200L, libraryReady = true, playUnfold = true))
        assertTrue(keepSystemSplash(799L, libraryReady = true, playUnfold = true))
        assertFalse(keepSystemSplash(800L, libraryReady = true, playUnfold = true))
    }

    @Test fun slowStartupHandsOffAtOneSecond() {
        assertTrue(keepSystemSplash(999L, libraryReady = false, playUnfold = true))
        assertFalse(keepSystemSplash(1000L, libraryReady = false, playUnfold = true))
    }

    @Test fun staticSplashExitsWhenLibraryIsReady() {
        assertTrue(keepSystemSplash(200L, libraryReady = false, playUnfold = false))
        assertFalse(keepSystemSplash(200L, libraryReady = true, playUnfold = false))
        assertFalse(keepSystemSplash(1000L, libraryReady = false, playUnfold = false))
    }
}

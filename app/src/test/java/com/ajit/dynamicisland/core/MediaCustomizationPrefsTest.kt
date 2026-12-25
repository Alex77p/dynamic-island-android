package com.ajit.dynamicisland.core

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MediaCustomizationPrefsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = Prefs(context)

    @Before fun clearPreferences() {
        prefs.sp.edit().clear().commit()
    }

    @After fun restorePreferences() {
        prefs.sp.edit().clear().commit()
    }

    @Test fun ambientAlbumWaveDefaultsOffAndPersists() {
        assertFalse(prefs.ambientAlbumWave)
        prefs.set(Prefs.AMBIENT_ALBUM_WAVE, true)
        assertTrue(prefs.ambientAlbumWave)
    }

    @Test fun resetLookRestoresAmbientAlbumWaveDefault() {
        prefs.set(Prefs.AMBIENT_ALBUM_WAVE, true)
        prefs.resetLook()
        assertFalse(prefs.ambientAlbumWave)
    }
}

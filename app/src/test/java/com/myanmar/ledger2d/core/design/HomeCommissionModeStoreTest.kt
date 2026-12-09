package com.myanmar.ledger2d.core.design

import android.app.Application
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class HomeCommissionModeStoreTest {
    @Test fun modePersistsAcrossNewStoreInstances() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("home_commission_mode", Context.MODE_PRIVATE).edit().clear().commit()
        assertFalse(HomeCommissionModeStore(context).read())
        HomeCommissionModeStore(context).save(true)
        assertTrue(HomeCommissionModeStore(context).read())
        HomeCommissionModeStore(context).save(false)
        assertFalse(HomeCommissionModeStore(context).read())
    }
}

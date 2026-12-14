// ============================================================================
// QPulse Music — Android Application Entrypoint
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse

import android.app.Application
import com.qhiran.qpulse.core.RustCoreRepository

class QPulseApplication : Application() {

    lateinit var rustRepository: RustCoreRepository
        private set

    override fun onCreate() {
        super.onCreate()
        rustRepository = RustCoreRepository(applicationContext)
    }
}

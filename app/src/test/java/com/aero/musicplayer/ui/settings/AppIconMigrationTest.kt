package com.aero.musicplayer.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class AppIconMigrationTest {
    @Test fun migrationLeavesOnlyTheAeroLauncherEnabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageManager = context.packageManager
        val classic = ComponentName(context, "${context.packageName}.icon.Classic")
        val previouslySelected = ComponentName(context, "${context.packageName}.icon.Pearl")
        packageManager.setComponentEnabledSetting(classic, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        packageManager.setComponentEnabledSetting(previouslySelected, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)

        migrateToSingleAppIcon(context)

        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, packageManager.getComponentEnabledSetting(classic))
        LEGACY_APP_ICON_ALIASES.forEach { name ->
            assertEquals(
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                packageManager.getComponentEnabledSetting(ComponentName(context, "${context.packageName}.icon.$name")),
            )
        }
        val launchers = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
            0,
        )
        assertEquals(listOf(classic.className), launchers.map { it.activityInfo.name })
    }
}

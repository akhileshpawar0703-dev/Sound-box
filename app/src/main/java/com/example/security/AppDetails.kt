package com.example.security

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import com.example.domain.CurrencyFormatter
import com.example.domain.PermissionDescriptions

/** Everything the "App details" screen shows about this installed copy of PayChime. */
data class AppDetails(
  val appName: String,
  val versionName: String,
  val versionCode: Long,
  val buildNumber: Int,
  val commit: String,
  val buildDate: String,
  val isDebugBuild: Boolean,
  val packageName: String,
  val firstInstallMillis: Long,
  val lastUpdateMillis: Long,
  val androidRelease: String,
  val apiLevel: Int,
  val deviceName: String,
  val permissions: List<String>,
  val canSendOnline: Boolean,
  val cloudBackupOn: Boolean,
) {
  val buildTypeLabel: String
    get() = if (isDebugBuild) "Test build" else "Release"

  /** A plain-text summary, handy to paste into a message when asking for help. */
  fun asText(): String =
    buildString {
      appendLine("$appName $versionName (build $buildNumber, $commit)")
      appendLine("Built: $buildDate · $buildTypeLabel")
      appendLine("Version code: $versionCode")
      appendLine("Package: $packageName")
      appendLine("Installed: ${CurrencyFormatter.formatFullDateTime(firstInstallMillis)}")
      appendLine("Updated: ${CurrencyFormatter.formatFullDateTime(lastUpdateMillis)}")
      appendLine("Android $androidRelease (API $apiLevel) · $deviceName")
      appendLine("Internet access: ${if (canSendOnline) "YES" else "none"}")
      append("Cloud backup: ${if (cloudBackupOn) "on" else "off"}")
    }

  companion object {
    @Suppress("DEPRECATION")
    fun load(context: Context): AppDetails {
      val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
      val audit = PrivacyAudit.inspect(context)
      val device =
        listOf(Build.MANUFACTURER, Build.MODEL)
          .filter { !it.isNullOrBlank() }
          .joinToString(" ")
          .replaceFirstChar { it.uppercase() }
      return AppDetails(
        appName = "PayChime",
        versionName = info?.versionName ?: BuildConfig.VERSION_NAME,
        versionCode = info?.let { PackageInfoCompat.getLongVersionCode(it) } ?: BuildConfig.BUILD_NUMBER.toLong(),
        buildNumber = BuildConfig.BUILD_NUMBER,
        commit = BuildConfig.GIT_COMMIT,
        buildDate = BuildConfig.BUILD_DATE,
        isDebugBuild = BuildConfig.DEBUG,
        packageName = context.packageName,
        firstInstallMillis = info?.firstInstallTime ?: 0L,
        lastUpdateMillis = info?.lastUpdateTime ?: 0L,
        androidRelease = Build.VERSION.RELEASE ?: "?",
        apiLevel = Build.VERSION.SDK_INT,
        deviceName = device.ifBlank { "Android phone" },
        permissions =
          audit.permissions.filter { PermissionDescriptions.isWorthListing(it, context.packageName) }.sorted(),
        canSendOnline = audit.canSendOnline,
        cloudBackupOn = audit.cloudBackupOn,
      )
    }
  }
}

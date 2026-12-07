package com.example.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.domain.PrivacyRules

/** What this installed copy of the app is actually able to do, read from Android itself. */
data class PrivacyAuditReport(
  val canSendOnline: Boolean,
  val cloudBackupOn: Boolean,
  val permissions: List<String>,
)

object PrivacyAudit {
  @Suppress("DEPRECATION")
  fun inspect(context: Context): PrivacyAuditReport {
    val packageManager = context.packageManager
    val requested =
      runCatching {
          val info =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
              )
            } else {
              packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
          info.requestedPermissions?.toList().orEmpty()
        }
        .getOrDefault(emptyList())

    val backupOn = (context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
    return PrivacyAuditReport(
      canSendOnline = PrivacyRules.canSendOnline(requested),
      cloudBackupOn = backupOn,
      permissions = requested,
    )
  }
}

package com.example.domain

/** Whether an app, judged by the permissions it asks for, is able to send data over the internet. */
object PrivacyRules {
  private val onlinePermissions = setOf("android.permission.INTERNET")

  fun canSendOnline(requestedPermissions: Collection<String>): Boolean =
    requestedPermissions.any { it in onlinePermissions }
}

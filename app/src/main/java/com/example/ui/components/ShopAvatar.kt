package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ProfilePhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The shop's round picture: the saved photo, or the first letter of the shop name on blue. */
@Composable
fun ShopAvatar(
  storeName: String,
  photoVersion: Long,
  modifier: Modifier = Modifier,
  size: Dp = 48.dp,
  initialStyle: TextStyle = MaterialTheme.typography.titleLarge,
) {
  val context = LocalContext.current
  val photo by
    produceState<ImageBitmap?>(initialValue = null, photoVersion) {
      value =
        if (photoVersion == 0L) {
          null
        } else {
          withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(ProfilePhotoStore.file(context).path)?.asImageBitmap()
          }
        }
    }
  val initial = storeName.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "P"

  Box(
    modifier = modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
    contentAlignment = Alignment.Center,
  ) {
    val image = photo
    if (image != null) {
      Image(
        bitmap = image,
        contentDescription = stringResource(R.string.profile_photo_description),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Text(text = initial, style = initialStyle, color = MaterialTheme.colorScheme.onPrimary)
    }
  }
}

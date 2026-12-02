package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun OfflineErrorScreen(
  isOnline: Boolean,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme
  val backgroundBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          colorScheme.background,
          colorScheme.primaryContainer.copy(alpha = 0.25f),
          colorScheme.background,
        )
    )

  Box(
    modifier = modifier.fillMaxSize().background(backgroundBrush).padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 460.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(contentAlignment = Alignment.BottomEnd) {
        Surface(
          modifier = Modifier.size(112.dp),
          shape = RoundedCornerShape(28.dp),
          color = colorScheme.surface,
          tonalElevation = 4.dp,
          shadowElevation = 8.dp,
        ) {
          Image(
            painter = painterResource(id = R.drawable.funsky_logo),
            contentDescription = stringResource(id = R.string.logo_content_description),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().padding(10.dp).clip(RoundedCornerShape(20.dp)),
          )
        }

        Surface(
          modifier = Modifier.size(40.dp),
          shape = CircleShape,
          color = if (isOnline) colorScheme.secondary else colorScheme.primary,
          shadowElevation = 4.dp,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              painter = painterResource(id = if (isOnline) R.drawable.ic_wifi else R.drawable.ic_wifi_off),
              contentDescription = null,
              tint = colorScheme.onPrimary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = stringResource(id = R.string.offline_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )

          Spacer(modifier = Modifier.height(12.dp))

          Text(
            text = stringResource(id = R.string.offline_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          Spacer(modifier = Modifier.height(20.dp))

          Surface(
            shape = RoundedCornerShape(50),
            color =
              if (isOnline) {
                colorScheme.secondary.copy(alpha = 0.14f)
              } else {
                colorScheme.surfaceVariant.copy(alpha = 0.7f)
              },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                painter = painterResource(id = if (isOnline) R.drawable.ic_wifi else R.drawable.ic_wifi_off),
                contentDescription = null,
                tint = if (isOnline) colorScheme.secondary else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (isOnline) {
                    stringResource(id = R.string.offline_restored)
                  } else {
                    stringResource(id = R.string.offline_waiting)
                  },
                style = MaterialTheme.typography.labelMedium,
                color = if (isOnline) colorScheme.secondary else colorScheme.onSurfaceVariant,
              )
            }
          }

          Spacer(modifier = Modifier.height(24.dp))

          AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut()) {
            Button(
              onClick = onRetry,
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("retry_button"),
              shape = RoundedCornerShape(16.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = colorScheme.primary,
                  contentColor = colorScheme.onPrimary,
                ),
            ) {
              Icon(
                painter = painterResource(id = R.drawable.ic_refresh),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(id = R.string.retry_button),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }
  }
}

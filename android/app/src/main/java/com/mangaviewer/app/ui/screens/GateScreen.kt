package com.mangaviewer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.ui.components.expressive.EnterFromBottom
import com.mangaviewer.app.ui.components.expressive.pressScale

/** 18+ 门控：首次启动必须确认成年。 */
@Composable
fun GateScreen(onConfirm: () -> Unit) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val confirmInteraction = remember { MutableInteractionSource() }

    // 不可通过返回键绕过门控
    BackHandler(enabled = true) { }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
            .drawBehind {
                drawCircle(
                    color = cs.primaryContainer.copy(alpha = 0.35f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.88f, size.height * 0.10f),
                )
                drawCircle(
                    color = cs.secondaryContainer.copy(alpha = 0.30f),
                    radius = size.minDimension * 0.36f,
                    center = Offset(size.width * 0.08f, size.height * 0.86f),
                )
                drawCircle(
                    color = cs.tertiaryContainer.copy(alpha = 0.26f),
                    radius = size.minDimension * 0.22f,
                    center = Offset(size.width * 0.94f, size.height * 0.72f),
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EnterFromBottom(index = 0) {
                Surface(
                    shape = RoundedCornerShape(36.dp),
                    color = cs.primaryContainer,
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.22f)),
                    modifier = Modifier.size(112.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "18+",
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onPrimaryContainer,
                        )
                    }
                }
            }
            EnterFromBottom(index = 1) {
                Text(
                    text = s.gate.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 20.dp, start = 8.dp, end = 8.dp),
                )
            }
            EnterFromBottom(index = 2) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.padding(top = 16.dp).widthIn(max = 460.dp),
                ) {
                    Text(
                        text = s.gate.body1 + s.gate.body2,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
            EnterFromBottom(index = 3) {
                Column(
                    modifier = Modifier
                        .padding(top = 28.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onConfirm()
                        },
                        interactionSource = confirmInteraction,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .pressScale(confirmInteraction, 0.97f),
                    ) {
                        Text(
                            text = s.gate.confirm,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp),
                    ) {
                        Text(s.gate.leave, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

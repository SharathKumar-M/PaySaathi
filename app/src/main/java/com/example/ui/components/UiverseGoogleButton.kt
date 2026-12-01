// From Uiverse.io by Yaya12085 - https://uiverse.io/Yaya12085/sharp-quail-80
// MIT License, Copyright (c) Yaya12085 (Yaya Mohamed)

package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CharcoalAction
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.PearlWhite
import com.example.ui.theme.SoftDuskShadow
import com.example.ui.theme.TextPrimary

/**
 * Native Jetpack Compose adaptation of the Uiverse.io Google Sign-In button by Yaya12085.
 * Features official multicolor Google logo, press scale animation, and Soft Glass Luxury styling.
 */
@Composable
fun UiverseGoogleSignInButton(
    onClick: () -> Unit,
    isLoading: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "button_scale"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(enabled, isLoading) {
                if (enabled && !isLoading) {
                    detectTapGestures(
                        onPress = {
                            isPressed = true
                            tryAwaitRelease()
                            isPressed = false
                        },
                        onTap = {
                            if (!isLoading && enabled) {
                                onClick()
                            }
                        }
                    )
                }
            }
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = SoftDuskShadow,
                spotColor = SoftDuskShadow
            )
            .testTag("google_sign_in_button"),
        shape = CircleShape,
        color = PearlWhite,
        border = BorderStroke(1.2.dp, Color(0x352A2E33))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = DeepDuskBlue,
                    strokeWidth = 2.5.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Signing in with Google...",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            } else {
                GoogleMulticolorLogo(modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "Continue with Google",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Native official 4-color Google G logo vector path drawing.
 */
@Composable
fun GoogleMulticolorLogo(modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Blue right & center bar (#4285F4)
        drawPath(
            path = Path().apply {
                moveTo(w * 0.95f, h * 0.51f)
                cubicTo(w * 0.95f, h * 0.47f, w * 0.94f, h * 0.43f, w * 0.93f, h * 0.40f)
                lineTo(w * 0.50f, h * 0.40f)
                lineTo(w * 0.50f, h * 0.58f)
                lineTo(w * 0.75f, h * 0.58f)
                cubicTo(w * 0.74f, h * 0.65f, w * 0.70f, h * 0.71f, w * 0.64f, h * 0.75f)
                lineTo(w * 0.64f, h * 0.89f)
                lineTo(w * 0.81f, h * 0.89f)
                cubicTo(w * 0.91f, h * 0.80f, w * 0.95f, h * 0.67f, w * 0.95f, h * 0.51f)
                close()
            },
            color = Color(0xFF4285F4)
        )

        // Green bottom arc (#34A853)
        drawPath(
            path = Path().apply {
                moveTo(w * 0.50f, h * 0.96f)
                cubicTo(w * 0.63f, h * 0.96f, w * 0.73f, h * 0.92f, w * 0.81f, h * 0.85f)
                lineTo(w * 0.64f, h * 0.72f)
                cubicTo(w * 0.60f, h * 0.75f, w * 0.55f, h * 0.77f, w * 0.50f, h * 0.77f)
                cubicTo(w * 0.38f, h * 0.77f, w * 0.27f, h * 0.69f, w * 0.23f, h * 0.58f)
                lineTo(w * 0.06f, h * 0.58f)
                lineTo(w * 0.06f, h * 0.71f)
                cubicTo(w * 0.14f, h * 0.87f, w * 0.31f, h * 0.96f, w * 0.50f, h * 0.96f)
                close()
            },
            color = Color(0xFF34A853)
        )

        // Yellow left arc (#FBBC05)
        drawPath(
            path = Path().apply {
                moveTo(w * 0.23f, h * 0.58f)
                cubicTo(w * 0.21f, h * 0.53f, w * 0.21f, h * 0.47f, w * 0.23f, h * 0.42f)
                lineTo(w * 0.23f, h * 0.29f)
                lineTo(w * 0.06f, h * 0.29f)
                cubicTo(w * 0.02f, h * 0.37f, 0f, h * 0.43f, 0f, h * 0.50f)
                cubicTo(0f, h * 0.57f, w * 0.02f, h * 0.63f, w * 0.06f, h * 0.71f)
                lineTo(w * 0.23f, h * 0.58f)
                close()
            },
            color = Color(0xFFFBBC05)
        )

        // Red top arc (#EA4335)
        drawPath(
            path = Path().apply {
                moveTo(w * 0.50f, h * 0.23f)
                cubicTo(w * 0.57f, h * 0.23f, w * 0.63f, h * 0.25f, w * 0.68f, h * 0.30f)
                lineTo(w * 0.81f, h * 0.17f)
                cubicTo(w * 0.73f, h * 0.09f, w * 0.63f, h * 0.04f, w * 0.50f, h * 0.04f)
                cubicTo(w * 0.31f, h * 0.04f, w * 0.14f, h * 0.13f, w * 0.06f, h * 0.29f)
                lineTo(w * 0.23f, h * 0.42f)
                cubicTo(w * 0.27f, h * 0.31f, w * 0.38f, h * 0.23f, w * 0.50f, h * 0.23f)
                close()
            },
            color = Color(0xFFEA4335)
        )
    }
}

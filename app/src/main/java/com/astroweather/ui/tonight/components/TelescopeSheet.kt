package com.astroweather.ui.tonight.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import com.astroweather.data.model.TelescopeProfile
import com.astroweather.ui.theme.*
import androidx.compose.ui.res.stringResource
import com.astroweather.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelescopeSheet(
    currentProfile: TelescopeProfile?,
    onSave: (TelescopeProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var aperture by remember { mutableStateOf(currentProfile?.apertureMm?.toString() ?: "") }
    var focalLength by remember { mutableStateOf(currentProfile?.focalLengthMm?.toString() ?: "") }
    var eyepiece by remember { mutableStateOf(currentProfile?.eyepieceMm?.toString() ?: "") }

    val apertureInt = aperture.toIntOrNull()
    val focalLengthInt = focalLength.toIntOrNull()
    val eyepieceInt = eyepiece.toIntOrNull()

    val limMag = if (apertureInt != null && apertureInt > 0) {
        2.1 + 5 * kotlin.math.log10(apertureInt.toDouble())
    } else null

    val magnification = if (focalLengthInt != null && eyepieceInt != null && eyepieceInt > 0) {
        focalLengthInt / eyepieceInt
    } else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundPrimary,
        contentColor = TextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(32.dp)
                    .height(4.dp)
                    .background(Divider)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = stringResource(R.string.equipment_heading),
                style = SectionLabel.copy(letterSpacing = 1.5.sp)
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Aperture
            InputRow(
                label = stringResource(R.string.equipment_aperture),
                value = aperture,
                onValueChange = { aperture = it },
                placeholder = "150"
            )

            // Focal Length
            InputRow(
                label = stringResource(R.string.equipment_focal_length_optional),
                value = focalLength,
                onValueChange = { focalLength = it },
                placeholder = "750"
            )

            // Eyepiece
            InputRow(
                label = stringResource(R.string.equipment_eyepiece),
                value = eyepiece,
                onValueChange = { eyepiece = it },
                placeholder = "10"
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Computed values
            if (limMag != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.equipment_limiting_magnitude_label),
                        style = MonoData.copy(fontSize = 11.sp, color = TextMuted)
                    )
                    Text(
                        text = stringResource(R.string.equipment_magnitude_value, limMag),
                        style = MonoData.copy(fontSize = 11.sp, color = TextMuted)
                    )
                }
            }
            if (magnification != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.equipment_magnification),
                        style = MonoData.copy(fontSize = 11.sp, color = TextMuted)
                    )
                    Text(
                        text = stringResource(R.string.equipment_magnification_value, magnification),
                        style = MonoData.copy(fontSize = 11.sp, color = TextMuted)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Save button
            val canSave = apertureInt != null && apertureInt > 0
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(BackgroundCard)
                    .border(0.5.dp, if (canSave) AccentAmber else Divider)
                    .then(
                        if (canSave) Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            onSave(
                                TelescopeProfile(
                                    apertureMm = apertureInt!!,
                                    focalLengthMm = focalLengthInt,
                                    eyepieceMm = eyepieceInt
                                )
                            )
                            onDismiss()
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MonoData.copy(
                        fontSize = 12.sp,
                        color = if (canSave) AccentAmber else TextMuted
                    )
                )
            }
        }
    }
}

@Composable
private fun InputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = BodySmall.copy(fontSize = 12.sp, color = TextMuted)
            )
            BasicTextField(
                value = value,
                onValueChange = { new ->
                    // Only allow digits
                    onValueChange(new.filter { it.isDigit() })
                },
                textStyle = MonoData.copy(
                    fontSize = 13.sp,
                    color = TextPrimary,
                    textAlign = TextAlign.End
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(AccentAmber),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterEnd) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MonoData.copy(
                                    fontSize = 13.sp,
                                    color = TextVeryMuted,
                                    textAlign = TextAlign.End
                                )
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(DividerSubtle)
        )
    }
}

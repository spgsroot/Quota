package com.example.quota.core.components

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quota.R

@Preview(showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun NumpadDarkPreview() {
    MaterialTheme {
        Surface(
            modifier = Modifier.background(MaterialTheme.colorScheme.background)
        ) {
            Numpad(
                onDigitClick = {},
                onBackspace = {},
                onEnter = {}
            )
        }
    }
}
@Composable
fun Numpad(
    onDigitClick: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    enterColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            // 1. Ограничиваем высоту Row по самому высокому элементу (левой колонке)
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Левый блок: 3 колонки x 4 ряда
        Column(
            modifier = Modifier.weight(3f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumpadButton("1", onClick = { onDigitClick("1") }, modifier = Modifier.weight(1f))
                NumpadButton("2", onClick = { onDigitClick("2") }, modifier = Modifier.weight(1f))
                NumpadButton("3", onClick = { onDigitClick("3") }, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumpadButton("4", onClick = { onDigitClick("4") }, modifier = Modifier.weight(1f))
                NumpadButton("5", onClick = { onDigitClick("5") }, modifier = Modifier.weight(1f))
                NumpadButton("6", onClick = { onDigitClick("6") }, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumpadButton("7", onClick = { onDigitClick("7") }, modifier = Modifier.weight(1f))
                NumpadButton("8", onClick = { onDigitClick("8") }, modifier = Modifier.weight(1f))
                NumpadButton("9", onClick = { onDigitClick("9") }, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumpadButton("00", onClick = { onDigitClick("00") }, modifier = Modifier.weight(1f))
                NumpadButton("0", onClick = { onDigitClick("0") }, modifier = Modifier.weight(1f))
                NumpadButton("000", onClick = { onDigitClick("000") }, modifier = Modifier.weight(1f))
            }
        }

        // Правый блок: Backspace + Enter (2 ряда)
        Column(
            modifier = Modifier
                .weight(1f)
                // 2. Указываем правой колонке растянуться на всю доступную высоту родительского Row
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BackspaceButton(
                onClick = onBackspace,
                modifier = Modifier.aspectRatio(1f)
            )
            EnterButton(
                onClick = onEnter,
                color = enterColor,
                // 3. Теперь weight(1f) отработает идеально, заняв только оставшееся место под Backspace
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NumpadButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun BackspaceButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.backspace),
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxSize(0.4f)
        )
    }
}

@Composable
private fun EnterButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(color)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
            contentDescription = stringResource(R.string.enter),
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.fillMaxSize(0.4f)
        )
    }
}

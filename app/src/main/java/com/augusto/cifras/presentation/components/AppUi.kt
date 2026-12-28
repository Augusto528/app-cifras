package com.augusto.cifras.presentation.components

import com.augusto.cifras.settings.AppMode
import com.augusto.cifras.presentation.theme.LocalAppMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.augusto.cifras.presentation.theme.LocalDarkTheme

/** Tela de celular (ou janela estreita): menos coisas lado a lado. */
@Composable
@ReadOnlyComposable
fun isNarrow(): Boolean = LocalConfiguration.current.screenWidthDp < 600

/** Celular deitado: quase não há altura, então o que puder fica lado a lado. */
@Composable
@ReadOnlyComposable
fun isShort(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/** Se o app está no modo apresentador, com as funções de palco. */
@Composable
@ReadOnlyComposable
fun isPresenter(): Boolean = LocalAppMode.current == AppMode.PRESENTER

/** Canto arredondado dos cartões do app inteiro. */
val CardShape = RoundedCornerShape(16.dp)

/** Campo de busca do app: pílula preenchida, sem contorno, com o botão de limpar. */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedBorderColor = Color.Transparent,
        ),
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Filled.Clear, contentDescription = "Limpar pesquisa")
            }
        },
        singleLine = true,
    )
}

/** Tom da música em destaque, sempre com a mesma largura mínima para alinhar a lista. */
@Composable
fun KeyBadge(text: String, modifier: Modifier = Modifier, muted: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = if (muted) scheme.surfaceContainerHighest else scheme.primaryContainer,
        contentColor = if (muted) scheme.onSurfaceVariant else scheme.onPrimaryContainer,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.widthIn(min = 52.dp).height(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

/** Botão de configurações da barra de cima, igual em todas as abas. */
@Composable
fun SettingsAction(onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Icons.Filled.Settings, contentDescription = "Configurações") }
}

/** Fundo dos cartões de destaque (próximo evento e topo do repertório). */
@Composable
fun highlightBrush(): Brush =
    Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.secondaryContainer))

/** Cor da estrela das favoritas. */
@Composable
fun favoriteColor(): Color = if (LocalDarkTheme.current) Color(0xFFFFC24B) else Color(0xFFB7791F)

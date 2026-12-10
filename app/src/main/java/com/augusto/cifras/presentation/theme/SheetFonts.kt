package com.augusto.cifras.presentation.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.augusto.cifras.R
import com.augusto.cifras.settings.SheetFont

/** Família de fonte embutida no app para cada opção (funciona offline). */
fun SheetFont.fontFamily(): FontFamily = FAMILIES.getValue(this)

private fun family(regular: Int, bold: Int) = FontFamily(
    Font(regular, FontWeight.Normal),
    Font(bold, FontWeight.Bold),
)

private val FAMILIES: Map<SheetFont, FontFamily> by lazy {
    mapOf(
        SheetFont.ROBOTO_MONO to family(R.font.roboto_mono_regular, R.font.roboto_mono_bold),
        SheetFont.JETBRAINS_MONO to family(R.font.jetbrains_mono_regular, R.font.jetbrains_mono_bold),
        SheetFont.IBM_PLEX_MONO to family(R.font.ibm_plex_mono_regular, R.font.ibm_plex_mono_bold),
        SheetFont.SOURCE_CODE_PRO to family(R.font.source_code_pro_regular, R.font.source_code_pro_bold),
        SheetFont.COURIER_PRIME to family(R.font.courier_prime_regular, R.font.courier_prime_bold),
        SheetFont.UBUNTU_MONO to family(R.font.ubuntu_mono_regular, R.font.ubuntu_mono_bold),
        SheetFont.FIRA_MONO to family(R.font.fira_mono_regular, R.font.fira_mono_bold),
        SheetFont.SPACE_MONO to family(R.font.space_mono_regular, R.font.space_mono_bold),
        SheetFont.INCONSOLATA to family(R.font.inconsolata_regular, R.font.inconsolata_bold),
        SheetFont.NOTO_SANS_MONO to family(R.font.noto_sans_mono_regular, R.font.noto_sans_mono_bold),
        SheetFont.DM_MONO to family(R.font.dm_mono_regular, R.font.dm_mono_bold),
        SheetFont.RED_HAT_MONO to family(R.font.red_hat_mono_regular, R.font.red_hat_mono_bold),
        SheetFont.MI_SANS to family(R.font.misans_regular, R.font.misans_bold),
        SheetFont.ROBOTO to family(R.font.roboto_regular, R.font.roboto_bold),
        SheetFont.INTER to family(R.font.inter_regular, R.font.inter_bold),
        SheetFont.NUNITO to family(R.font.nunito_regular, R.font.nunito_bold),
    )
}

/** Fonte escolhida para a cifra. */
val LocalSheetFont = staticCompositionLocalOf { SheetFont.ROBOTO_MONO }

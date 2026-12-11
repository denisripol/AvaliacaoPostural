package br.com.alinealves.avaliacaopostural.feature.profissional

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Conselho
import br.com.alinealves.avaliacaopostural.domain.model.Profissao
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.CampoProfissional
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta

/** Ações do formulário (as mesmas no cadastro e no painel de perfil). */
data class AcoesPerfil(
    val onNome: (String) -> Unit = {},
    val onApelido: (String) -> Unit = {},
    val onProfissao: (Profissao) -> Unit = {},
    val onProfissaoOutra: (String) -> Unit = {},
    val onConselho: (Conselho) -> Unit = {},
    val onConselhoOutro: (String) -> Unit = {},
    val onRegistro: (String) -> Unit = {},
    val onContato: (String) -> Unit = {},
)

fun PerfilProfissionalViewModel.acoes() = AcoesPerfil(
    onNome = ::onNome,
    onApelido = ::onApelido,
    onProfissao = ::onProfissao,
    onProfissaoOutra = ::onProfissaoOutra,
    onConselho = ::onConselho,
    onConselhoOutro = ::onConselhoOutro,
    onRegistro = ::onRegistro,
    onContato = ::onContato,
)

/**
 * Campos do perfil profissional (docs/PROMPT_CADASTRO_E_ABERTURA.md, tela 0): nome completo, como prefere ser
 * chamado(a), profissão (chips), conselho + número de registro e contato opcional. Sem rolagem própria.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormularioProfissional(state: PerfilProfissionalUiState, acoes: AcoesPerfil, modifier: Modifier = Modifier) {
    val d = state.dados
    val erro = state.camposComErro
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Rotulo(stringResource(R.string.perfil_nome), obrigatorio = true)
        CampoDoxa(
            valor = d.nome,
            onValor = acoes.onNome,
            erro = CampoProfissional.NOME in erro,
            teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )

        Rotulo(stringResource(R.string.perfil_apelido), obrigatorio = true)
        CampoDoxa(
            valor = d.apelido,
            onValor = acoes.onApelido,
            erro = CampoProfissional.APELIDO in erro,
            teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )

        Rotulo(stringResource(R.string.perfil_profissao), obrigatorio = true)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Profissao.entries.forEach { p ->
                ChipDoxa(texto = stringResource(nomeProfissao(p)), selecionado = d.profissao == p) { acoes.onProfissao(p) }
            }
        }
        if (d.profissao == Profissao.OUTRA) {
            CampoDoxa(
                valor = d.profissaoOutra,
                onValor = acoes.onProfissaoOutra,
                dica = stringResource(R.string.perfil_profissao_outra_dica),
                erro = CampoProfissional.PROFISSAO_OUTRA in erro,
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            )
        }

        Rotulo(stringResource(R.string.perfil_registro), obrigatorio = true)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SeletorConselho(
                atual = d.conselho,
                onEscolher = acoes.onConselho,
                erro = CampoProfissional.CONSELHO in erro,
                modifier = Modifier.weight(0.4f),
            )
            CampoDoxa(
                valor = d.numeroRegistro,
                onValor = acoes.onRegistro,
                dica = stringResource(R.string.perfil_registro_dica),
                erro = CampoProfissional.REGISTRO in erro,
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                modifier = Modifier.weight(0.6f),
            )
        }
        if (d.conselho == Conselho.OUTRO) {
            CampoDoxa(
                valor = d.conselhoOutro,
                onValor = acoes.onConselhoOutro,
                dica = stringResource(R.string.perfil_conselho_outro_dica),
                erro = CampoProfissional.CONSELHO_OUTRO in erro,
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
            )
        }

        Rotulo(stringResource(R.string.perfil_contato), obrigatorio = false)
        CampoDoxa(
            valor = d.contato,
            onValor = acoes.onContato,
            dica = stringResource(R.string.perfil_contato_dica),
            teclado = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
        )
    }
}

fun nomeProfissao(p: Profissao): Int = when (p) {
    Profissao.EDUCADOR_FISICO -> R.string.profissao_educador_fisico
    Profissao.FISIOTERAPEUTA -> R.string.profissao_fisioterapeuta
    Profissao.OUTRA -> R.string.profissao_outra
}

@Composable
private fun Rotulo(texto: String, obrigatorio: Boolean) {
    Text(
        buildAnnotatedString {
            append(texto)
            if (obrigatorio) withStyle(SpanStyle(color = Paleta.Gold, fontWeight = FontWeight.Bold)) { append(" *") }
        },
        color = Paleta.TextoSecundario,
        fontSize = 15.sp,
        modifier = Modifier.padding(top = 10.dp),
    )
}

private val FormaCampo = RoundedCornerShape(16.dp)

@Composable
private fun CampoDoxa(
    valor: String,
    onValor: (String) -> Unit,
    modifier: Modifier = Modifier,
    dica: String? = null,
    erro: Boolean = false,
    teclado: KeyboardOptions = KeyboardOptions.Default,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onValor,
        modifier = modifier.fillMaxWidth(),
        placeholder = dica?.let { { Text(it) } },
        isError = erro,
        supportingText = if (erro) ({ Text(stringResource(R.string.erro_obrigatorio)) }) else null,
        singleLine = true,
        shape = FormaCampo,
        keyboardOptions = teclado,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Paleta.Field,
            unfocusedContainerColor = Paleta.Field,
            errorContainerColor = Paleta.Field,
            focusedBorderColor = Paleta.Gold,
            unfocusedBorderColor = Paleta.FieldBorder,
            errorBorderColor = Paleta.Alerta,
            cursorColor = Paleta.Gold,
            focusedTextColor = Paleta.Texto,
            unfocusedTextColor = Paleta.Texto,
            focusedPlaceholderColor = Paleta.TextoSecundario.copy(alpha = 0.7f),
            unfocusedPlaceholderColor = Paleta.TextoSecundario.copy(alpha = 0.7f),
        ),
    )
}

@Composable
private fun ChipDoxa(texto: String, selecionado: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = FormaCampo,
        color = if (selecionado) Paleta.Gold.copy(alpha = 0.16f) else Paleta.Field,
        border = BorderStroke(1.5.dp, if (selecionado) Paleta.Gold else Paleta.FieldBorder),
        contentColor = if (selecionado) Paleta.GoldText else Paleta.Texto,
        modifier = Modifier.heightIn(min = 52.dp),
    ) {
        Box(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
            Text(texto, fontSize = 16.sp)
        }
    }
}

/** Lista de conselhos (CREF, CREFITO, Outro) com o mesmo visual dos campos. */
@Composable
private fun SeletorConselho(
    atual: Conselho?,
    onEscolher: (Conselho) -> Unit,
    erro: Boolean,
    modifier: Modifier = Modifier,
) {
    var aberto by remember { mutableStateOf(false) }
    val nome: @Composable (Conselho) -> String = { c -> c.sigla ?: stringResource(R.string.conselho_outro) }
    Box(modifier) {
        Surface(
            onClick = { aberto = true },
            shape = FormaCampo,
            color = Paleta.Field,
            border = BorderStroke(1.dp, if (erro) Paleta.Alerta else if (aberto) Paleta.Gold else Paleta.FieldBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    atual?.let { nome(it) } ?: stringResource(R.string.perfil_conselho),
                    color = if (atual == null) Paleta.TextoSecundario.copy(alpha = 0.7f) else Paleta.Texto,
                    fontSize = 16.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.perfil_conselho))
            }
        }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            Conselho.entries.forEach { c ->
                DropdownMenuItem(
                    text = { Text(nome(c)) },
                    onClick = {
                        aberto = false
                        onEscolher(c)
                    },
                )
            }
        }
    }
}

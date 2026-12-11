package br.com.alinealves.avaliacaopostural.feature.aluno.cadastro

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.ui.components.fundoSimetrografo
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.CampoAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ErroAluno
import br.com.alinealves.avaliacaopostural.ui.components.Textos
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun AlunoFormRoute(
    alunoId: Long?,
    onVoltar: () -> Unit,
    /** Depois de gravar, com o id do aluno (num cadastro novo, o recém-criado). */
    onSalvo: (alunoId: Long) -> Unit,
    onExcluido: () -> Unit,
    viewModel: AlunoFormViewModel = hiltViewModel<AlunoFormViewModel, AlunoFormViewModel.Factory>(
        creationCallback = { it.create(alunoId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.concluido) {
        when (state.concluido) {
            Conclusao.SALVO -> state.salvoId?.let(onSalvo) ?: onVoltar()
            Conclusao.EXCLUIDO -> onExcluido()
            null -> Unit
        }
    }

    AlunoFormScreen(
        state = state,
        hoje = viewModel.hoje,
        acoes = AlunoFormAcoes(
            onNome = viewModel::onNome,
            onDataNascimento = viewModel::onDataNascimento,
            onSexo = viewModel::onSexo,
            onAltura = viewModel::onAltura,
            onPeso = viewModel::onPeso,
            onLateralidade = viewModel::onLateralidade,
            onObservacoes = viewModel::onObservacoes,
            onSalvar = viewModel::salvar,
            onPedirExclusao = viewModel::pedirExclusao,
            onConfirmarExclusao = viewModel::confirmarExclusao,
            onCancelarExclusao = viewModel::cancelarExclusao,
            onVoltar = onVoltar,
        ),
    )
}

class AlunoFormAcoes(
    val onNome: (String) -> Unit = {},
    val onDataNascimento: (LocalDate) -> Unit = {},
    val onSexo: (Sexo) -> Unit = {},
    val onAltura: (String) -> Unit = {},
    val onPeso: (String) -> Unit = {},
    val onLateralidade: (Lateralidade) -> Unit = {},
    val onObservacoes: (String) -> Unit = {},
    val onSalvar: () -> Unit = {},
    val onPedirExclusao: () -> Unit = {},
    val onConfirmarExclusao: () -> Unit = {},
    val onCancelarExclusao: () -> Unit = {},
    val onVoltar: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlunoFormScreen(state: AlunoFormUiState, hoje: LocalDate, acoes: AlunoFormAcoes) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.edicao) R.string.aluno_form_editar else R.string.aluno_form_novo))
                },
                navigationIcon = {
                    IconButton(onClick = acoes.onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar))
                    }
                },
                actions = {
                    if (state.edicao && !state.naoEncontrado) {
                        IconButton(onClick = acoes.onPedirExclusao, enabled = !state.ocupado) {
                            Icon(Icons.Filled.Delete, stringResource(R.string.acao_excluir))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .fundoSimetrografo()
                .padding(padding)
        ) {
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.naoEncontrado -> Text(
                    stringResource(R.string.aluno_nao_encontrado),
                    Modifier.align(Alignment.Center),
                )
                else -> Formulario(state, hoje, acoes)
            }
        }
    }

    if (state.confirmandoExclusao) {
        AlertDialog(
            onDismissRequest = acoes.onCancelarExclusao,
            title = { Text(stringResource(R.string.aluno_excluir_titulo)) },
            text = { Text(stringResource(R.string.aluno_excluir_texto, state.nome)) },
            confirmButton = {
                TextButton(onClick = acoes.onConfirmarExclusao) {
                    Text(stringResource(R.string.acao_excluir), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = acoes.onCancelarExclusao) { Text(stringResource(R.string.acao_cancelar)) }
            },
        )
    }
}

@Composable
private fun Formulario(state: AlunoFormUiState, hoje: LocalDate, acoes: AlunoFormAcoes) {
    var mostrarCalendario by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = state.nome,
            onValueChange = acoes.onNome,
            label = { Text(stringResource(R.string.aluno_nome)) },
            isError = CampoAluno.NOME in state.erros,
            supportingText = erroTexto(state.erros[CampoAluno.NOME]),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        CampoData(
            data = state.dataNascimento,
            erro = state.erros[CampoAluno.DATA_NASCIMENTO],
            onClick = { mostrarCalendario = true },
        )

        Rotulo(stringResource(R.string.aluno_sexo), state.erros[CampoAluno.SEXO])
        Segmentos(
            opcoes = Sexo.entries,
            selecionado = state.sexo,
            rotulo = { stringResource(Textos.sexo(it)) },
            onSelecionar = acoes.onSexo,
        )

        CampoNumero(
            valor = state.alturaCm,
            onValor = acoes.onAltura,
            rotulo = stringResource(R.string.aluno_altura),
            sufixo = stringResource(R.string.aluno_altura_sufixo),
            erro = state.erros[CampoAluno.ALTURA],
            apoio = stringResource(R.string.aluno_altura_apoio),
        )
        CampoNumero(
            valor = state.pesoKg,
            onValor = acoes.onPeso,
            rotulo = stringResource(R.string.aluno_peso),
            sufixo = stringResource(R.string.aluno_peso_sufixo),
            erro = state.erros[CampoAluno.PESO],
        )

        Rotulo(stringResource(R.string.aluno_lateralidade), state.erros[CampoAluno.LATERALIDADE])
        Segmentos(
            opcoes = Lateralidade.entries,
            selecionado = state.lateralidade,
            rotulo = { stringResource(Textos.lateralidade(it)) },
            onSelecionar = acoes.onLateralidade,
        )

        OutlinedTextField(
            value = state.observacoes,
            onValueChange = acoes.onObservacoes,
            label = { Text(stringResource(R.string.aluno_observacoes)) },
            isError = CampoAluno.OBSERVACOES in state.erros,
            supportingText = erroTexto(state.erros[CampoAluno.OBSERVACOES]),
            minLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            stringResource(R.string.campo_obrigatorio_legenda),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = acoes.onSalvar,
            enabled = !state.ocupado,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.salvando) {
                CircularProgressIndicator(Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
            }
            Text(stringResource(R.string.acao_salvar))
        }
    }

    if (mostrarCalendario) {
        SeletorData(
            inicial = state.dataNascimento,
            hoje = hoje,
            onConfirmar = {
                acoes.onDataNascimento(it)
                mostrarCalendario = false
            },
            onCancelar = { mostrarCalendario = false },
        )
    }
}

@Composable
private fun erroTexto(erro: ErroAluno?): (@Composable () -> Unit)? =
    erro?.let { { Text(stringResource(Textos.erro(it))) } }

@Composable
private fun Rotulo(texto: String, erro: ErroAluno?) {
    Column {
        Text(texto, style = MaterialTheme.typography.labelLarge)
        if (erro != null) {
            Text(
                stringResource(Textos.erro(erro)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun <T> Segmentos(
    opcoes: List<T>,
    selecionado: T?,
    rotulo: @Composable (T) -> String,
    onSelecionar: (T) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        opcoes.forEachIndexed { i, opcao ->
            SegmentedButton(
                selected = opcao == selecionado,
                onClick = { onSelecionar(opcao) },
                shape = SegmentedButtonDefaults.itemShape(index = i, count = opcoes.size),
            ) { Text(rotulo(opcao)) }
        }
    }
}

@Composable
private fun CampoNumero(
    valor: String,
    onValor: (String) -> Unit,
    rotulo: String,
    sufixo: String,
    erro: ErroAluno?,
    apoio: String? = null,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onValor,
        label = { Text(rotulo) },
        suffix = { Text(sufixo) },
        isError = erro != null,
        supportingText = erroTexto(erro) ?: apoio?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Campo somente leitura que abre o calendário ao toque. */
@Composable
private fun CampoData(data: LocalDate?, erro: ErroAluno?, onClick: () -> Unit) {
    val interacao = remember { MutableInteractionSource() }
    LaunchedEffect(interacao) {
        interacao.interactions.collect { if (it is PressInteraction.Release) onClick() }
    }
    OutlinedTextField(
        value = data?.let(Textos::data).orEmpty(),
        onValueChange = {},
        readOnly = true,
        label = { Text(stringResource(R.string.aluno_nascimento)) },
        placeholder = { Text("dd/mm/aaaa") },
        trailingIcon = {
            IconButton(onClick = onClick) {
                Icon(Icons.Filled.DateRange, stringResource(R.string.aluno_nascimento_selecionar))
            }
        },
        isError = erro != null,
        supportingText = erroTexto(erro),
        interactionSource = interacao,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** O DatePicker do Material 3 trabalha com milissegundos em UTC. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeletorData(
    inicial: LocalDate?,
    hoje: LocalDate,
    onConfirmar: (LocalDate) -> Unit,
    onCancelar: () -> Unit,
) {
    val limite = hoje.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = inicial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        yearRange = (hoje.year - 120)..hoje.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= limite
            override fun isSelectableYear(year: Int) = year <= hoje.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onCancelar,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let {
                        onConfirmar(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    } ?: onCancelar()
                },
            ) { Text(stringResource(R.string.acao_ok)) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text(stringResource(R.string.acao_cancelar)) } },
    ) {
        DatePicker(state = pickerState)
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun AlunoFormPreview() {
    AvaliacaoPosturalTheme {
        AlunoFormScreen(
            state = AlunoFormUiState(
                nome = "Ana",
                sexo = Sexo.FEMININO,
                alturaCm = "1,60",
                erros = mapOf(
                    CampoAluno.ALTURA to ErroAluno.ALTURA_FORA_DA_FAIXA,
                    CampoAluno.LATERALIDADE to ErroAluno.OBRIGATORIO,
                ),
            ),
            hoje = LocalDate.of(2026, 12, 1),
            acoes = AlunoFormAcoes(),
        )
    }
}

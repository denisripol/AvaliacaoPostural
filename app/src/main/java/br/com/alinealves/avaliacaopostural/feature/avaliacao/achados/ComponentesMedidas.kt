package br.com.alinealves.avaliacaopostural.feature.avaliacao.achados

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Medida
import br.com.alinealves.avaliacaopostural.domain.model.MotivoIndisponivel
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.rules.MedidaClassificada
import br.com.alinealves.avaliacaopostural.ui.components.Textos

/** Cores das classificações (fixas: aparecem igual no app e, na Etapa 8, no PDF). */
object CoresClassificacao {
    val normal = Color(0xFF2E7D32)
    val leve = Color(0xFFF9A825)
    val moderado = Color(0xFFEF6C00)
    val acentuado = Color(0xFFC62828)
    val semRegra = Color(0xFF757575)

    fun de(c: Classificacao?): Color = when (c) {
        Classificacao.NORMAL -> normal
        Classificacao.LEVE -> leve
        Classificacao.MODERADO -> moderado
        Classificacao.ACENTUADO -> acentuado
        null -> semRegra
    }
}

@Composable
fun nomeMedida(m: Medida): String {
    val nome = stringResource(Textos.medida(m.codigo))
    val comp = Textos.componente(m.componente) ?: return nome
    return stringResource(R.string.medida_com_componente, nome, stringResource(comp))
}

/** "4,5° · direito mais baixo (1,2 cm)". */
@Composable
fun valorMedida(m: Medida): String {
    val valor = m.valor ?: return ""
    val numero = Textos.valor(valor, m.unidade).let { v ->
        m.valorCm?.takeIf { m.unidade == UnidadeMedida.GRAUS }
            ?.let { stringResource(R.string.medida_valor_cm, v, Textos.valor(it, UnidadeMedida.CM)) } ?: v
    }
    val direcao = m.direcao?.let { stringResource(Textos.direcao(m.codigo, it)) }
    return listOfNotNull(numero, direcao).joinToString(" · ")
}

@Composable
private fun motivoIndisponivel(m: Medida): String = when (m.motivo) {
    MotivoIndisponivel.SEM_CALIBRACAO -> stringResource(R.string.medida_sem_calibracao)
    MotivoIndisponivel.PONTOS_COINCIDENTES -> stringResource(R.string.medida_coincidentes)
    MotivoIndisponivel.PONTOS_FALTANDO, null ->
        stringResource(R.string.medida_faltando, m.faltando.map { stringResource(Textos.ponto(it)) }.joinToString(", "))
}

/** Nomes dos pontos que precisam ser confirmados para liberar a medida. */
@Composable
fun pontosAConfirmar(m: Medida): String = m.pontosBaixaConfianca.map { stringResource(Textos.ponto(it.tipo)) }.distinct().joinToString(", ")

/** Uma medida com valor, sentido, origem dos pontos e classificação. */
@Composable
fun LinhaMedida(item: MedidaClassificada, modifier: Modifier = Modifier) {
    val m = item.medida
    ListItem(
        modifier = modifier,
        supportingContent = {
            Column {
                if (m.disponivel) {
                    Text(valorMedida(m), style = MaterialTheme.typography.bodyLarge)
                    val origem = buildList {
                        add(stringResource(Textos.origem(m.origem)))
                        if (m.aproximada) add(stringResource(R.string.medida_aproximada))
                    }.joinToString(" · ")
                    Text(origem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(motivoIndisponivel(m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (m.bloqueada) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                        Text(
                            stringResource(R.string.achados_bloqueado, pontosAConfirmar(m)),
                            Modifier.padding(start = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        trailingContent = {
            if (m.disponivel) SeloClassificacao(item.classificacao)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(nomeMedida(m)) }
}

@Composable
fun SeloClassificacao(c: Classificacao?) {
    val cor = CoresClassificacao.de(c)
    Surface(shape = RoundedCornerShape(50), color = cor.copy(alpha = 0.15f), contentColor = cor) {
        Text(
            c?.let { stringResource(Textos.classificacao(it)) } ?: stringResource(R.string.medida_sem_regra),
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

package br.com.alinealves.avaliacaopostural.domain.usecase.laudo

import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.laudo.ArquivoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.ConteudoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.FotoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.GeradorLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.OpcoesLaudo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ConclusaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.repository.RecorteRepository
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.FotoComPontos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Period
import java.time.ZoneId
import javax.inject.Inject

/**
 * Monta o conteúdo do laudo e gera o PDF. Seção 12: NENHUM laudo sem status APROVADA.
 * As medidas vêm do registro da aprovação (tabela `medida`), não de um recálculo.
 */
class GerarLaudo @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val alunos: AlunoRepository,
    private val protocolos: ProtocoloRepository,
    private val conclusoes: ConclusaoRepository,
    private val recortes: RecorteRepository,
    private val gerador: GeradorLaudo,
) {
    sealed interface Resultado {
        data class Gerado(val arquivo: ArquivoLaudo) : Resultado
        data object NaoAprovada : Resultado
        data object NaoEncontrada : Resultado
        data class Falha(val mensagem: String) : Resultado
    }

    suspend operator fun invoke(avaliacaoId: Long, opcoes: OpcoesLaudo, zona: ZoneId = ZoneId.systemDefault()): Resultado {
        val conteudo = when (val c = montar(avaliacaoId, opcoes, zona)) {
            is Montagem.Ok -> c.conteudo
            Montagem.NaoAprovada -> return Resultado.NaoAprovada
            Montagem.NaoEncontrada -> return Resultado.NaoEncontrada
        }
        return try {
            Resultado.Gerado(gerador.gerar(conteudo, opcoes))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resultado.Falha(e.message.orEmpty())
        }
    }

    sealed interface Montagem {
        data class Ok(val conteudo: ConteudoLaudo) : Montagem
        data object NaoAprovada : Montagem
        data object NaoEncontrada : Montagem
    }

    suspend fun montar(avaliacaoId: Long, opcoes: OpcoesLaudo, zona: ZoneId = ZoneId.systemDefault()): Montagem {
        val avaliacao = avaliacoes.buscar(avaliacaoId) ?: return Montagem.NaoEncontrada
        if (avaliacao.status != StatusAvaliacao.APROVADA) return Montagem.NaoAprovada
        val aluno = alunos.buscarPorId(avaliacao.alunoId) ?: return Montagem.NaoEncontrada
        val protocolo = protocolos.carregarPadrao()
        val medidas = conclusoes.observarMedidasRegistradas(avaliacaoId).first()

        val fotos = avaliacoes.observarFotos(avaliacaoId).first().mapNotNull { foto ->
            val slot = protocolo.slot(foto.slot) ?: return@mapNotNull null
            val dados = FotoComPontos(slot, foto, avaliacoes.observarPontos(foto.id).first())
            val sim = AnaliseFoto(dados, aluno.alturaCm, editavel = false).simetrografo(foto.ajustes, TamanhoGrade.CINCO_CM)
            FotoLaudo(slot, foto, dados.pontosEfetivos, sim, medidas.filter { it.slot == foto.slot })
        }
        val capturas = if (opcoes.incluirCapturas) recortes.observarCapturas(avaliacaoId).first() else emptyList()
        val dataAvaliacao = avaliacao.data.atZone(zona).toLocalDate()
        return Montagem.Ok(
            ConteudoLaudo(
                aluno = aluno,
                idadeNaAvaliacao = Period.between(aluno.dataNascimento, dataAvaliacao).years,
                avaliacao = avaliacao,
                fotos = fotos,
                capturas = capturas,
                modelosPose = fotos.mapNotNull { it.foto.modeloPose }.distinct(),
            )
        )
    }
}

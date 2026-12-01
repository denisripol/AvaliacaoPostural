package br.com.alinealves.avaliacaopostural.data.laudo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.scale
import br.com.alinealves.avaliacaopostural.data.imagem.CarregadorImagens
import br.com.alinealves.avaliacaopostural.domain.conclusion.NomesRelatorio
import br.com.alinealves.avaliacaopostural.domain.laudo.ArquivoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.ConteudoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.FotoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.GeradorLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.OpcoesLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.RegiaoRosto
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.rules.MotorRegras
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Laudo em PDF (A4) com `android.graphics.pdf.PdfDocument`. Textos sempre em pt-BR.
 *
 * O arquivo fica em `cacheDir/laudos/` (interno ao app) só até o profissional compartilhar/salvar;
 * é substituído na próxima geração e apagado na abertura do app (AvaliacaoPosturalApp).
 */
@Singleton
class GeradorLaudoPdf @Inject constructor(
    @ApplicationContext private val context: Context,
    private val imagens: CarregadorImagens,
) : GeradorLaudo {

    private val pasta: File get() = File(context.cacheDir, PASTA)

    override suspend fun gerar(conteudo: ConteudoLaudo, opcoes: OpcoesLaudo): ArquivoLaudo = withContext(Dispatchers.Default) {
        val doc = PdfDocument()
        try {
            val p = Paginador(doc, rodape(conteudo))
            capa(p, conteudo)
            conteudo.fotos.forEach { foto(p, it, opcoes) }
            conclusao(p, conteudo)
            if (conteudo.capturas.isNotEmpty()) capturas(p, conteudo)
            p.finalizar()

            val nome = "avaliacao_postural_${DATA_ARQUIVO.format(conteudo.avaliacao.data.atZone(ZoneId.systemDefault()))}.pdf"
            val arquivo = withContext(Dispatchers.IO) {
                pasta.deleteRecursively()
                pasta.mkdirs()
                File(pasta, nome).also { f -> f.outputStream().use { doc.writeTo(it) } }
            }
            ArquivoLaudo(arquivo.absolutePath, nome, p.paginas)
        } finally {
            doc.close()
        }
    }

    // ---------- seções ----------

    private fun capa(p: Paginador, c: ConteudoLaudo) {
        p.novaPagina()
        p.texto("Avaliação postural", Estilos.tituloGrande)
        p.texto("Relatório de avaliação postural por imagem, revisado e aprovado pelo profissional responsável.", Estilos.pequeno)
        p.espaco(16f)

        val a = c.aluno
        p.texto("Aluno", Estilos.titulo)
        p.paresChaveValor(
            listOf(
                "Nome" to a.nome,
                "Data de nascimento" to DATA.format(a.dataNascimento) + " (${c.idadeNaAvaliacao} anos na avaliação)",
                "Sexo" to NomesRelatorio.sexo(a.sexo),
                "Altura" to "${decimal(a.alturaCm)} cm",
                "Peso" to "${decimal(a.pesoKg)} kg",
                "Lateralidade" to NomesRelatorio.lateralidade(a.lateralidade),
            )
        )
        p.espaco(12f)

        val av = c.avaliacao
        p.texto("Avaliação", Estilos.titulo)
        p.paresChaveValor(
            listOfNotNull(
                "Data" to dataHora(av.data),
                av.aprovadaEm?.let { "Aprovada em" to dataHora(it) },
                "Profissional responsável" to "${av.profissionalNome.orEmpty()} — ${av.profissionalRegistro.orEmpty()}",
                "Consentimento de uso de imagem" to "${dataHora(av.consentimentoEm)} (termo versão ${av.consentimentoVersao})",
                "Fotos" to "${c.fotos.size}",
            )
        )
        p.espaco(12f)

        p.texto("Rastreabilidade", Estilos.titulo)
        p.paresChaveValor(
            listOf(
                "Versão do app" to av.versaoApp.orEmpty(),
                "Modelo de pose" to c.modelosPose.joinToString(", ").ifEmpty { "—" },
                "Arquivo de regras" to av.regrasVersao.orEmpty(),
                "Protocolo de fotos" to av.protocoloVersao,
            )
        )
        p.espaco(16f)
        p.texto(
            "Os pontos anatômicos identificados como \"aproximado por IA\" foram estimados automaticamente por um modelo " +
                "de visão computacional no próprio aparelho; os demais foram marcados ou ajustados pelo profissional. " +
                "O \"ombro\" e o \"quadril\" da IA correspondem ao centro articular, não ao acrômio ou à EIAS. " +
                "As medidas foram calculadas sobre as fotos originais, com a correção de inclinação definida pelo profissional.",
            Estilos.pequeno,
        )
    }

    private suspend fun foto(p: Paginador, f: FotoLaudo, opcoes: OpcoesLaudo) {
        p.novaPagina()
        p.texto("Foto ${f.slot.id} · ${f.slot.nome} (${NomesRelatorio.vista(f.slot.vista)})", Estilos.titulo)

        val larguraMax = p.larguraUtil
        val alturaMax = ALTURA_FOTO
        val escala = min(larguraMax / f.foto.larguraPx, alturaMax / f.foto.alturaPx)
        val w = f.foto.larguraPx * escala
        val h = f.foto.alturaPx * escala
        val esquerda = p.margem + (larguraMax - w) / 2
        val topo = p.y

        // Resolução da imagem no PDF: ~2× o tamanho impresso (boa para tela e impressão, arquivo menor).
        val ladoImagem = (max(w, h) * 2).roundToInt()
        val original = imagens.carregar(f.foto.caminhoArquivo, ladoImagem)
        if (original != null) {
            val ajustada = ajustar(original, ladoImagem, f, opcoes.borrarRosto)
            p.canvas.drawBitmap(ajustada, null, RectF(esquerda, topo, esquerda + w, topo + h), Estilos.bitmap)
            if (ajustada !== original) ajustada.recycle()
        } else {
            p.canvas.drawRect(esquerda, topo, esquerda + w, topo + h, Estilos.contorno)
            p.canvas.drawText("Foto indisponível", esquerda + 8, topo + 20, Estilos.normal)
        }
        desenharSimetrografo(p.canvas, f, esquerda, topo, escala)
        p.avancar(h + 6f)

        val sim = f.simetrografo
        val escalaTexto = sim.escala?.let { "grade de ${sim.tamanhoGrade.cm} cm (calibrada pela altura)" } ?: "grade sem calibração"
        p.texto(
            "● laranja: aproximado por IA   ● verde: marcado/ajustado pelo profissional   — vermelho: linha de prumo   " +
                "— azul: níveis   ▦ $escalaTexto   inclinação corrigida: ${decimal1(sim.rotacaoGraus)}°" +
                if (opcoes.borrarRosto) "   · rosto borrado" else "",
            Estilos.pequeno,
        )
        p.espaco(8f)
        tabelaMedidas(p, f.medidas)
    }

    private fun tabelaMedidas(p: Paginador, medidas: List<MedidaRegistrada>) {
        if (medidas.isEmpty()) {
            p.texto("Sem medidas para esta vista.", Estilos.pequeno)
            return
        }
        val larguras = floatArrayOf(0.36f, 0.20f, 0.18f, 0.12f, 0.14f).map { it * p.larguraUtil }
        p.linhaTabela(listOf("Medida", "Valor", "Sentido", "Classif.", "Pontos"), larguras, Estilos.negritoPequeno, fundo = true)
        medidas.forEach { m ->
            val nome = listOfNotNull(NomesRelatorio.medida(m.codigo), NomesRelatorio.componente(m.componente)).joinToString(" · ")
            val valor = m.valor?.let { v ->
                MotorRegras.formatar(v, m.unidade) +
                    (m.valorCm?.takeIf { m.unidade == UnidadeMedida.GRAUS }?.let { " (${MotorRegras.formatar(it, UnidadeMedida.CM)})" }.orEmpty())
            } ?: ("— " + (m.motivo?.let(NomesRelatorio::motivo).orEmpty()))
            val origem = when {
                m.origem == null -> "—"
                m.aproximada -> NomesRelatorio.origem(m.origem!!) + "; centro articular"
                else -> NomesRelatorio.origem(m.origem!!)
            }
            p.linhaTabela(
                listOf(
                    nome,
                    valor,
                    m.direcao?.let { NomesRelatorio.direcao(m.codigo, it) } ?: "—",
                    m.classificacao?.let(NomesRelatorio::classificacao) ?: "—",
                    origem,
                ),
                larguras,
                Estilos.tabela,
            )
        }
    }

    private fun conclusao(p: Paginador, c: ConteudoLaudo) {
        p.novaPagina()
        p.texto("Conclusão", Estilos.titulo)
        c.avaliacao.conclusaoFinal.orEmpty().split('\n').forEach { linha ->
            if (linha.isBlank()) p.espaco(6f) else p.texto(linha, Estilos.normal)
        }
        p.espaco(28f)
        p.garantir(70f)
        p.canvas.drawLine(p.margem, p.y, p.margem + 240f, p.y, Estilos.contorno)
        p.espaco(4f)
        p.texto(c.avaliacao.profissionalNome.orEmpty(), Estilos.negrito)
        p.texto(c.avaliacao.profissionalRegistro.orEmpty(), Estilos.normal)
        c.avaliacao.aprovadaEm?.let { p.texto("Aprovado em ${dataHora(it)}", Estilos.pequeno) }
    }

    private suspend fun capturas(p: Paginador, c: ConteudoLaudo) {
        p.novaPagina()
        p.texto("Análises do profissional (capturas)", Estilos.titulo)
        c.capturas.forEach { captura ->
            val bitmap = imagens.carregar(captura.caminho, 1400) ?: return@forEach
            val escala = min(p.larguraUtil / bitmap.width, ALTURA_CAPTURA / bitmap.height)
            val w = bitmap.width * escala
            val h = bitmap.height * escala
            p.garantir(h + 40f)
            val esquerda = p.margem + (p.larguraUtil - w) / 2
            p.canvas.drawBitmap(bitmap, null, RectF(esquerda, p.y, esquerda + w, p.y + h), Estilos.bitmap)
            p.avancar(h + 4f)
            if (captura.legenda.isNotBlank()) p.texto(captura.legenda, Estilos.normal)
            p.espaco(12f)
        }
    }

    // ---------- imagem ----------

    /** Cópia reduzida e, se pedido, com o rosto pixelado. Nunca altera o bitmap do cache. */
    private fun ajustar(original: Bitmap, lado: Int, f: FotoLaudo, borrar: Boolean): Bitmap {
        val fator = min(1.0, lado.toDouble() / max(original.width, original.height))
        var bmp = if (fator < 1.0) original.scale((original.width * fator).roundToInt(), (original.height * fator).roundToInt()) else original
        if (!borrar) return bmp
        val regiao = RegiaoRosto.estimar(f.pontos, f.foto.larguraPx, f.foto.alturaPx) ?: return bmp
        if (bmp === original) bmp = original.copy(Bitmap.Config.ARGB_8888, true)
        val k = bmp.width.toDouble() / f.foto.larguraPx
        val x0 = floor(regiao.x0 * k).toInt().coerceIn(0, bmp.width - 1)
        val y0 = floor(regiao.y0 * k).toInt().coerceIn(0, bmp.height - 1)
        val x1 = ceil(regiao.x1 * k).toInt().coerceIn(x0 + 1, bmp.width)
        val y1 = ceil(regiao.y1 * k).toInt().coerceIn(y0 + 1, bmp.height)
        pixelar(bmp, x0, y0, x1 - x0, y1 - y0)
        return bmp
    }

    /** Pixelação forte (blocos de ~1/6 da largura do rosto): irreversível, ao contrário de um desfoque leve. */
    private fun pixelar(bmp: Bitmap, x: Int, y: Int, w: Int, h: Int) {
        val bloco = max(4, w / 6)
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, x, y, w, h)
        for (by in 0 until h step bloco) for (bx in 0 until w step bloco) {
            var r = 0L
            var g = 0L
            var b = 0L
            var n = 0
            for (yy in by until min(by + bloco, h)) for (xx in bx until min(bx + bloco, w)) {
                val c = pixels[yy * w + xx]
                r += Color.red(c); g += Color.green(c); b += Color.blue(c); n++
            }
            val media = Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
            for (yy in by until min(by + bloco, h)) for (xx in bx until min(bx + bloco, w)) pixels[yy * w + xx] = media
        }
        bmp.setPixels(pixels, 0, w, x, y, w, h)
    }

    /** Mesmo desenho da tela: grade e prumo no sistema corrigido (canvas girado), pontos na foto. */
    private fun desenharSimetrografo(canvas: Canvas, f: FotoLaudo, esquerda: Float, topo: Float, escala: Float) {
        val sim = f.simetrografo
        val w = sim.larguraPx.toFloat()
        val h = sim.alturaPx.toFloat()
        canvas.save()
        canvas.translate(esquerda, topo)
        canvas.clipRect(0f, 0f, w * escala, h * escala)
        canvas.scale(escala, escala)
        val px = 1f / escala // 1 ponto do PDF em pixels da imagem

        canvas.save()
        canvas.rotate(sim.rotacaoGraus.toFloat(), sim.centro.x.toFloat(), sim.centro.y.toFloat())
        val lado = sim.ladoQuadradoPx.toFloat()
        if (lado > 2f) {
            val grade = Estilos.grade.apply { strokeWidth = 0.4f * px }
            val ox = sim.origemGrade.x.toFloat()
            val oy = sim.origemGrade.y.toFloat()
            var x = ox - ceil((ox + w) / lado) * lado
            while (x <= 2 * w) { canvas.drawLine(x, -h, x, 2 * h, grade); x += lado }
            var y = oy - ceil((oy + h) / lado) * lado
            while (y <= 2 * h) { canvas.drawLine(-w, y, 2 * w, y, grade); y += lado }
        }
        sim.linhasHorizontais.forEach { l ->
            canvas.drawLine(-w, l.y.toFloat(), 2 * w, l.y.toFloat(), Estilos.nivel.apply { strokeWidth = 0.8f * px })
        }
        canvas.drawLine(sim.prumoX.toFloat(), -h, sim.prumoX.toFloat(), 2 * h, Estilos.prumo.apply { strokeWidth = 1.2f * px })
        canvas.restore()

        f.pontos.forEach { pt ->
            val cx = (pt.x * w).toFloat()
            val cy = (pt.y * h).toFloat()
            val fill = if (pt.origem == OrigemPonto.IA) Estilos.pontoIa else Estilos.pontoProfissional
            canvas.drawCircle(cx, cy, 2.6f * px, fill)
            canvas.drawCircle(cx, cy, 2.6f * px, Estilos.bordaPonto.apply { strokeWidth = 0.6f * px })
        }
        canvas.restore()
    }

    // ---------- utilidades ----------

    private fun rodape(c: ConteudoLaudo) = "Avaliação postural · ${c.aluno.nome} · ${DATA.format(c.avaliacao.data.atZone(ZoneId.systemDefault()))}"

    private fun dataHora(i: java.time.Instant) = DATA_HORA.format(i.atZone(ZoneId.systemDefault()))

    private fun decimal(v: Double) = String.format(LOCALE, "%.1f", v).removeSuffix(",0")
    private fun decimal1(v: Double) = String.format(LOCALE, "%.1f", v)

    /** Controla páginas, cursor vertical e quebras. */
    private class Paginador(private val doc: PdfDocument, private val textoRodape: String) {
        val margem = 40f
        val larguraUtil = LARGURA - 2 * margem
        private val limite = ALTURA - 50f
        var paginas = 0
            private set
        private var pagina: PdfDocument.Page? = null
        val canvas: Canvas get() = pagina!!.canvas
        var y = margem
            private set

        fun novaPagina() {
            fecharPagina()
            paginas++
            pagina = doc.startPage(PdfDocument.PageInfo.Builder(LARGURA.toInt(), ALTURA.toInt(), paginas).create())
            y = margem
        }

        fun garantir(altura: Float) {
            if (pagina == null || y + altura > limite) novaPagina()
        }

        fun avancar(dy: Float) { y += dy }
        fun espaco(dy: Float) { if (pagina != null) y += dy }

        fun texto(texto: String, paint: TextPaint, largura: Float = larguraUtil, x: Float = margem) {
            val layout = layout(texto, paint, largura)
            garantir(layout.height.toFloat())
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 3f
        }

        fun paresChaveValor(pares: List<Pair<String, String>>) {
            val col = larguraUtil * 0.34f
            pares.forEach { (k, v) ->
                val lk = layout(k, Estilos.negrito, col - 8f)
                val lv = layout(v, Estilos.normal, larguraUtil - col)
                val alt = max(lk.height, lv.height).toFloat()
                garantir(alt)
                desenhar(lk, margem, y)
                desenhar(lv, margem + col, y)
                y += alt + 4f
            }
        }

        fun linhaTabela(celulas: List<String>, larguras: List<Float>, paint: TextPaint, fundo: Boolean = false) {
            val layouts = celulas.mapIndexed { i, t -> layout(t, paint, larguras[i] - 6f) }
            val alt = layouts.maxOf { it.height } + 6f
            garantir(alt)
            if (fundo) canvas.drawRect(margem, y, margem + larguraUtil, y + alt, Estilos.fundoTabela)
            var x = margem
            layouts.forEachIndexed { i, l ->
                desenhar(l, x + 3f, y + 3f)
                x += larguras[i]
            }
            canvas.drawLine(margem, y + alt, margem + larguraUtil, y + alt, Estilos.linhaTabela)
            y += alt
        }

        fun finalizar() = fecharPagina()

        private fun fecharPagina() {
            val p = pagina ?: return
            p.canvas.drawText("$textoRodape · página $paginas", margem, ALTURA - 24f, Estilos.rodape)
            doc.finishPage(p)
            pagina = null
        }

        private fun desenhar(l: StaticLayout, x: Float, y: Float) {
            canvas.save()
            canvas.translate(x, y)
            l.draw(canvas)
            canvas.restore()
        }

        private fun layout(texto: String, paint: TextPaint, largura: Float): StaticLayout =
            StaticLayout.Builder.obtain(texto, 0, texto.length, paint, max(10, largura.toInt()))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
    }

    private object Estilos {
        private fun texto(tamanho: Float, negrito: Boolean = false, cor: Int = Color.BLACK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamanho
            color = cor
            typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        val tituloGrande = texto(22f, negrito = true)
        val titulo = texto(14f, negrito = true)
        val normal = texto(10.5f)
        val negrito = texto(10.5f, negrito = true)
        val pequeno = texto(8.5f, cor = Color.DKGRAY)
        val negritoPequeno = texto(8.5f, negrito = true)
        val tabela = texto(8.5f)
        val rodape = texto(7.5f, cor = Color.GRAY)

        val bitmap = Paint(Paint.FILTER_BITMAP_FLAG)
        val contorno = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.GRAY; strokeWidth = 0.8f }
        val fundoTabela = Paint().apply { color = Color.rgb(235, 238, 242) }
        val linhaTabela = Paint().apply { color = Color.rgb(200, 200, 200); strokeWidth = 0.5f }

        val grade = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.argb(110, 255, 255, 255) }
        val nivel = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.rgb(30, 136, 229) }
        val prumo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.rgb(229, 57, 53) }
        val pontoIa = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 152, 0) }
        val pontoProfissional = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(67, 160, 71) }
        val bordaPonto = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE }
    }

    private companion object {
        const val PASTA = "laudos"
        /** A4 em pontos (1/72 pol.). */
        const val LARGURA = 595f
        const val ALTURA = 842f
        const val ALTURA_FOTO = 520f
        const val ALTURA_CAPTURA = 560f
        val LOCALE: Locale = Locale.forLanguageTag("pt-BR")
        val DATA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", LOCALE)
        val DATA_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", LOCALE)
        val DATA_ARQUIVO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", LOCALE)
    }
}

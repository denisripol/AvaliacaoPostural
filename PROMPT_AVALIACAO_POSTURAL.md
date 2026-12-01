# Projeto: App de Avaliação Postural com IA (Android)

## 1. Contexto

Hoje o profissional (educador físico / fisioterapeuta) faz a avaliação postural assim:

1. Recebe **8 fotos** do aluno.
2. Coloca as fotos no Canva e sobrepõe um **simetrógrafo digital** (grade quadriculada com linha de prumo).
3. Analisa **visualmente**, com base na experiência, os desvios em relação às linhas da grade.
4. Escreve a conclusão da postura manualmente.

O objetivo deste app é automatizar os passos 2 a 4: o app carrega as 8 fotos, aplica o simetrógrafo digital automaticamente, detecta os pontos anatômicos, mede os desvios, classifica os achados e gera uma **conclusão preliminar**. **O profissional sempre revisa, corrige e aprova** antes de qualquer laudo ser emitido. A IA é um assistente; a decisão é do profissional.

## 2. Stack obrigatória

- **Linguagem:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Arquitetura:** MVVM + Clean Architecture (camadas `ui`, `domain`, `data`), injeção de dependência com Hilt
- **Detecção de pose:** MediaPipe Tasks Vision — `PoseLandmarker` (modo IMAGE, modelo `pose_landmarker_full` ou `heavy`), rodando **no aparelho**
- **Imagens:** Photo Picker do Android (seleção de várias fotos); CameraX apenas na fase 2
- **Persistência local:** Room (dados) + armazenamento interno do app para as imagens (nunca em pasta pública)
- **Relatório:** geração de PDF com `android.graphics.pdf.PdfDocument`
- **Assíncrono:** Kotlin Coroutines + Flow
- **minSdk 26, targetSdk mais recente estável**
- **Testes:** JUnit + testes unitários obrigatórios para todo o cálculo geométrico e para o motor de regras

Não use bibliotecas pagas. Não coloque nenhuma chave de API dentro do APK.

## 3. Protocolo das 8 fotos

O protocolo deve ser **configurável** (arquivo `assets/protocol/protocolo_padrao.json`), porque o profissional pode ajustar. Padrão inicial (CONFIRMAR com o cliente antes de fechar):

| Slot | Vista | Linha de prumo de referência |
|---|---|---|
| 1 | Anterior (frente) | Ponto médio entre os maléolos mediais |
| 2 | Posterior (costas) | Ponto médio entre os calcanhares |
| 3 | Lateral direita | Ligeiramente anterior ao maléolo lateral |
| 4 | Lateral esquerda | Ligeiramente anterior ao maléolo lateral |
| 5 | Flexão anterior do tronco (teste de Adams), vista posterior | Linha média da coluna |
| 6 | A definir com o cliente | — |
| 7 | A definir com o cliente | — |
| 8 | A definir com o cliente | — |

Cada slot no JSON define: `id`, `nome`, `vista` (ANTERIOR, POSTERIOR, LATERAL_D, LATERAL_E, ADAMS, OUTRA), `instrucoes_de_foto`, `pontos_necessarios`, `medidas` e `regra_linha_prumo`.

## 4. Fluxo do app

1. **Lista de alunos** → cadastrar aluno (nome, data de nascimento, sexo, altura em cm, peso, lateralidade, observações/queixas).
2. **Nova avaliação** → registrar consentimento de uso de imagem (checkbox + data/hora, obrigatório).
3. **Carregar as 8 fotos** → tela com 8 slots nomeados; o usuário escolhe a foto de cada slot pela galeria. Mostrar miniatura e validação de cada uma.
4. **Controle de qualidade automático** por foto: pessoa inteira visível (cabeça aos pés), uma pessoa só, confiança média dos landmarks ≥ 0,6, imagem não muito escura nem borrada. Foto reprovada → aviso claro com o motivo e opção de trocar ou seguir mesmo assim.
5. **Análise automática** (no aparelho): detectar pose → alinhar o simetrógrafo → calcular medidas → classificar.
6. **Tela de revisão por foto** (a tela mais importante):
   - foto com o **simetrógrafo digital sobreposto** (grade + linha de prumo + linhas horizontais de referência);
   - pontos anatômicos desenhados e **arrastáveis**; ao soltar, as medidas são recalculadas na hora;
   - pontos com baixa confiança aparecem em destaque (cor de alerta);
   - pontos que o MediaPipe não detecta (ver seção 6) são marcados manualmente com toque;
   - controles de zoom e pan; liga/desliga a grade; ajuste do tamanho da grade;
   - painel lateral/inferior com a lista de medidas e a classificação de cada uma;
   - ferramenta **Recortar segmento** para destacar e mover partes do corpo (seção 5A).
7. **Conclusão** → texto preliminar gerado pelo motor; o profissional aceita, edita ou remove cada item e escreve suas observações.
8. **Aprovação** → o profissional confirma ("Revisado e aprovado por …"), e só então o PDF pode ser gerado.
9. **PDF** → capa com dados do aluno, as 8 fotos com simetrógrafo e pontos, tabela de medidas, conclusão aprovada, nome e registro do profissional.
10. **Histórico** → lista de avaliações do aluno e comparação lado a lado de duas avaliações (mesma vista, mesmas medidas, diferença).

## 5. Simetrógrafo digital (requisito central)

Reproduzir digitalmente o simetrógrafo que o profissional usa no Canva:

- Grade quadriculada sobreposta à foto, com tamanho de quadrado configurável. Se a altura do aluno for informada, calibrar a escala: `pixels_por_cm = (y_calcanhar - y_topo_cabeca) / altura_cm` e desenhar quadrados de 5 cm (padrão) ou 10 cm.
- **Linha de prumo vertical** posicionada automaticamente conforme a `regra_linha_prumo` da vista (ex.: ponto médio entre tornozelos na vista anterior). O usuário pode arrastá-la.
- **Linhas horizontais de referência** passando por ombros, quadril, joelhos e tornozelos, para evidenciar desníveis.
- Corrigir a inclinação da foto: se a pessoa/câmera estiver levemente girada, permitir ao usuário definir a vertical real (ex.: arrastar uma linha sobre um batente de porta) e aplicar a rotação a todas as medidas.
- A grade é desenhada em Compose `Canvas` sobre a imagem, no mesmo sistema de coordenadas da imagem original (cuidado com escala, rotação EXIF e letterboxing).

## 5A. Recorte de segmentos corporais (análise manual)

O profissional precisa poder "destacar" partes do corpo da foto e movê-las livremente para comparar e analisar, por exemplo pegar o ombro + braço direito e arrastar para o lado, separado do corpo.

**Como recortar:**
- **Recorte automático:** usar o MediaPipe `ImageSegmenter` (modelo multiclasse ou selfie) para obter a máscara da pessoa. Cruzar essa máscara com os landmarks da pose para dividir o corpo em segmentos pré-definidos: cabeça/pescoço, tronco, ombro+braço D, ombro+braço E, pelve, coxa+perna D, coxa+perna E, pé D, pé E. Cada segmento = área da máscara dentro de um polígono/"cápsula" construído ao redor dos landmarks daquele segmento (ex.: braço = ombro → cotovelo → punho, com largura proporcional à largura dos ombros).
- **Recorte manual (laço):** o profissional desenha com o dedo o contorno da área que quer recortar. Serve para qualquer região e para corrigir um recorte automático ruim.
- **Ajuste do recorte:** pincel de adicionar/remover área da máscara antes de confirmar.

**Ao recortar:**
- O segmento vira uma **camada própria**, por cima da foto, que pode ser arrastada, girada (com indicação do ângulo em graus) e ampliada.
- No lugar original fica um **contorno fantasma** (tracejado) mostrando de onde a peça saiu; botão "voltar à posição original".
- O segmento carrega junto os seus pontos anatômicos e linhas, que se movem com ele.
- O simetrógrafo continua visível por baixo, para alinhar a peça à grade.
- **Espelhar:** botão para inverter horizontalmente a peça. Uso principal: espelhar o lado esquerdo e sobrepor ao direito, com transparência ajustável (0–100%), para ver a assimetria entre os lados.
- Vários segmentos podem estar destacados ao mesmo tempo; lista de camadas com mostrar/ocultar.

**Registro:** o estado dos recortes (máscara, posição, rotação, espelhamento) é salvo na avaliação. O profissional pode gerar uma **captura da tela de análise** e incluí-la no PDF com uma legenda. Esse recurso é de análise manual: as medidas automáticas continuam calculadas sobre a foto original, nunca sobre a peça movida.

**Implementação:** máscaras como `Bitmap` ALPHA_8 no tamanho da imagem original; cada camada desenhada em Compose `Canvas` com `graphicsLayer` (translação, rotação, escala, `scaleX = -1` para espelhar, alpha); gestos com `detectTransformGestures`. Segmentação roda no aparelho, em background, e o resultado fica em cache por foto.

## 6. Pontos anatômicos

**Detectados pelo MediaPipe (33 landmarks)** — usar como base: orelhas (7, 8), ombros (11, 12), quadris (23, 24), joelhos (25, 26), tornozelos (27, 28), calcanhares (29, 30), pontas dos pés (31, 32), nariz (0), olhos.

**NÃO detectados pelo MediaPipe** — o MVP pede marcação manual guiada (o app indica qual ponto falta e onde costuma ficar):
- C7 (processo espinhoso)
- espinhas ilíacas ântero-superiores (EIAS) e póstero-superiores (EIPS)
- ângulos inferiores das escápulas
- processos espinhosos ao longo da coluna (para desvio lateral)

Atenção: o "ombro" do MediaPipe é o centro da articulação, não o acrômio; o "quadril" é o centro da articulação, não a EIAS. Isso deve ficar explícito no código (nomes das variáveis) e no relatório ("aproximado por IA" vs "marcado pelo profissional").

Toda a lógica de pontos deve ficar atrás de uma interface `PoseDetector`, para que na fase 2 seja possível trocar o MediaPipe por um modelo próprio treinado com as fotos já avaliadas pelo cliente.

## 7. Medidas (MVP)

Todas as funções de cálculo ficam em um módulo puro Kotlin (`domain/geometry`), sem dependência do Android, com testes unitários.

| Vista | Medida | Cálculo |
|---|---|---|
| Anterior | Inclinação da cabeça | Ângulo da linha orelha–orelha (ou olho–olho) com a horizontal |
| Anterior | Desnível de ombros | Ângulo da linha ombro D–ombro E com a horizontal + lado mais baixo |
| Anterior | Desnível pélvico | Ângulo EIAS D–EIAS E (manual) ou quadril D–E (aproximado) |
| Anterior | Alinhamento de joelhos | Ângulo quadril–joelho–tornozelo de cada lado (valgo/varo) |
| Anterior | Desvio lateral do corpo | Distância horizontal do ponto médio dos ombros e do quadril até a linha de prumo |
| Posterior | Desnível de escápulas | Ângulo entre os ângulos inferiores das escápulas (manual) |
| Posterior | Retropé | Ângulo perna–calcanhar de cada lado |
| Laterais | Alinhamento com a linha de prumo | Distância horizontal de orelha, ombro, quadril, joelho e tornozelo até a linha de prumo |
| Laterais | Anteriorização da cabeça | Ângulo craniovertebral (C7 manual + orelha) |
| Laterais | Joelho | Ângulo quadril–joelho–tornozelo (hiperextensão/flexo) |
| Laterais | Pelve | Ângulo EIAS–EIPS com a horizontal (manual) |
| Adams | Gibosidade | Diferença de altura entre os dois lados do tronco (manual) |

Resultados em graus (1 casa decimal) e, quando calibrado, em cm.

## 8. Motor de conclusão (3 camadas — nunca caixa-preta)

1. **Medir** (seção 7): números + confiança + origem do ponto (IA ou manual).
2. **Classificar com regras** — arquivo `assets/rules/regras_v1.json`, versionado e editável sem recompilar a lógica. Cada regra tem: medida, faixas (normal / leve / moderado / acentuado), texto do achado, e fonte de referência. Regras combinadas geram padrões, ex.:
   - cabeça anteriorizada + ombros protraídos + aumento da cifose → "compatível com padrão de síndrome cruzada superior";
   - anteversão pélvica + hiperlordose + hiperextensão de joelhos → "compatível com padrão de síndrome cruzada inferior".
   Os valores das faixas no arquivo inicial são **placeholders** marcados com `"revisar": true`; serão preenchidos pelo profissional responsável. Não invente valores clínicos como se fossem definitivos.
3. **Redigir** — o MVP gera a conclusão por **template** a partir dos achados (funciona offline). Deixe uma interface `ConclusionWriter` com uma segunda implementação, `LlmConclusionWriter`, que chama **o nosso backend** (fase 2), nunca o provedor de LLM direto do app. Ao LLM vão apenas os achados estruturados (sem fotos, sem nome do aluno).

Regras de segurança do texto:
- usar "sugere", "compatível com", "observa-se"; nunca "diagnóstico";
- cada frase da conclusão referencia a medida que a sustenta;
- conclusão que depende de ponto com confiança < 0,6 fica bloqueada até o profissional confirmar o ponto;
- o laudo registra a versão do app, do modelo de pose e do arquivo de regras.

## 9. Modelo de dados (Room)

- `Aluno` (id, nome, nascimento, sexo, alturaCm, pesoKg, lateralidade, observacoes, criadoEm)
- `Avaliacao` (id, alunoId, data, protocoloVersao, regrasVersao, status: RASCUNHO | EM_REVISAO | APROVADA, consentimentoEm, profissionalNome, profissionalRegistro, conclusaoFinal)
- `FotoAvaliacao` (id, avaliacaoId, slot, caminhoArquivo, rotacaoCorrecao, qualidadeOk, motivoReprovacao)
- `PontoAnatomico` (id, fotoId, tipo, x, y, confianca, origem: IA | MANUAL | AJUSTADO)
- `Medida` (id, fotoId, codigo, valor, unidade, classificacao, origemPontos)
- `Achado` (id, avaliacaoId, regraId, texto, status: SUGERIDO | ACEITO | EDITADO | REMOVIDO)

Coordenadas sempre normalizadas (0–1) em relação à imagem original.

## 10. Privacidade (LGPD)

- Fotos e dados ficam no armazenamento interno do app, criptografados (Jetpack Security / EncryptedFile).
- Consentimento obrigatório antes de carregar fotos.
- Opção de borrar o rosto nas imagens do PDF (usar os landmarks da face).
- Excluir aluno apaga fotos, pontos e avaliações.
- Nenhum dado sai do aparelho no MVP. Sem analytics de terceiros.

## 11. Plano de entregas

Trabalhe em etapas pequenas. Ao final de cada etapa: compilar, rodar os testes e me mostrar um resumo do que foi feito e como testar.

1. **Etapa 1 — Esqueleto:** projeto Android, Hilt, Room, navegação Compose, telas de alunos e cadastro.
2. **Etapa 2 — Fotos:** nova avaliação, consentimento, 8 slots com Photo Picker, leitura correta de EXIF/rotação, armazenamento interno.
3. **Etapa 3 — Pose:** integração MediaPipe PoseLandmarker, controle de qualidade, desenho dos pontos sobre a foto.
4. **Etapa 4 — Simetrógrafo:** grade, linha de prumo automática e arrastável, linhas horizontais, calibração por altura, correção de inclinação.
5. **Etapa 5 — Revisão:** pontos arrastáveis, marcação manual dos pontos faltantes, zoom/pan, recálculo ao vivo.
5.1 **Etapa 5.1 — Recorte de segmentos:** segmentação da pessoa, divisão automática nos 9 segmentos, laço manual, camadas arrastáveis/giráveis, contorno fantasma, espelhar e sobrepor com transparência, salvar estado (seção 5A).
6. **Etapa 6 — Medidas e regras:** módulo de geometria com testes, motor de regras com JSON, lista de achados.
7. **Etapa 7 — Conclusão e aprovação:** template de conclusão, edição item a item, aprovação do profissional.
8. **Etapa 8 — PDF e histórico:** relatório, comparação entre avaliações.

**Comece pela Etapa 1.** Antes de escrever código, me apresente: estrutura de pastas/módulos, dependências com versões, e qualquer dúvida sobre os requisitos.

## 12. Critérios de aceite do MVP

- Carregar 8 fotos e obter pontos + simetrógrafo em menos de 10 s no total em um aparelho intermediário.
- Arrastar um ponto recalcula as medidas daquela foto instantaneamente.
- Nenhum laudo PDF é gerado sem status APROVADA.
- Testes unitários cobrindo todas as funções de geometria e o motor de regras.
- App funciona 100% offline.

## 13. Fora do escopo do MVP

Backend e login na nuvem, LLM, câmera com guia de enquadramento, vídeo, app do aluno, exercícios, iOS, modelo próprio de IA. Deixe as interfaces preparadas, mas não implemente.

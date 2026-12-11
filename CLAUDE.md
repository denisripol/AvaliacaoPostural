# CLAUDE.md — Avaliação Postural com IA (Android)

Requisitos completos: `PROMPT_AVALIACAO_POSTURAL.md`. Este arquivo é o resumo para consulta rápida.
Em caso de conflito, o PROMPT prevalece. Responder ao usuário em **português**.

## Objetivo
App Android que recebe 8 fotos do aluno, aplica um **simetrógrafo digital** (grade + linha de prumo),
detecta pontos anatômicos no aparelho, mede desvios, classifica por regras e gera **conclusão preliminar**.
**O profissional sempre revisa, corrige e aprova.** A IA é assistente; a decisão é do profissional.

## Stack (obrigatória)
- Kotlin, Jetpack Compose + Material 3
- MVVM + Clean Architecture (`ui` / `domain` / `data`), DI com **Hilt**
- **MediaPipe Tasks Vision**: `PoseLandmarker` (modo IMAGE, `pose_landmarker_full`/`heavy`) e `ImageSegmenter` — tudo **on-device**
- Photo Picker (seleção múltipla); CameraX só na fase 2
- **Room** + armazenamento **interno** e criptografado para imagens (nunca pasta pública)
- PDF com `android.graphics.pdf.PdfDocument`
- Coroutines + Flow
- minSdk 26, targetSdk 37, compileSdk 37.1 (exigido pelo Compose BOM 2026.11.01)
- Versões centralizadas em `gradle/libs.versions.toml` (Kotlin 2.4.21, KSP 2.3.14, Hilt 2.60.1, Room 2.8.5,
  Navigation 3 1.2.2, SQLCipher 4.20.0). AGP 9 usa Kotlin embutido: não aplicar `kotlin-android`.
- Testes: JUnit; **obrigatórios** para toda a geometria (`domain/geometry`) e para o motor de regras
- Sem bibliotecas pagas. **Nenhuma chave de API no APK.** Sem analytics de terceiros. 100% offline no MVP.

## Módulos
- `:domain` — Kotlin/JVM puro: `model/`, `repository/` (interfaces), `usecase/`, depois `pose/`, `geometry/`, `rules/`, `conclusion/`.
  Fakes de teste em `domain/src/testFixtures` (usados também pelos testes do `:app`).
- `:data` — Android library: Room + SQLCipher (`local/db`), chave do banco no Keystore (`local/security`), repositórios, módulos Hilt.
  Schemas Room exportados em `data/schemas/` (versionar; toda mudança = nova versão + migração).
- `:app` — UI Compose por feature (`feature/<nome>/` com Screen + ViewModel + UiState), `navigation/` (Navigation 3, rotas `@Serializable : NavKey`), `di/`.
  ViewModel com argumento usa assisted injection (`@HiltViewModel(assistedFactory=...)`).

## Decisões do cliente (2026-12-01)
- Sexo: apenas Masculino/Feminino. Lateralidade: Destro/Canhoto/Ambidestro.
- Obrigatórios no aluno: nome, nascimento, sexo, **altura e peso** (serão usados para sugerir treino no futuro), lateralidade.
- Profissional: **um por aparelho** (genérico: qualquer profissional da saúde). Desde 2026-12-11 (Room v7): nome completo,
  como prefere ser chamado(a) (saudação), profissão (Educador físico / Fisioterapeuta / Outra + texto), conselho
  (CREF / CREFITO / Outro + sigla digitada), nº de registro e e-mail/telefone opcional (só guardado, não vai ao laudo).
  Laudo e aprovação usam `Profissional.registroCompleto` ("CREF 000000-G/MT"); perfis antigos (sem conselho) mantêm o
  número como estava.
- Criptografia: banco com SQLCipher; fotos (Etapa 2) com Tink + Keystore (Jetpack Security está deprecated).
- Faixas clínicas do `regras_v1.json` e slots 6–8 do protocolo: definidos pelo profissional.
- Adiados: bloqueio por PIN/biometria. Nome do app: **DOXA POSTURE** (2026-12-10, `app_name`).
- Git: um commit por etapa.

## Regras de arquitetura
- `domain` é Kotlin puro (sem Android). Geometria e motor de regras vivem lá, com testes.
- Detecção de pontos sempre atrás da interface `PoseDetector` (trocável por modelo próprio na fase 2).
- Redação da conclusão atrás de `ConclusionWriter`: `TemplateConclusionWriter` (MVP) e
  `LlmConclusionWriter` (fase 2, chama **nosso backend**, nunca o provedor de LLM; envia só achados estruturados, sem fotos e sem nome).
- Coordenadas de pontos sempre **normalizadas 0–1 em relação à imagem original** (atenção a EXIF, escala, letterboxing).
- Ombro/quadril do MediaPipe = **centro articular**, não acrômio/EIAS. Nomear explicitamente no código
  (ex.: `ombroCentroArticular`) e no relatório ("aproximado por IA" vs "marcado pelo profissional").
- Pontos não detectados pelo MediaPipe (C7, EIAS, EIPS, ângulos inferiores das escápulas, processos espinhosos) → marcação manual guiada.
- Medidas automáticas sempre sobre a foto original, nunca sobre segmentos recortados/movidos.

## Arquivos configuráveis (assets)
- `assets/protocol/protocolo_padrao.json` — 8 slots: `id`, `nome`, `vista` (ANTERIOR, POSTERIOR, LATERAL_D, LATERAL_E, ADAMS, OUTRA), `instrucoes_de_foto`, `pontos_necessarios`, `medidas`, `regra_linha_prumo`. Slots 6–8 a definir com o cliente.
- `assets/rules/regras_v1.json` — versionado; faixas normal/leve/moderado/acentuado, texto, fonte. Valores iniciais são **placeholders com `"revisar": true`**. **Nunca inventar valores clínicos como definitivos.**

## Segurança do texto da conclusão
- Usar "sugere", "compatível com", "observa-se"; **nunca "diagnóstico"**.
- Cada frase referencia a medida que a sustenta.
- Achado que depende de ponto com confiança < 0,6 fica bloqueado até o profissional confirmar o ponto.
- Laudo registra versão do app, do modelo de pose e do arquivo de regras.
- **PDF só com status APROVADA.**

## Modelo de dados (Room)
`Aluno`, `Avaliacao` (status RASCUNHO | EM_REVISAO | APROVADA), `FotoAvaliacao`, `PontoAnatomico` (origem IA | MANUAL | AJUSTADO),
`Medida`, `Achado` (SUGERIDO | ACEITO | EDITADO | REMOVIDO). Excluir aluno apaga em cascata fotos, pontos e avaliações (inclusive arquivos).

## LGPD
Dados e fotos criptografados no armazenamento interno; consentimento obrigatório antes de carregar fotos;
opção de borrar rosto no PDF; nada sai do aparelho no MVP.

## Fluxo de trabalho (seção 11)
Etapas pequenas. Ao fim de cada etapa: **compilar, rodar testes, resumir o que foi feito e como testar**.
1 Esqueleto (Hilt, Room, navegação, alunos) · 2 Fotos (consentimento, 8 slots, EXIF, armazenamento) ·
3 Pose (MediaPipe, qualidade, pontos) · 4 Simetrógrafo · 5 Revisão (pontos arrastáveis, manual, zoom) ·
5.1 Recorte de segmentos · 6 Medidas e regras · 7 Conclusão e aprovação · 8 PDF e histórico.
Fora do escopo do MVP: backend, login, LLM, câmera guiada, vídeo, app do aluno, iOS, modelo próprio (só deixar interfaces).

## Comandos (Windows)
- Build + testes + lint: `./gradlew test assembleDebug lintDebug`
- Testes instrumentados (precisa de aparelho/emulador): `./gradlew connectedAndroidTest`
- Ao rodar gradle pelo Bash, redirecionar stdin (`</dev/null`) e não usar `cat >` sem heredoc. Python não está instalado.
- Não há emulador/AVD configurado; validação local = testes de JVM.

## Fotos (Etapa 2)
- Importação: Photo Picker → `ArmazenamentoFotosImpl` lê a URI (limite 40 MB) → `ProcessadorImagem` aplica EXIF aos pixels,
  limita lado maior a 2560 px, recomprime JPEG SEM metadados → grava cifrado (Tink StreamingAead, AD = caminho relativo)
  em `filesDir/fotos/<avaliacaoId>/slotN_<uuid>.jpg.enc`. Coordenadas do app são relativas a essa imagem já em pé.
- Exibição: `FotoCifrada` (composable) → `CarregadorImagens` decifra só em memória (LRU). Nunca gravar a versão em claro.
- Exclusão de arquivos é feita nos casos de uso (`ExcluirAluno`, `ExcluirAvaliacao`, `RemoverFoto`, troca em `ImportarFoto`);
  o banco apaga em cascata (FK ON DELETE CASCADE; Room liga `PRAGMA foreign_keys`).
- Protocolo: `data/src/main/assets/protocol/protocolo_padrao.json`, validado por `ProtocoloParser` (códigos desconhecidos = erro);
  o teste `ProtocoloParserTest` lê o arquivo real. Pontos em `TipoPonto` (lados = do aluno; `_CENTRO_ARTICULAR` p/ MediaPipe).
- Qualidade básica na importação (`ValidarFotoBasica`): resolução e retrato; a Etapa 3 acrescenta os motivos por pose.
- Termo de consentimento: texto em strings.xml, versão em `TERMO_CONSENTIMENTO_VERSAO` (incrementar ao mudar o texto).

## Pose e qualidade (Etapa 3)
- `PoseDetector` (domain) → `MediaPipePoseDetector` (data): PoseLandmarker modo IMAGE, CPU, numPoses=2, instância única + Mutex.
  Modelo em `data/src/main/assets/models/pose_landmarker_full.task` (float16 v1); versão/SHA-256 em `ModeloPose`
  (teste `ModeloPoseTest` falha se o arquivo mudar sem atualizar). Detecção numa cópia de 1280 px.
- `AnalisadorImagem` → brilho e nitidez (variância do Laplaciano) numa cópia de 512 px exatos (`CarregadorImagens.carregarExato`).
- Regras em `ControleQualidade` (puro, testado): confiança média ≥ 0,6 só dos pontos IA da vista (laterais não são
  penalizadas pelo lado oculto); corpo inteiro = nariz, calcanhares e pontas dos pés dentro da foto (só vistas em pé);
  duplicatas da mesma pessoa removidas por sobreposição de caixas. BRILHO_MINIMO e NITIDEZ_MINIMA precisam ser calibrados com fotos reais.
- `AnalisarFoto` roda automaticamente após importar e, ao abrir a tela, para fotos com `analisadaEm == null`.
  `salvarAnalise` é transacional, só grava se a foto ainda é a mesma (id + caminho) e preserva pontos MANUAL/AJUSTADO.
- Room v3: `ponto_anatomico` (FK cascade na foto) + `foto_avaliacao.analisada_em/modelo_pose`.
- Tela `FotoPontosScreen`: foto numa caixa com a MESMA proporção da imagem → ponto normalizado × tamanho da caixa (sem letterbox).
- Log de tempo da detecção: tag `AvaliacaoPose` no logcat.
- APK debug ~100 MB (libs nativas do MediaPipe para 4 ABIs); publicar como App Bundle.

## Simetrógrafo (Etapa 4)
- Geometria pura em `domain/geometry`: `Ponto` (PIXELS da imagem, y para baixo), `Geometria.girar` (horário = convenção
  do Canvas), `anguloDaVertical`, `paraCorrigido`/`doCorrigido`. Sempre calcular ângulos em pixels, nunca em 0–1.
- "Sistema corrigido" = imagem girada por −rotacaoCorrecao em torno do centro; nele a vertical real é o eixo y.
  A foto NÃO é girada na tela: o canvas do simetrógrafo é girado por +rotação. Medidas (Etapa 6) usam pontos corrigidos.
- `CalculoSimetrografo.calcular(...)`: prumo pela regra da vista (tornozelos/calcanhares/à frente do tornozelo/linha
  média), topo da cabeça estimado (olhos − 0,5 × olhos→ombros), base = ponto mais baixo dos pés,
  `px/cm = (base − topo) / altura_cm`, grade 5/10 cm alinhada ao prumo e à base, níveis D/E nas vistas frontais
  (pelve usa EIAS/EIPS manuais se existirem). Pontos MANUAL/AJUSTADO têm prioridade sobre IA.
  Constantes REVISAR: FATOR_TOPO_CABECA, FATOR_ANTERIOR_MALEOLO. Inclinação limitada a ±15°.
- Ajustes persistidos na foto (Room v4, normalizados no sistema corrigido; null = automático):
  rotacao_correcao, linha_prumo_x, topo_cabeca_y, base_y.
- Tela `FotoPontosScreen` (simetrógrafo + pontos): VM recebe toques em pixels da imagem (`telaParaImagem`),
  faz hit-test no sistema corrigido (tolerância 24 dp). Ferramentas: Inclinação (linha verde com 2 alças) e Calibração
  (linhas roxas topo/base). Zoom/pan e arrastar pontos ficam para a Etapa 5.

## Revisão de pontos (Etapa 5)
- `EditarPontos` (domain): mover (IA → AJUSTADO), confirmar (IA → AJUSTADO sem mover), marcar (MANUAL; tipo simples
  move o existente em vez de duplicar; PROCESSO_ESPINHOSO acumula com `ordem`), remover (só MANUAL). Tudo bloqueado se APROVADA.
- Decisão: "confirmar ponto de baixa confiança" = origem AJUSTADO (revisado pelo profissional). `pontoBaixaConfianca`
  só vale para origem IA, então confirmar desbloqueia a conclusão (seção 8).
- `FotoComPontos.pontosEfetivos` (um por tipo, profissional > IA, + todos da coluna) é o que se desenha e mede.
  `itensRevisao`/`pendenciasRevisao` = pontos exigidos pela vista ainda não marcados ou com baixa confiança.
- Reanálise não recria ponto da IA para tipo já revisado (`AnalisarFoto` filtra).
- `GuiaMarcacao.estimar` (domain, REVISAR proporções): círculo tracejado "costuma ficar aqui" na marcação manual; nunca gravado.
- Tela: gesto único em `AreaFoto` (1 dedo em ponto/linha = arrasta; vazio/2 dedos = zoom/pan; toque = seleciona ou marca).
  `EstadoZoom` (puro, testado) com graphicsLayer(transformOrigin 0,0); desenhos usam `escala = 1/zoom` para manter espessura.
  VM aplica `pontoEmEdicao` sobre os dados → simetrógrafo e itens recalculam ao vivo durante o arraste.
  Encostar sem mover não grava nada (flag `movido`).

## Recorte de segmentos (Etapa 5.1)
- `SegmentadorPessoa` (domain) → `MediaPipeSegmentador`: selfie_segmenter float16 v1 (`ModeloSegmentacao`, SHA-256 testado).
  Recorta a caixa da pessoa (pelos pontos) e segmenta em faixas quase quadradas com sobreposição (modelo é 256×256);
  polaridade do canal conferida nos pontos do tronco. Máscara da pessoa fica em cache por foto (`pessoa.msk.enc`).
- `Mascara` (domain): ALPHA_8 na resolução da imagem, RECORTADA à caixa envolvente (x0,y0). `doPoligono` (laço),
  `Pincel.aplicar` (ajuste), `Contorno.extrair` (marching squares encadeado → tracejado contínuo),
  `DivisaoSegmentos.dividir` (9 segmentos: polígonos tronco/pelve + "ossos" de cabeça/braços/pernas/pés; pixel vai
  para a região mais próxima; constantes REVISAR), `TransformacaoPeca` (escala/espelho → rotação → translação em torno do pivô).
- Arquivos: máscaras em `<foto>.jpg.enc.mascaras/*.msk.enc` (apagar/trocar a foto apaga junto), formato `MascaraCodec`
  (MSK1 + deflate) cifrado; capturas em `fotos/<av>/capturas/`. Room v5: `camada_recorte` (FK foto), `captura_analise` (FK avaliação).
- Tela `RecorteScreen`: peças em `graphicsLayer` (transformOrigin = pivô); pontos da peça desenhados dentro da camada
  (movem junto); contorno fantasma tracejado; rascunho do pincel em camada Offscreen (remover = BlendMode.Clear).
  Pincel é aplicado à máscara só ao confirmar. Captura via `rememberGraphicsLayer().toImageBitmap()` → JPEG cifrado.
  Medidas NUNCA usam as peças movidas.

## Medidas e regras (Etapa 6)
- `CalculoMedidas` (domain/geometry, puro, testado): as 12 medidas da seção 7 em PIXELS do sistema corrigido, com pontos
  efetivos (profissional > IA). `Medida.valor` = MAGNITUDE com 1 casa + `direcao` (enum `Direcao`, significado por medida),
  exceto ANTERIORIZACAO_CABECA = ângulo craniovertebral bruto (menor = pior). Desníveis trazem `valorCm` quando calibrado;
  distâncias (DESVIO_LATERAL_CORPO, ALINHAMENTO_PRUMO) exigem calibração (`SEM_CALIBRACAO`). Medidas com mais de um valor
  usam `ComponenteMedida` (D/E, OMBROS/PELVE, ORELHA..TORNOZELO). Sentido do olhar nas laterais: calcanhar→ponta do pé,
  senão nariz×orelha. `aproximada` = centro articular no lugar do ponto anatômico (pelve sem EIAS; retropé).
  `Medida.bloqueada` = usa ponto IA com confiança < 0,6 (seção 8).
- Decisões: GIBOSIDADE = ângulo da reta TRONCO_ADAMS D–E com a horizontal (tipo escoliômetro) + lado mais alto;
  valgo/varo = joelho/calcanhar em direção à (ou para longe da) linha média; CVA medido para a frente do aluno.
- Regras: `data/src/main/assets/rules/regras_v1.json` → `RegrasParser` (valida enums, faixas [min,max) sem sobreposição,
  placeholders `{valor} {valor_cm} {componente} {classificacao}`, proíbe "diagnóstico"). Teste lê o arquivo real e exige
  regra para toda medida. TODAS as faixas são placeholders `"revisar": true`. Regra filtra por componente e/ou direção;
  texto por direção. Padrões (síndromes cruzadas) = todas as condições (regra + mínima + direção) atendidas.
- `MotorRegras.avaliar` → `ResultadoRegras` (medidas classificadas, achados ≠ NORMAL com `chave` estável, padrões).
  `ObservarResultadoAvaliacao` recalcula tudo a cada mudança; NADA é gravado (tabelas Medida/Achado e `regrasVersao`
  ficam para a Etapa 7, como "fotografia" na aprovação).
- UI: painel "Medidas desta foto" na `FotoPontosScreen` (ao vivo durante o arraste); tela `AchadosScreen`
  (rota `AchadosAvaliacao`, botão "Medidas e achados" nas fotos) com aviso de faixas provisórias, bloqueios e padrões.

## Conclusão e aprovação (Etapa 7)
- `ItemConclusao.montar(resultado, decisoes)` (domain/conclusion): achados (por foto) + padrões (`P|id`) + observações
  do profissional (`O|uuid`). Decisão gravada (`DecisaoAchado`, tabela `achado`) liga-se ao achado pela `chave` e guarda o
  `textoSugerido` visto: se a sugestão mudar (ponto movido), a decisão perde validade e o item volta a pendente.
  Achado bloqueado (ponto IA < 0,6) nunca entra; só pode ser removido (ou o ponto confirmado).
- `ConclusionWriter` → `TemplateConclusionWriter` (domain, bind no DataModule): cada frase + "[Medida, componente: valor
  (cm); origem dos pontos]". `EntradaConclusao` só tem dados estruturados (sem nome/fotos). `LlmConclusionWriter`
  (data/conclusao) é stub da fase 2: lança UnsupportedOperationException; `corpoRequisicao` testado.
- `VerificacaoAprovacao`: JA_APROVADA, SEM_PROFISSIONAL, SEM_FOTOS, ITENS_PENDENTES, ITENS_BLOQUEADOS, CONCLUSAO_VAZIA,
  TERMO_PROIBIDO ("diagnóstic" no texto final). `AprovarAvaliacao` reconfere com os dados atuais e grava numa transação:
  avaliação (APROVADA, aprovada_em, profissional, conclusão, regras_versao, versao_app via `InfoApp`/PackageManager),
  todas as decisões (com regraId/slot/classificação) e as medidas (`MedidaRegistrada`, tabela `medida`).
- Status: RASCUNHO → EM_REVISAO na primeira decisão/edição de texto → APROVADA. Sem "reabrir" (não pedido).
- Room v6 (AutoMigration 5→6). Tela `ConclusaoScreen` (rota `ConclusaoAvaliacao`, botão nas fotos): itens com
  Aceitar/Editar/Remover/Desfazer, observações, texto com gravação automática (800 ms), pendências e confirmação.

## Laudo em PDF e histórico (Etapa 8)
- `GerarLaudo` (domain/usecase/laudo): recusa se status != APROVADA (seção 12); monta `ConteudoLaudo` com medidas da
  tabela `medida` (registro da aprovação), simetrógrafo recalculado dos ajustes gravados, pontos efetivos, capturas,
  versões (app, modelos de pose, regras, protocolo). `GeradorLaudo` → `GeradorLaudoPdf` (data/laudo, PdfDocument A4):
  capa, uma página por foto (foto ~2× o tamanho impresso + grade/prumo/níveis no sistema corrigido + pontos laranja=IA
  e verde=profissional + tabela), conclusão com assinatura, capturas com legenda. Textos do laudo em `NomesRelatorio`.
- Rosto: `RegiaoRosto.estimar` (domain, pontos da face, caixa generosa) → pixelação forte numa CÓPIA do bitmap. Opção
  ligada por padrão.
- PDF temporário em `cacheDir/laudos/` (FileProvider `${applicationId}.arquivos`, só essa pasta): Abrir/Compartilhar
  com permissão temporária, ou Salvar via CreateDocument. Não é apagado ao sair da tela (o app de destino pode ler
  depois); é substituído na próxima geração e apagado no `AvaliacaoPosturalApp.onCreate`.
- Histórico: `ObservarAvaliacoesAprovadas` + `CompararAvaliacoes` (só aprovadas, mesmo aluno, A = mais antiga) →
  `ComparacaoAvaliacoes.comparar` junta por (vista, medida, componente); diferença = B − A (magnitude), `sentidoMudou`,
  `variacaoClassificacao`. Tela `ComparacaoScreen` (botão no detalhe do aluno com ≥ 2 aprovadas): fotos lado a lado
  por vista + tabela.

## Visual
- Referência: `docs/novo_layout.png` (4 telas). Tema escuro FIXO (sem cor dinâmica nem tema claro): cores em
  `ui/theme/Color.kt` (`Paleta`: fundo #0E3A47, cartão #14495A, grade #2C6670, destaque #BFE6E3, alerta #E2674F,
  texto #E8F4F3, secundário #9DC3C4); `values/colors.xml` repete o fundo para a janela (sem clarão ao abrir).
- Navegação: 1º acesso (sem perfil gravado, decidido por `DestinoInicialViewModel`, sem flag separada) começa em
  `CadastroProfissional`; ao concluir, a pilha vira só `[Abertura]`. Depois: `Abertura` → `Avaliacoes` → `ListaAlunos` →
  `DetalheAluno`. Voltar de Avaliações reabre a abertura na página 2 (PagerState salvo na entrada). "Novo aluno" grava e segue para o detalhe do aluno
  criado (substitui o formulário na pilha). Excluir aluno tira da pilha o detalhe dele e o que estiver acima.
- Perfil profissional: só em painel de baixo (`PerfilProfissionalSheet`), aberto pelo `BotaoPerfil` da Abertura e de Avaliações
  (ponto dourado = sem perfil), com o mesmo `FormularioProfissional` do cadastro e pela pendência SEM_PROFISSIONAL da conclusão. Não há mais rota nem banner de perfil.
  O VM vive com a tela que mostra o painel; `recarregar()` ao fechar descarta edições e o "concluído".
- Cadastro e Abertura (ref. `docs/PROMPT_CADASTRO_E_ABERTURA.md`, `docs/tela0..2_*.png`, `docs/bonequinho_girando.gif`;
  substitui `PROMPT_TELA_ABERTURA.md`): visual em `ui/components/VisualDoxa.kt` (`fundoDoxa(comGrade)` com gradiente,
  brilhos e arcos dourados nos cantos; `LogoDoxa`, `CabecalhoDoxa`, `LinhaDourada`, `BotaoDourado`, `IndicadorPaginas`,
  `textoComDestaque`). Abertura = `HorizontalPager` de 2 páginas com virada "de livro" (graphicsLayer rotationY em torno
  da borda). Página 2: `BonecoGirando` (Canvas, 3 s/volta, parado se ANIMATOR_DURATION_SCALE = 0) e `MedalhaDourada`.
  Os dois botões dourados usam o gradiente da seção 0 do prompt (#FFD467 → #E9A92C, texto #0B2E36).
- Avaliações (`feature/inicio`, mesmo `InicioViewModel` da abertura): `Modifier.fundoAbertura(alfaGrade)` = gradiente
  radial + grade 40 dp com 35%. Demais telas seguem #0E3A47.
- `Modifier.fundoSimetrografo()` (ui/components): grade discreta estática das telas de cadastro (lista, detalhe,
  formulário). Nada nas telas de foto/medida.
- Componentes em `ui/components/Cartoes.kt`: `Cartao`, `BotaoPrincipalGrande`, `CartaoNavegacao`, `SeloStatus`.
- Lista de alunos mostra a data da última avaliação (`ObservarUltimaAvaliacaoPorAluno`, consulta MAX(data));
  histórico mostra "N fotos · N achados" nas aprovadas (`ResumoAvaliacao.totalAchados`, itens ACEITO/EDITADO sem
  observações). Consultas novas, sem mudança de schema.
- Cores do simetrógrafo nas fotos e no PDF (pontos laranja = IA, verde = profissional) NÃO seguem a paleta nova (decisão
  de 2026-12-11, para não mudar a legenda do laudo).
- Ícone: logo DOXA (prata + X dourado) sobre fundo preto. Adaptive icon em `mipmap-anydpi` com PNGs por densidade
  (`ic_launcher_foreground`, `ic_launcher_monochrome` p/ ícone temático) e `ic_launcher-playstore.png` (512 px) em `app/src/main`.

## Estado atual
- Etapa 1 concluída (2026-12-01): módulos, Hilt, Room+SQLCipher, Navigation 3, lista/cadastro/edição/exclusão de alunos, perfil do profissional.
- Etapa 2 concluída (2026-12-01): detalhe do aluno, consentimento, avaliação (Room v2), 8 slots com Photo Picker, EXIF, Tink.
- Etapa 3 concluída (2026-12-01): MediaPipe no aparelho, controle de qualidade automático, pontos desenhados sobre a foto.
- Pendências com o cliente: slots 6–8 do protocolo (hoje "Foto adicional", vista OUTRA); revisão jurídica do texto do termo;
  calibrar limiares de brilho/nitidez com fotos reais; medir tempo de 8 fotos num aparelho intermediário.
- Etapa 4 concluída (2026-12-01): simetrógrafo digital completo (grade, prumo arrastável, níveis, calibração, inclinação).
- Etapa 5 concluída (2026-12-01): pontos arrastáveis, marcação manual guiada, confirmar/remover, zoom/pan, recálculo ao vivo.
- Etapa 5.1 concluída (2026-12-01): recorte automático (9 segmentos) e por laço, pincel, camadas, espelho, transparência, captura.
- Etapa 6 concluída (2026-12-01): 12 medidas, regras_v1.json (provisório), motor de regras, padrões, lista de achados.
- Etapa 7 concluída (2026-12-01): revisão item a item, observações, texto por template, aprovação com registro.
- Etapa 8 concluída (2026-12-01): laudo em PDF (só aprovada, rosto borrado opcional, capturas), histórico e comparação.
  MVP completo segundo a seção 11.
- Novo layout (2026-12-11): tema escuro fixo, perfil em painel de baixo, cadastro no 1º acesso, abertura em 2 páginas e
  Avaliações (ver "Visual"). Testes instrumentados novos (`CadastroParaAberturaTest`, `MigracaoProfissionalTest`) só
  compilados aqui: rodar com `connectedAndroidTest`.
- Ainda não validado em aparelho real (Etapas 2–8): o usuário não reportou testes no dispositivo. O PDF nunca foi
  aberto num visualizador real (tamanho do arquivo, aparência e borrar rosto precisam de conferência).
- Pendência com o cliente: preencher faixas e fontes do regras_v1.json; validar convenções de sinal das medidas;
  revisar textos fixos do template (abertura/fechamento) e decidir se haverá "reabrir avaliação aprovada".
- Próximos passos: validação em aparelho, calibração com o cliente, faixas clínicas; fase 2 (backend/LLM, câmera guiada).

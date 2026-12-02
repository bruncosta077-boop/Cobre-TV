## 2026-11-29 — Cobre TV 0.20.0-rc.1: continuidade e robustez (patch recebido)

- Novos arquivos: `TvTrackIndex.kt` (faixa por `mediaId` e capa por álbum), `TvResumeState.kt` (retomada), `TvPlaybackRecovery.kt` (política de recuperação) e `TvSleepTimer.kt`.
- `CobrePlaybackService`: listener de erro, salvamento da fila e timer de sono ficam no serviço (valem com a tela fechada); o listener é adicionado em `buildPlayer` para valer também no player recriado pelo EQ; `WAKE_MODE_NETWORK` (permissão `WAKE_LOCK`) e timeouts HTTP de 10 s/20 s.
- `DesktopLibraryRepository`: `CoverSize` (miniatura/grande), `peekCover`, semáforo de 4 downloads e limpeza de disco com intervalo. Caches de catálogo e capas da 0.18/0.19 foram mantidos.
- Limitação conhecida: escrito em ambiente sem Android SDK/Gradle; os testes unitários novos não foram executados lá. Rodar `testDebugUnitTest`, `lintDebug` e `assembleDebug` e conferir na TV: retomar fila, play após longa pausa, timer de sono e mover itens da fila.

## 2026-11-29 — Cobre TV 0.18.0-rc.1: visual, tipografia e cache ampliado

- Aparência agora oferece fonte do sistema/serifada/monoespaçada, tamanho 100%, 110% ou 120% e cor automática/alto contraste/cobre. Padrão em 110%; preferências ficam salvas e no backup.
- O símbolo do app aparece sozinho na navegação e em monocromático no player, fila e modo ambiente. Mantém a versão colorida nas telas normais.
- Aumentei cache de capas para 48 MB em memória e 512 MB em disco, com validade de 60 dias e limite de 4 MB por imagem recebida; o decoder reduz para até 700 px.
- Adicionei cache persistente privado do catálogo de faixas/álbuns, separado por conta e computador: até 96 MB entre catálogos e 60 dias. Ao iniciar, a TV mostra a cópia salva e atualiza do Desktop em seguida. O cache inclui somente metadados usados na biblioteca e não persiste caminhos, sessões, tokens ou áudio. O catálogo tem limite de resposta de 16 MB e 50 mil faixas para proteger a memória.
- Backup JSON agora inclui fonte, tamanho e cor. Preferências e endereços permanecem locais; nenhum segredo é exportado.
- Otimização preserva leitura/parse de rede e cache em I/O, grade sob demanda com chaves estáveis e movimentos da tela ambiente na camada gráfica. Não medi FPS com profiler, então não afirmo um número garantido.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram em JDK 17: 28 testes, sem falhas. Instalei pela ADB na Mi TV; `dumpsys package` confirmou `versionCode=22`, `versionName=0.18.0-rc.1`.
- APK debug/RC: 12.467.150 bytes; SHA-256 `26B23DC306A9E04C7D3B49AADFBADF00B0420D78426CE3F49A90CDA164E4CE04`.
- Cobre Connect: a TV publica “tocando agora” na presença da conta. Comandos do Mobile/Desktop para controlar TV e transferência de reprodução ainda faltam.
- Publicação: [Release 0.18.0-rc.1 no GitHub](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.18.0-rc.1); o registro será confirmado após subir o commit, a tag e o APK.

## 2026-11-29 — Cobre TV 0.17.0-rc.1: refinamento visual amplo

- Reorganizei as Preferências com ícones em todas as categorias e nos cartões, hierarquia menor e dimensões que acompanham o conteúdo. Reduzi o excesso nos cabeçalhos, páginas de álbum/artista, fila e botões; mantive o contorno e a navegação D-pad.
- A busca da biblioteca abre a partir da lupa e usa um campo menor. O modo ambiente agora tem capa de 300 dp com movimento lento, título discreto e sem instrução persistente na tela. O fundo com degradê da capa pode ser ligado/desligado em Aparência; a escolha fica salva.
- Adicionei exportação/importação de backup JSON de preferências: tema, fundo do álbum, modo ambiente/temporizador, letras, aleatório/repetição, endereços do Server/Desktop e favoritos. Tokens, sessões, senhas e e-mail da conta não são exportados. O backup é um arquivo escolhido pelo usuário; ainda não há sincronização de preferências no Server.
- A página Sobre identifica Bruno C S Moraes e o colaborador @dilucas00, explica a licença proprietária e abre a relação de licenças dos componentes em `THIRD-PARTY-LICENSES.md`.
- Cache de capas existente confirmado: LRU de 24 MB em memória, cache persistente até 96 MB/30 dias, decodificação limitada a 700 px. A leitura e o filtro de busca permanecem fora da thread visual; grades preguiçosas usam chaves estáveis. Animação do modo ambiente usa atualização de camada gráfica. Isso reduz trabalho no scroll e evita pressionar a UI, mas não registrei medição formal de 60 fps com profiler.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram em JDK 17. Foram 28 testes, sem falhas. Instalado na Mi TV por ADB; `dumpsys package` confirmou `versionCode=21`, `versionName=0.17.0-rc.1`.
- APK debug/RC: 12.765.621 bytes; SHA-256 `A1C6E44368E0DEB61F4E19C055A28EA138F63DC9C4548920F35E1F05FAC386A5`.
- Estado do Cobre Connect: a TV publica “tocando agora” na presença do Cobre ID. Comando remoto pelo Mobile/Desktop e transferência da sessão ainda faltam.
- Essa compilação intermediária foi instalada localmente. Os ajustes visuais foram consolidados na `0.18.0-rc.1`, que será a próxima publicação.
## 2026-11-29 — Cobre TV 0.14.0-rc.1: Cobre Replay

- Adicionei um histórico de audição local à TV. Uma sessão vira reprodução contada quando a faixa foi ouvida por pelo menos 30 segundos; registros guardam somente título/artista/álbum, horário e duração ouvida, com limite de 2.000 eventos.
- A nova página Cobre Replay mostra total de reproduções, tempo ouvido e os cinco artistas, álbuns e faixas mais tocados por ano. A navegação e a escolha do ano usam o controle remoto.
- O resumo começa a ser coletado nesta versão; dados anteriores não são simulados. Nenhum áudio, caminho de arquivo ou credencial é guardado no histórico.
- Próximas prioridades anotadas: reduzir tamanho/peso visual dos ícones de navegação para uma TV; encurtar o fluxo de entrada e conexão em um único caminho; adicionar filtros de biblioteca. Preservar os controles grandes apenas onde são importantes para foco e uso com D-pad.
- Integração seguinte: sessão compartilhada de reprodução entre Desktop, Mobile e TV. O dispositivo que toca deve publicar “tocando agora” e aceitar comandos dos outros aparelhos após autorização; avaliar o protocolo já disponível no Desktop/Server/Mobile antes de criar endpoints novos. Meta: identificar um único destino (“controlar TV”/“controlar computador”) com estado sincronizado, sem duplicar conexões ou expor tokens.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram em Java 17; 28 testes, zero falhas. APK debug/RC: 12.835.464 bytes; SHA-256 `D6EB4AC18F573AFF59AE943A0D00BBF7FEB8EE308F7C40A1FAF0739A8319DF67`.
- Commit `4fe7e29`, tag `v0.14.0-rc.1` e APK publicado em https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.14.0-rc.1. A TV foi deixada na versão 0.12.0-rc.1.
- A TV do usuário permanece instalada em 0.12.0-rc.1 até ele conferir; não instalar versões seguintes sem pedido explícito.

## 2026-11-29 — Cobre TV 0.11.0-rc.1: player adapta-se às letras

- A tela de reprodução agora esconde o painel automaticamente quando não existe letra ou a busca está desligada. Quando há letra, o usuário alterna sua exibição por um botão acessível pelo controle.
- Sem o painel de letras, a área da capa/vinil aumenta, eliminando o espaço sem conteúdo e mantendo o foco nas informações essenciais.
- Favoritos de álbuns agora têm estrela no detalhe e uma seção dedicada na navegação; são salvos localmente no aparelho.
- Adicionei o checador de áudio dentro do player: estado real do Media3, codec/qualidade recebido do Desktop, saídas disponíveis listadas pelo Android, volume do sistema e métricas recentes do stream.
- Incluí bip opcional de teste pela saída de mídia; a reprodução é pausada por menos de um segundo e retomada depois. O painel deixa claro que o Android não informa a rota selecionada nem o formato negociado com receiver/passthrough.
- Capas passam a usar cache em memória e persistente de 96 MB com validade de 30 dias; nomes de arquivos são hashes e nenhum token/endereço é armazenado junto às imagens.
- O sink padrão Media3 foi mantido. Testes unitários, lint e APK passaram localmente. A compilação final foi publicada como [0.11.0-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.11.0-rc.1); o APK tem 12.622.478 bytes e SHA-256 `8352833E9EC16676E7C5BC758283D7BA657435DF4029BFFE37BE50E20F186D9B`. O usuário dispensou repetir o teste físico desta compilação.
## 2026-11-29 — Cobre TV 0.16.0-rc.1: ícones compactos e preferências

- Reduzi a presença visual dos botões de ordenar, gênero e aleatório na biblioteca, mantendo foco claro no controle remoto.
- Corrigi o fechamento da condição de Aparência que ocultava as categorias Reprodução e Letras. As preferências existentes agora ficam visíveis ao entrar em cada página.
- Reprodução inclui aleatório, repetição e temporizador do modo ambiente; Letras inclui busca LRCLIB persistida e explicação de uso.
- Validação: 28 testes unitários, lint e montagem passaram. APK 12.438.460 bytes; SHA-256 `9dd2e71f48a106227da9e28babe1bf2f83a14de5daa9e32c2dc513ec6e4f07d5`. Publicado na release [v0.16.0-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.16.0-rc.1), instalado via ADB e conferido na Mi TV (versionCode 20). App aberto para conferência do usuário.
## Próximas melhorias anotadas

- **Já disponível:** busca, gênero, ordenação, década, Favoritos, Álbum do dia, Cobre Replay local, fila que permite mover/remover, letras LRCLIB e biografia da banda quando encontrada.
- **Cache:** capas e catálogo agora têm cache local ampliado e protegido por conta/computador; download offline de áudio ainda não existe.
- **Visualização:** player em modo capa/vinil, letras opcionais e modo ambiente de movimento lento estão disponíveis. Notificação persistente ao entrar no modo ambiente ainda não existe; VU/espectro só deve entrar se puder ser feito sem desestabilizar o áudio.
- **Biblioteca/contexto:** filtros e visualizações existentes usam metadados locais; artistas ainda não têm créditos completos de produtor/músicos. Last.fm e sincronização de histórico entre aparelhos ainda faltam.
- **Áudio:** checador informa formato/qualidade do arquivo, estado do player, saídas reportadas pelo Android e métricas do stream. Rota HDMI efetiva não é exposta pelo Android. Equalizador paramétrico, ReplayGain e pausa Lado A/Lado B ainda exigem implementação e validação no caminho real de áudio.
- **Connect/Jam:** presença e “tocando agora” são compartilhados; controle remoto pelo Mobile/Desktop, transferência de sessão e fila colaborativa ainda não estão prontos.
## 2026-11-29 — Cobre TV 0.10.0-rc.1: fila de reprodução

- Adicionei uma tela “Fila de reprodução” acessível no player. Exibe itens e permite ir direto a uma faixa, mover faixa acima/abaixo e remover, usando botões visíveis e navegáveis pelo D-pad.
- Instalei a build na Mi TV. Confirmei a tela, foco de controle e a ação “Descer”, que mudou a ordem em runtime. Mantive a tela aberta para o usuário conferir; a fila atual é somente estado da sessão de reprodução.
- `:app:testDebugUnitTest` e `:app:lintDebug` passaram após a mudança; compilação final do APK passou. Código na `main` no commit `ff1313f`, tag `v0.10.0-rc.1`; APK de depuração/RC (12.360.452 bytes, SHA-256 `BA8BDA11996F9A0BE68F93E40B7C807D9419C35457A552D4F448B107965A5161`) publicado no [GitHub Release 0.10.0-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.10.0-rc.1).
## 2026-11-29 — Cobre TV 0.9.0-rc.1: redesign, cache e reprodução

- Incorporei o patch recebido: nova composição para TV, navegação D-pad com foco evidente, biblioteca/álbuns/artistas, player em tela cheia, letras quando disponíveis, modo vinil e cache de capas com decodificação menor. Os ícones Cobre foram desenhados vetorialmente no app a partir da referência enviada, sem depender da imagem raster em cada resolução.
- O usuário relatou ausência de áudio. A análise PCM do VU experimental era a única alteração recente no sink e a medição indicou silêncio; removi esse processador da cadeia e voltei ao sink padrão Media3. Após instalar a compilação na Mi TV, o player retomou o avanço da faixa e o usuário confirmou que o som voltou. O VU não é anunciado nem selecionável nesta versão.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram localmente. Build instalado via ADB na Mi TV. Biblioteca com 463 álbuns/4.610 faixas, tela de álbum, controles D-pad e reprodução observados; a confirmação auditiva veio do usuário.
- Código publicado em `main` no commit `bf007a0`, tag `v0.9.0-rc.1`; APK de depuração/RC (12.571.184 bytes, SHA-256 `7540CC68CA9868091BCF6E91AC688685B215E6C8193C729F3B45E873798FF673`) anexado ao [GitHub Release 0.9.0-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.9.0-rc.1).
# Registro de trabalho — Cobre TV

## 2026-11-29 — Cobre TV 0.19.0-rc.1: processamento de áudio e identidade

- A tela principal da biblioteca mostra o símbolo e o nome “Cobre”. No player, na fila e nas demais telas, a marca usa só o símbolo. No modo ambiente ele fica monocromático, pequeno, discreto e encostado no canto; a capa ou o vinil continuam como elemento visual central.
- Adicionei em Configurações → Áudio um equalizador paramétrico PCM com 16 ou 32 bandas. Pelo controle remoto, cada banda ajusta frequência central, ganho de −9 a +9 dB e fator Q. As preferências são salvas e entram no backup JSON.
- Adicionei crossfeed estéreo desligado/leve/médio para fones. EQ e crossfeed ficam desligados por padrão; ao aplicar, o MediaSession troca o player, preserva a fila, posição, repetição e aleatório, e retoma a reprodução.
- O caminho DSP atua em PCM; quando os efeitos estão desligados o sink padrão preserva passthrough/offload quando o Android oferece suporte. A tela do caminho do sinal resume os efeitos ativos.
- Gapless fica automático quando o arquivo traz metadados de encoder delay/padding. Não adicionei um controle de oversampling: a taxa de saída é negociada pelo Android/receiver e forçar uma taxa acima não melhora o conteúdo original nem garante saída sem reamostragem.
- Validação: `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram. São 30 testes unitários, sem falhas/erros. `aapt` confirmou `versionCode=23` e `versionName=0.19.0-rc.1`; `git diff --check` passou.
- APK debug/RC: 12.911.113 bytes; SHA-256 `BCA96F85DE6A7996583DECADF3507D6A6769365CDC0A9E6DFC7F6F04CBB65E7A`.
- Publicação concluída: [Release 0.19.0-rc.1 no GitHub](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.19.0-rc.1), com [APK](https://github.com/bruncosta077-boop/Cobre-TV/releases/download/v0.19.0-rc.1/Cobre-TV-0.19.0-rc.1.apk). A instalação na TV permanece pendente até autorização explícita do usuário.
- Ainda pendem VU/espectro, ReplayGain, controle remoto Mobile/Desktop e oversampling sob uma implementação que melhore de fato a saída sem interferir na negociação do receiver.

# Registro de trabalho — Cobre TV

## 2026-11-28 — qualidade de áudio recebida do Desktop 0.8.4-rc.1

- Passei a ler campos opcionais de formato, codec, bitrate, taxa de amostragem, profundidade, lossless/Hi-Res e texto de qualidade no catálogo do Desktop.
- O player apresenta um rótulo técnico discreto para a faixa atual. Quando o Desktop fornece o codec, M4A pode distinguir ALAC de AAC; com Desktop antigo ou tags ausentes, a faixa toca sem mostrar qualidade inventada.
- Adicionei testes para saídas FLAC/Hi-Res, MP3 e catálogo antigo sem campos novos.
- A mudança depende também do Cobre Desktop 3.19.3 para dados completos. Os campos são aditivos, então bibliotecas/conexões existentes continuam compatíveis.
- 16 testes unitários, lint, `assembleDebug` e CI (run [46182173781](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/46182173781)) passaram. APK publicado no [GitHub Release 0.8.4-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.8.4-rc.1), 12.542.191 bytes; SHA-256 `197EDF709B4B5D7C89F49F0B085592EF4C82CCF18C6B3E645979098CEA19559F`. Falta a instalação física porque a TV está desligada.

## 2026-11-28 — player de TV, letras e perfil da banda 0.8.3-rc.1

- A TV está conectada por ADB; a instalação da versão 0.8.3 e a conferência final de cada tela serão concluídas após o build final.
- Reduzi mais a grade (oito colunas em 1080p) e corrigi o salto do foco D-pad com base na largura/colunas disponíveis.
- Criei tela própria “Tocando agora”, com capa dimensionada para a TV ou vinil rotativo enquanto toca, progresso buscável, tempo e anterior/pausar/próxima. O mini player abre esta tela.
- Adicionei um Modo cinema de tela inteira com fundo discreto baseado na capa, letras sincronizadas e controles de reprodução acessíveis por D-pad.
- A letra é buscada no LRCLIB por artista/faixa/álbum e duração; letras sincronizadas acompanham a posição. Busca é opcional, com timeout e cache temporário; nenhuma mídia é enviada. Letra sem marcação de tempo é exibida sem sincronização inventada.
- Adicionei perfil explícito “Ver perfil da banda”, com resumo Wikipedia, álbuns locais e faixas do Desktop. O botão Voltar retorna à tela anterior.
- Dividi Configurações em grupos de navegação (Experiência, Conexão e Aplicativo) e páginas para Aparência, Reprodução (aleatório/repetição), Letras, Conta, Computador, Acesso remoto e Sobre/atualizações. Letras podem ser desligadas; adicionada versão/notas e link para releases.
- EQ paramétrico, ReplayGain, VU/espectro e formato/sample rate ainda não são exibidos: a TV não recebe amostras de áudio/metadados técnicos da API atual do Desktop. Mantive-os como trabalho futuro real em vez de colocar informação falsa.
- Testes unitários, lint e montagem do APK passaram localmente após as últimas alterações. O APK foi gerado; a TV foi desligada durante este trabalho, então a conferência física por D-pad/instalação foi adiada até ela voltar a ficar ligada.
- Código e changelog publicados no repositório (`a73c60e`). O APK 0.8.3-rc.1 também foi anexado ao [GitHub Release](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.8.3-rc.1). A instalação na TV continua pendente porque ela está desligada; o pacote pode ser instalado quando voltar a ficar disponível.

## 2026-11-28 — navegação da biblioteca e contexto de artista 0.8.2-rc.1

- Compactei a grade e deixei a faixa do player acessível antes da biblioteca, com foco do controle direcionado da primeira fileira para os controles.
- Selecionar um álbum abre detalhes em vez de começar a música; a tela mostra resumo do artista antes das faixas, permite tocar o álbum inteiro ou iniciar em uma faixa e oferece outros álbuns do mesmo artista que já existem na biblioteca do Desktop.
- A apresentação consulta a API de resumo da Wikipedia sob demanda, tenta português e inglês, guarda resultados por sete dias e não impede o uso se a rede externa estiver indisponível. Não envia dados da biblioteca para a Wikipedia além do nome do artista consultado.
- O botão Voltar do controle retorna dos detalhes à biblioteca.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram localmente com JDK 17 e Android SDK. O teste do parser usa `org.json` real no JVM, em vez do stub Android que fazia o teste falhar.
- A primeira execução no GitHub Actions revelou os imports/componentes inválidos e uma falha de teste; foram corrigidos. A validação CI do commit final segue pendente.
- VU, espectro, letras, vinil animado, equalizador paramétrico e ReplayGain continuam fora deste pacote; não foram simulados como recursos funcionais.

## 2026-11-28 — QR, Tailscale direto e identidade Cobre 0.8.1-rc.1

- Gerei QR temporário com origem do Server e código de usuário de uso único; senha, refresh token e grant do Desktop não entram no QR. O código de reserva pode ser digitado na Conta Cobre do Desktop.
- O fluxo existente do Cobre Mobile agora reconhece o QR da TV, confirma que usa o mesmo Server e autoriza o código pela conta já autenticada. A TV conclui o pareamento e então pode pedir acesso à biblioteca ao Desktop.
- Centralizei o acesso remoto: um IP Tailscale/MagicDNS deriva `:8080` para o Server e `:8787` para o Desktop; descoberta local permanece disponível. Não há relay de mídia.
- A paleta acompanha a escolha escura/clara, salva na TV; a cor de destaque vem da capa em reprodução e volta ao cobre da marca quando o player está parado.
- O Server usa a porta padrão 8080 e o Desktop 8787 quando o usuário fornece só o host, eliminando erro de tentativa na porta 80. Nomes/portas customizados continuam preservados.
- Quando a validação do grant falha com HTTP 503, a TV diferencia Server inalcançável de permissão revogada/fora do escopo e orienta a recuperação.
- Testes unitários, lint e build passaram. Instalei este APK na Mi TV; a sessão aprovada foi restaurada, 463 álbuns/4.610 faixas apareceram e o player indicou reprodução direta do Desktop. Na rede local o Server respondeu 200 e o Desktop respondeu na 8787; o teste do IP Tailscale expirou. O pareamento inicial por QR e aprovação ainda não foram repetidos do zero.

## 2026-11-28 — corrigir tema visual e densidade do painel 0.8.1-rc.1

- Confirmei na TV física que o diálogo de conexões estava claro e ocupava quase toda a altura; isso ocorreu porque o diálogo Material 3 para celular não recebia o tema escuro, e a paleta Android TV mantinha tons roxos padrão.
- Compartilhei a paleta escura cobre com os dois sistemas de componentes, ajustei superfícies/foco dos botões e reduzi a altura máxima do conteúdo rolável.
- Pendente: compilar, instalar e conferir o resultado visual/foco pela navegação D-pad.

## 2026-11-28 — player Android em segundo plano 0.8.0-rc.1

- Passei o ExoPlayer para `CobrePlaybackService`, hospedado por `MediaSessionService`, e conectei a tela usando `MediaController`.
- O serviço mantém a fila e o stream enquanto a tela sai do primeiro plano, publica metadados para controles de mídia, pede foco de áudio, reage a desconexão de saída e renova a autorização enquanto toca.
- Adicionei as permissões e o tipo de serviço Android de reprodução de mídia exigidos para foreground playback.
- Validação pendente: build, lint, testes e instalação/teste físico de reprodução em segundo plano na TV autorizada por ADB.

## 2026-11-28 — conexões centralizadas e Tailscale 0.7.0-rc.1

- Unifiquei a configuração do Cobre Server, sessão Cobre ID, Desktop encontrado na rede, endereço manual e autorização em uma tela “Conexões”.
- HTTP agora aceita endereços IPv4 privados, endereços Tailscale `100.64.0.0/10` e MagicDNS `*.ts.net`; HTTP público continua recusado e HTTPS mantém a validação de certificado do Android.
- A tela explica a instalação/conexão do Tailscale nos dois aparelhos e que a mídia segue diretamente do Desktop para a TV, sem relay.
- Adicionei testes unitários para a validação de endereços e atualizei o CI para executar testes, lint e build.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram localmente; 3 testes unitários passaram. Permanecem avisos informativos de target/dependências/banner no lint.
- APK debug gerado: 10.951.794 bytes, SHA-256 `B7A9B30D9D962CA4E36F647B677A7D0431B6C849CCE756BBD03EF4C8B46FB429`.
- O teste físico de rede e biblioteca local foi realizado em Android TV. Ainda falta validar primeiro pareamento por QR, reprodução iniciada após aprovação nova e acesso por Tailscale. A versão RC não é release assinada.

## 2026-11-22 — serialização da renovação Cobre ID 0.6.0

- Presença e renovação periódica do grant podem acordar perto da expiração do token Cobre ID; ambas passam a usar trava compartilhada do processo ao rotacionar a sessão.
- A trava envolve leitura do refresh token atual, chamada autenticada e salvamento do próximo token, para impedir replay acidental no Server.
- Build debug e lint local passaram em 22/11/2026; GitHub Actions passou no [workflow 45052591367](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/45052591367). Validação física e uma chave estável para distribuição continuam pendentes.

## 2026-11-21 — heartbeat e telemetria do stream 0.5.0

- A TV agora envia presença Cobre ID a cada 20 segundos enquanto o app está aberto; refresh da sessão ocorre antes de o token de acesso expirar.
- `TvStreamMetrics` acompanha somente `/v1/tracks/{id}/stream`, mede latência ao primeiro byte e vazão agregada, descarta medidas após dois minutos e não registra metadados pessoais.
- Métricas seguem no corpo autenticado de `/v1/presence`; o áudio permanece direto do Desktop para a TV.
- Build debug e lint passaram localmente após habilitar `BuildConfig`; teste físico em TV/Google TV ainda é necessário para confirmar presença, stream e estados de rede reais.
- O GitHub Actions compilou e guardou um APK debug temporário no [run 44949012682](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44949012682).

## 2026-11-21 — descoberta local 0.4.0

- Adicionada busca mDNS pelo serviço `_cobre._tcp` enquanto a tela de conexão está aberta. A TV filtra protocolo/API, UUID do Desktop e IPv4 local antes de oferecer um computador.
- Um Desktop encontrado usa o fluxo já existente de pedido Cobre ID e aprovação local; nenhum segredo passa pelo anúncio. A seleção e o endereço manual continuam disponíveis como alternativa.
- Compilação `:app:assembleDebug` e análise `:app:lintDebug` passaram localmente; o lint aponta somente depreciações da API Android `NsdManager` usada para resolver o serviço.
- O workflow GitHub compilou o commit e guardou APK debug temporário no [run 44946435962](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44946435962).
- Continua necessário validar descoberta, conexão, aprovação e áudio em uma TV física e na rede real. CI gera somente APK de depuração e não existe assinatura de distribuição para TV.

## 2026-11-29 — redesign 0.9.0-rc.1

- Interface reescrita em `TvDesign.kt` (paleta, foco, ícones em Canvas, botões) e `TvScreens.kt` (barra lateral, álbuns, artistas, álbum, player, letras). `MainActivity.kt` mantém só estado, conexão e reprodução.
- Cache LRU de 24 MB para capas e decodificação reduzida (máx. ~700 px) em `DesktopLibraryRepository`.
- Posição de reprodução passou a ser lida apenas nos componentes do player (lambdas), evitando recompor a biblioteca a cada 500 ms.
- Escrito em ambiente sem Android SDK/Gradle: **não compilado nem testado em TV**. Validar pelo CI (`testDebugUnitTest`, `lintDebug`, `assembleDebug`) e em aparelho.

## 2026-11-21 — base de biblioteca e streaming direto 0.3.0

- Troquei o catálogo fictício por uma conexão real: a TV lista Desktops autenticados na conta, solicita escopos `library.read`, `playback.read`, `playback.control` e `stream`, aguarda a aprovação no Desktop e consulta a biblioteca autorizada.
- A grade agrupa faixas por artista/álbum e busca as capas do Desktop. Ao escolher um álbum, o Media3 ExoPlayer monta a fila e toca os streams diretamente do computador, com comandos de anterior, pausar/tocar e próxima.
- O token curto da concessão é guardado cifrado no Android Keystore, enviado no cabeçalho `Authorization` e renovado junto com a sessão Cobre ID. O Server continua fora do caminho dos bytes de áudio.
- HTTP local aceita somente IPv4 privado; redirecionamentos são recusados. Respostas do catálogo e capas têm limite de tamanho. Nenhuma URL contém token.
- Build local `:app:assembleDebug` e análise Android `:app:lintDebug` passaram. `:app:testDebugUnitTest` concluiu sem fontes (`NO-SOURCE`); ainda não há testes unitários escritos. O primeiro lint apontou um acesso de API indisponível no minSdk e chamadas Media3 sem marcação; os pontos foram corrigidos e o lint repetido passou.
- O workflow Windows/Linux do repositório passou para o commit inicial da mudança no [run 44942603614](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44942603614) e para as correções de compatibilidade no [run 44942938826](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44942938826), que publicou o APK debug como artefato temporário de CI.
- Continua sem validação em Android TV/Google TV físico. Também falta testar pareamento, autorização, imagem e stream entre instalações reais; não publicar como release estável com base apenas no build.

## 2026-11-20 — pareamento Cobre ID 0.2.0

- Adicionados endereço do Cobre Server, solicitação/exibição do código de pareamento, espera por aprovação no cliente autenticado e resgate único da sessão.
- Refresh token da TV é guardado cifrado com chave do Android Keystore; HTTP só é aceito para IPv4 privado e HTTPS usa a confiança TLS do Android.
- Build de APK debug passou no GitHub Actions [44743655894](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44743655894) após adicionar a dependência/imports de Material 3 para os diálogos.
- Ainda não houve teste em TV física nem troca real com Server/Mobile. A biblioteca é demonstrativa, não reproduz áudio, e não há assinatura de distribuição nem release publicada.

## 2026-11-19 — protótipo 0.1.0

- Fonte importada do pacote local `cobre-tv-starter.zip`.
- A primeira compilação na pasta correta encerrou por GC thrashing: `gradle.properties` tinha o prefixo inválido `-e`, então o Gradle ignorava o heap de 2 GB. Corrigida para heap de 2 GB e metaspace de 1 GB.
- Adicionado Gradle Wrapper 8.9 com SHA-256 oficial da distribuição fixado em `gradle-wrapper.properties`.
- Removida a permissão `INTERNET` do manifesto enquanto o protótipo não implementa acesso de rede.
- Build `:app:assembleDebug` passou tanto pelo Gradle local quanto pelo Wrapper 8.9: 35 tarefas. APK debug com 9.220.558 bytes; SHA-256 `c12c10a9bbf4a8fc36a82ba1a112d282540e1542f84bfe3122cb0bacd3efa5fc` após remover a permissão de rede não utilizada.
- Uma tentativa inicial foi executada na pasta externa ao projeto Gradle e descartada; todas as validações válidas ocorreram na pasta que contém `settings.gradle.kts`.
- Sem teste em emulador ou TV física. Código ainda usa dados de demonstração e não reproduz áudio.
- Logo e banner já estão dentro de `app/src/main/res`; @dilucas00 citado no crédito e nas notas.

## Pendências para tornar a TV utilizável

- Validar pareamento, descoberta local, autorização, capas, reprodução e reconexão Tailscale em Android TV/Google TV físico.
- Tratar mudança/perda de rede durante reprodução e permitir retomada do stream.
- Definir assinatura estável e distribuição para Android TV depois de confirmar atualização e reinstalação em dispositivo físico.
## 2026-11-29 — Cobre TV 0.12.0-rc.1 em desenvolvimento: biblioteca explorável

- Adicionei busca por título de álbum, artista, faixa ou gênero e ordenação por artista, ano ou título.
- A opção “Décadas” agrupa os álbuns por ano em fileiras de capas horizontais; itens sem ano aparecem no final.
- O índice de busca é montado quando a biblioteca muda; a filtragem/ordenação rodam em `Dispatchers.Default`, sem percorrer metadados na thread da interface a cada tecla.
- Testes unitários, lint e APK passaram localmente; sem instalação física na TV conforme pedido. Publicado em [0.12.0-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.12.0-rc.1), APK de 12.672.432 bytes, SHA-256 `5E9B691F72587E49C18D3CC08F85877705B3932218A3B35FCF628892DD24C711`.
## 2026-11-29 — Cobre TV 0.13.0-rc.1: modo ambiente e sugestão diária

- Criei modo ambiente configurável durante a reprodução; timeout de 2/5/10 min, capa com movimento lento e retorno ao app com qualquer tecla. Preferências persistem localmente.
- A faixa “Álbum do dia” escolhe deterministicamente um álbum da biblioteca no início de cada dia local e oferece ouvir o disco inteiro em ordem.
- Incluí teste para escolha estável e segura quando a biblioteca está vazia.
- Testes unitários, lint e build APK passaram; sem instalação na TV nesta etapa. Publicado em [0.13.0-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.13.0-rc.1), APK de 12.412.510 bytes e SHA-256 `850EC930CFDB80BF81B19F366D19EE30BC1865316E95947DBD7411BD66D29CCD`. A versão 0.12.0-rc.1 continua instalada para o usuário avaliar.
## 2026-11-29 — Cobre TV 0.15.0-rc.1: faixa atual compartilhada

- A TV publica metadados limitados da faixa e do estado de reprodução no Cobre ID; Mobile e Desktop os mostram enquanto o dispositivo está online.
- Validação: 28 testes unitários, lint e APK passaram. APK publicado e instalado na TV; ADB confirmou `versionCode 19` e `versionName 0.15.0-rc.1`. O app foi aberto e deixado pronto para conferência.
- O trabalho pausa aqui para o usuário avaliar a versão na TV. A próxima camada de controle remoto permanece anotada para depois dessa avaliação.

## 2026-11-29 — retorno do usuário sobre a versão 0.15.0-rc.1

- O usuário conferiu a instalação na TV: Artistas, Gêneros e Aleatório ainda têm fundos/placas visuais grandes e poluem a navegação. Pede ícones menores/simples e ações mais curtas.
- As seções de Preferências para Reprodução e Letras estão vazias. Corrigir com controles reais e úteis ou retirar as opções vazias.
- Priorizar estes ajustes de organização e legibilidade na próxima atualização, sem ampliar a tela com controles decorativos.

## 0.21.0-rc.1 — biblioteca e navegação mais leves

- A indicação do dia sai da biblioteca principal e fica em Descobrir, junto de uma seleção diária de álbuns.
- Busca e Opções formam o topo da biblioteca. Ordenação e gêneros agora têm listas para escolha direta, com aleatório e atualização sob demanda.
- Na primeira coluna, esquerda chega à lateral. Na primeira linha, cima chega à busca. Voltar sai da grade para a lateral antes de encerrar.
- Barra lateral e capas menores, foco mais discreto e player compacto com os controles essenciais. Aleatório e repetição continuam no player completo.
- O leitor de tela identifica cada capa pelo álbum e pelo artista.
- As notas dentro do aplicativo foram atualizadas. Navegação conferida em emulador com biblioteca de demonstração. A reprodução permanece na rota existente.

## 0.22.0-rc.1 — cores e controles da biblioteca

- Degradê discreto de cobre escuro como fundo padrão. Aparência oferece cobre, capa do álbum, azul, oliva e liso para biblioteca, player e ambiente.
- Destaque pela capa em todo o app ou apenas na linha ativa da letra. Cobre, azul e oliva também podem ser fixados. O destaque recebe ajuste de contraste nos temas claro e escuro.
- Filtros e ordenação usam ícone. O rótulo aparece após manter foco ou mouse no botão.
- Busca fina, alinhada aos ícones, com campo de uma linha e texto legível.
- Preferências de cor persistem e entram no backup. Backups anteriores continuam aceitos.
- Visual e controles conferidos em emulador com dados de demonstração.

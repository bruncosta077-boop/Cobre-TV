## 0.48.0-rc.1 — Letras e rede mais confiáveis

- A busca escolhe resultados por título, artista, álbum e duração, com limite mínimo de correspondência e consulta ampla como alternativa.
- Falhas temporárias e HTTP 429 não são armazenados como “sem letra”; a resposta e o tempo total da consulta têm limites.
- Faixas instrumentais são identificadas sem ocupar a tela com um estado de erro. Linhas LRC com múltiplos tempos e segundos inválidos são tratadas corretamente.
- O APK desta prévia é assinado pelo CI com uma chave de depuração e pode não atualizar por cima da versão já instalada. Não desinstale o app para preservar os dados.

## 0.47.0-rc.1 — Controle remoto, Wi-Fi e HDMI

- As setas levam do menu lateral à grade, da busca e dos filtros aos álbuns e do player à barra de tempo e às opções. Ao fechar a busca ou os filtros, o foco volta para o botão que abriu o painel.
- No carrossel, pressionar OK durante a rolagem abre o disco selecionado pelo controle. Voltar recupera o disco e o foco.
- Conexões mostra Wi-Fi, cabo, VPN ou ausência de rede conforme o Android. A volta da rede acorda a retomada do player e aciona uma nova consulta das bibliotecas vinculadas.
- O diagnóstico distingue HDMI, ARC e eARC quando o Android os lista. O bip informa a saída usada pelo teste, e os detalhes mostram as taxas e os canais que a saída anuncia.

## 0.46.0-rc.1 — Conexão e compatibilidade

- O QR da TV continua aguardando a aprovação quando a conexão com o Server oscila durante a espera.
- Conexões identifica se a biblioteca do computador respondeu pela rede local ou por Tailscale. A transferência de fila da biblioteca do Desktop continua compatível com aparelhos anteriores.

## 0.45.1-rc.1 — Ordem de lançamento e player

- **Artista A–Z · lançamento** agrupa os artistas em ordem alfabética e mostra os discos de cada artista do mais antigo ao mais recente na grade e no carrossel.
- **Ano de lançamento** percorre toda a biblioteca do ano mais antigo ao mais recente. O ano do álbum considera as outras faixas quando a primeira faixa não tem uma data válida.
- Os atalhos do topo agora ficam no botão **Opções do player**. A fila, letras e Cinema, visual, diagnóstico, banda e timer aparecem ao abrir o menu. Use **Voltar** para recolhê-lo.

## 0.45.0-rc.1 — Capas e abertura de álbuns

- O cache de capas passa a usar até 2 GB em disco conforme o espaço livre, com reserva de 512 MB. O limite total para os catálogos do Desktop sobe para 160 MB.
- Ao voltar de um álbum, a biblioteca reaproveita a busca e a ordenação já calculadas. A miniatura em memória aparece enquanto a capa maior carrega.
- No visual **Discos**, o vinil desliza para fora da capa ao abrir o álbum. A tela já aceita comandos durante a animação e respeita a duração de animações do sistema.
- Em **Configurações → Reprodução → Modo ambiente**, **Manter tela ligada** mantém o Cobre visível e suspende os modos ambiente do app e do Android TV enquanto a janela estiver em primeiro plano. A opção começa desligada.

## 0.44.0-rc.1 — Conexões e diagnóstico de áudio

- **Configurações → Conexões** reúne o QR da Conta Cobre, o estado das bibliotecas, a descoberta de computadores e o Cobre Connect. Endereços manuais e Tailscale ficam em **Opções avançadas**.
- O player guarda a posição e mantém a fila durante interrupções. Quando a TV perde a rede, aguarda a volta da conexão. Se houver uma cópia equivalente autorizada, a troca de fonte preserva a posição e as demais faixas da fila.
- Quando a recuperação automática acaba, use **Tentar novamente** no player. Se o Desktop ainda estiver aguardando aprovação, a conexão anterior permanece ativa.
- O checador indica problemas de transmissão, autorização, decodificação ou saída quando detectados. Abra **Ver detalhes** para consultar o caminho do sinal ou use **Testar bip** para verificar a saída.

## 0.43.0-rc.1 — Discos, encarte e Last.fm

- Abra **Lados A/B** no álbum e escolha onde começa o lado B. O player usa o visual de vinil, pausa na virada e mantém a divisão ao retomar a fila.
- O **Encarte** permite escolher a edição e ver a contracapa, os músicos e os créditos de produção disponíveis no MusicBrainz e no Cover Art Archive.
- A grade e o carrossel usam menos memória ao carregar capas. Os índices de faixas e artistas são preparados em segundo plano.
- O player informa qual fonte está reconectando e tenta restabelecer a saída de áudio quando o Android reporta falha ao iniciá-la.
- Com o Cobre Server 1.17.0, configure as credenciais do Last.fm pelo painel, autorize a conta pelo QR da TV e consulte o último envio e as faixas pendentes. O Last.fm também recebe a faixa que está tocando.

## 0.42.0-rc.1 — Biblioteca contínua e Cinema

- A TV lembra o celular selecionado e carrega o catálogo e as capas salvas enquanto consulta a rede. A fila pode voltar pausada no mesmo ponto com faixas das duas fontes.
- Cobre Connect transfere a fila da biblioteca compartilhada entre Mobile e TV. O celular controla a TV, e o anfitrião pode abrir um Jam com músicas do celular.
- O modo Cinema põe a letra em tela cheia com a cor da capa. Quando falta letra, a capa ou o vinil ganha destaque.
- Em **Configurações → Áudio**, ative o ReplayGain por faixa ou álbum e os medidores opcionais de VU e espectro para áudio PCM.
- Em **Configurações → Replay e Last.fm**, ative um histórico da Conta Cobre para reunir TV, Mobile e Desktop. Para registrar audições da TV no Last.fm, configure o serviço no Server e vincule a conta pelo QR.
- As integrações novas exigem Cobre Server 1.16.0. Para transferência da biblioteca do celular e controle da TV pelo celular, use Cobre Mobile 0.80.0.

## 0.41.0-rc.1 — Navegação e biblioteca da TV

- A fila abre na faixa atual e mostra o que vem a seguir na ordem real da reprodução. Use as opções da faixa para mover ou remover.
- O player lembra se você deixou a letra visível e se escolheu capa ou vinil. A barra mostra o controle de letra quando a faixa tem letra.
- Atualizar a biblioteca consulta as duas fontes conectadas. A grade aproveita as cópias já carregadas, e o computador volta a ser consultado após uma falha de conexão.
- As preferências abrem com foco na categoria selecionada. Cada categoria começa no topo e os rótulos do menu ficaram maiores para leitura à distância.

## 0.40.0-rc.1 — Biblioteca unificada

- Adicione o celular em **Configurações → Conexões** para ver as duas bibliotecas juntas. As playlists e o Cobre Jam do computador continuam disponíveis.
- Edições equivalentes aparecem juntas. Abra o menu **Fonte de reprodução** no álbum para escolher entre o computador e o celular.
- Durante uma falha de rede, a TV pode retomar da mesma posição pela outra cópia autorizada do álbum.

## 0.39.0-rc.1 — Biblioteca do celular

- Em **Configurações → Conexões**, escolha a biblioteca do computador ou um celular que compartilhou uma pasta com esta TV na mesma conta Cobre ID.
- Álbuns, capas e faixas do celular abrem na biblioteca da TV. O áudio é recebido diretamente pelo Wi-Fi, com avanço dentro da faixa.
- Se a rede cair durante a reprodução do celular, o player tenta retomar a faixa na posição salva.
- Requer Cobre Mobile 0.78.0 e Cobre Server 1.15.0 para o compartilhamento com a TV.

## 0.38.0-rc.1 — Restauração guiada

- Configurações → Backup mostra o que foi recuperado e oferece um atalho para entrar na Conta Cobre ou autorizar a TV, quando necessário.
- Backups antigos que não trazem favoritos preservam os favoritos atuais. Se a TV não oferecer um seletor de arquivos, o app informa a limitação.

## 0.37.0-rc.1 — Playlists inteligentes

- Em **Playlists**, abra as listas inteligentes calculadas pelo Cobre Desktop 3.37.0 e toque na mesma ordem do computador.
- Alterações na playlist aparecem durante a navegação, mesmo quando o restante do catálogo não mudou.

## 0.36.1-rc.1 — Capas no modo Discos

- Capas próximas são preparadas enquanto você navega. Falhas temporárias ganham novas tentativas, e pedidos repetidos aproveitam a mesma cópia.
- Cache de capas de até 1 GB em disco, com reserva de espaço livre e a mesma memória de imagens.

## 0.36.0-rc.1 — Cobre Jam

- Abra Cobre Jam no menu da TV e convide celulares pelo QR ou código. Escolha quando a fila começa a tocar, mova ou remova faixas com o controle e encerre a sessão pela TV.
- Requer Cobre Server 1.12.0 e Cobre Mobile 0.66.0. Usa a biblioteca já autorizada no Desktop.

## 0.35.0-rc.1 — Biblioteca atualizada pela Conta Cobre

- A TV acompanha as datas, a numeração e as capas publicadas pelo Mobile e entregues pelo Desktop.
- A biblioteca é atualizada em segundo plano durante a sessão. O cache usa a versão de cada capa, e a reprodução segue no mesmo ponto.

## 0.34.0-rc.1 — Visuais dos álbuns

- Em **Configurações → Aparência → Visual dos álbuns**, escolha capas redondas, capas quadradas ou um carrossel de discos.
- Em **Discos**, use as setas para deslizar pelas capas e OK para abrir o álbum. Voltar recupera a seleção.
- O visual vale para Álbuns, Favoritos e Descobrir. A escolha é salva na TV e incluída no backup de preferências.
- O carrossel carrega miniaturas próximas da seleção e respeita a redução de movimento.

## 0.33.0-rc.1 — Fluidez e navegação

- A grade guarda filtros, ordenação, posição e foco quando você abre um álbum e volta com o controle.
- Busca, ordenação e agrupamento por décadas são preparados em segundo plano.
- O foco reage com um movimento curto. O vinil e o modo ambiente respeitam o ajuste de animações do Android.

## 0.32.0-rc.1 — Conexão e reprodução

- Recupera a reprodução do Desktop após falhas temporárias com novas tentativas na mesma faixa e posição.
- Distingue problemas de conexão, autorização e arquivo, e informa a causa ao Cobre Connect.
- Confirma novamente comandos recebidos pelo Connect sem executar a mesma ação duas vezes.

## 0.31.0-rc.1 — Coleção Cobre ID

- Na navegação lateral, **Coleção Cobre ID** reúne favoritos de álbuns e faixas, ouvidos recentes e a opção **Continuar ouvindo**.
- As playlists da conta podem ser criadas, editadas e reordenadas com o controle. As alterações aguardam em fila se a TV estiver offline.
- O recurso exige uma biblioteca autorizada do Desktop 3.32.0 e Cobre Server 1.9.0.

## 0.30.0-rc.1 — atualização incremental da biblioteca

- Ao atualizar a biblioteca, a TV aplica as mudanças nas faixas e playlists já carregadas de um Desktop 3.31.0 ou superior.
- Quando só as playlists mudam, a grade de álbuns é reaproveitada. Se a resposta incremental não puder ser aplicada, a TV solicita o catálogo completo.

## 0.29.0-rc.1 — atualização mais leve da biblioteca

- Ao atualizar a biblioteca ou as playlists, a TV reaproveita a lista aberta se o Cobre Desktop 3.30.0 ou superior confirmar que continua atual.
- Catálogos sem alteração dispensam um novo download, agrupamento de álbuns e gravação em cache durante a sessão.

## 0.28.0-rc.1 — playlists do computador

- A biblioteca ganha **Playlists** na navegação lateral. Abra uma lista do Desktop, toque do início ou escolha a faixa de partida com o controle.
- As faixas mantêm a ordem definida no Desktop. A tela mostra quando alguma faixa está indisponível e tem um botão para atualizar as listas.
- As playlists usam a conexão autorizada existente e exigem Desktop 3.29.0 ou superior.

## 0.27.1-rc.1 — aviso de atualização

- Ao encontrar uma versão nova, a TV mostra um pop-up com **Ver atualização** e **Agora não**, acessíveis pelo controle.
- O aviso aparece uma vez por versão. As notas da versão instalada têm prioridade ao reabrir o app.

## 0.27.0-rc.1 — atualizador e recuperação

- Em **Preferências → Sobre e atualizações**, veja versões disponíveis, leia as notas e baixe o APK sem sair do Cobre.
- O app confere a integridade, a versão e a assinatura do APK. A confirmação acontece no instalador do Android.
- As notas da nova versão aparecem ao reabrir o app após a atualização. O backup restaura preferências sem trocar o endereço de uma sessão ou autorização ativa.

## 0.26.0-rc.1 — caminho do áudio

- O visor de áudio mostra a origem, a preparação para FLAC quando informada pelo Desktop, o formato do player e o formato efetivamente aberto no Android.
- A rota prevista pelo Android e as conexões disponíveis têm rótulos distintos. O teste de bip continua acessível no mesmo painel.
- A medição de rede considera o início do pedido e aparece separada do formato e da rota do áudio.

## 0.25.0-rc.1 — troca de aparelho pelo Cobre Connect

- Em Preferências → Conta → Cobre Connect, envie ou traga a fila e a posição da faixa entre aparelhos ligados à mesma biblioteca.
- A origem continua tocando enquanto a TV prepara a faixa. Se a preparação falha, a TV mantém a sessão anterior.
- O Connect tenta restabelecer a ligação após oscilações e requer o Server 1.8.0 para transferências.

## 0.24.0-rc.1 — biblioteca por edição e disco

- Coletâneas usam o artista do álbum. Discos múltiplos tocam na ordem correta e reedições em pastas diferentes aparecem separadas.
- As informações ficam disponíveis no catálogo em cache. Favoritos antigos são associados à edição quando existe uma correspondência única.
- A fila salva é retomada na biblioteca do mesmo Desktop e da mesma conta. Filas antigas sem identificação precisam ser iniciadas novamente uma vez.

## 0.23.0-rc.1 — controle da TV pelo Desktop

- A faixa que toca na TV aparece em **Conexões** no Cobre Desktop, com controles para pausar, retomar, avançar e voltar.
- O remoto usa a mesma Conta Cobre e a fila de reprodução da TV. Requer Desktop 3.24.0 e Server 1.7.0.

## 0.22.0-rc.1 — cores e controles da biblioteca

- Degradê discreto de cobre escuro como fundo padrão. Aparência oferece cobre, capa do álbum, azul, oliva e liso para biblioteca, player e ambiente.
- Destaque pela capa em todo o app ou apenas na linha ativa da letra. Cobre, azul e oliva também podem ser fixados. O destaque recebe ajuste de contraste nos temas claro e escuro.
- Filtros e ordenação usam ícone. O rótulo aparece após manter foco ou mouse no botão.
- Busca fina, alinhada aos ícones, com campo de uma linha e texto legível.
- Preferências de cor persistem e entram no backup. Backups anteriores continuam aceitos.
- Visual e controles conferidos em emulador com dados de demonstração.

## 0.21.0-rc.1 — biblioteca e navegação mais leves

- A indicação do dia sai da biblioteca principal e fica em Descobrir, junto de uma seleção diária de álbuns.
- Busca e Opções formam o topo da biblioteca. Ordenação e gêneros agora têm listas para escolha direta, com aleatório e atualização sob demanda.
- Na primeira coluna, esquerda chega à lateral. Na primeira linha, cima chega à busca. Voltar sai da grade para a lateral antes de encerrar.
- Barra lateral e capas menores, foco mais discreto e player compacto com os controles essenciais. Aleatório e repetição continuam no player completo.
- O leitor de tela identifica cada capa pelo álbum e pelo artista.
- As notas dentro do aplicativo foram atualizadas. Navegação conferida em emulador com biblioteca de demonstração. A reprodução permanece na rota existente.

## 0.20.0-rc.3 — reprodução compatível

- A TV aguarda a preparação inicial no Desktop por até dois minutos. Inclui os formatos e os controles da rc.2.

## 0.20.0-rc.2 — posição da faixa

- O Cobre Desktop 3.20.3 prepara ALAC, AIFF, WavPack, APE, WMA e outros formatos em FLAC para a TV.
- A barra aceita cliques para escolher o trecho e mantém os saltos de dez segundos pelo controle. MP3 sem índice podem ganhar um índice durante a leitura. Faixas sem suporte a avanço mantêm a posição.

## 0.20.0-rc.1 — continuidade, recuperação de erros e capas mais rápidas

- **Continuar de onde parou:** o serviço de reprodução guarda a fila (só ids de faixa), a posição, o aleatório e a repetição, mesmo com o app fechado, e ao abrir o app a TV recoloca tudo pausado. Nada é baixado até apertar tocar.
- **Sem “play mudo”:** se a permissão do Desktop expira com a música pausada, ou a rede oscila, o player renova a permissão e tenta de novo (2 s, 5 s, 10 s). Faixa com defeito é pulada; depois de várias falhas seguidas ele para e explica o motivo. Vale também para o player recriado ao aplicar o EQ.
- **Timer de sono** no player (15, 30, 45, 60 ou 90 min): o volume desce nos últimos 15 s e a música pausa. Roda no serviço, então continua valendo se você sair do app. O selo mostra o tempo restante.
- **Faixa atual correta após mexer na fila:** a TV identifica a faixa pelo `mediaId` do Media3. Antes, mover ou remover itens da fila, aplicar o EQ ou reabrir o app tocando podia mostrar capa, cor, qualidade e “Próxima” de outra faixa.
- **Capas:** uma imagem por álbum (antes: uma por faixa tocada), miniaturas de ~320 px na grade (≈4x menos memória, então cabem muito mais no cache), no máximo 4 downloads simultâneos e limpeza do cache em disco no máximo 1 vez por minuto. As capas aparecem do cache mesmo sem token.
- **Atualizar biblioteca** volta a funcionar quando a permissão está expirada (antes o botão ficava desligado).
- A presença na conta é enviada assim que a faixa ou o estado muda, não só a cada 20 s.
- Wi-Fi mantido ativo durante a reprodução (`WAKE_MODE_NETWORK`) e tempos limite de rede mais folgados.
- Testes unitários novos: índice de faixas, retomada, política de recuperação e timer de sono.
- **Pendente:** compilar e validar na TV. Este pacote foi escrito sem Android SDK e Gradle, então a primeira execução real é a do CI e da Mi TV.

## 0.19.0-rc.1 — identidade e processamento de áudio

- Na tela principal da biblioteca, a marca mostra o símbolo e “Cobre”. No player, na fila e nas outras telas a marca fica só com o símbolo. No modo ambiente, o símbolo foi reduzido e movido para o canto, com pouca opacidade; quando não há capa, o visual central usa um vinil discreto.
- Nova página **Configurações → Áudio** com um EQ paramétrico real de 16 ou 32 bandas. Cada banda permite ajustar frequência central, ganho (−9 a +9 dB) e largura Q pelo controle remoto.
- Adicionei crossfeed estéreo com opções desligado, leve e médio, voltado a fones. O EQ e o crossfeed ficam desligados por padrão; ao aplicar, o player reconfigura e retoma a fila no ponto atual.
- A tela de caminho do sinal passa a mostrar os processamentos ativos. Os efeitos personalizados atuam no PCM; passthrough/offload fica disponível com os efeitos desligados.
- Gapless é automático quando o arquivo contém metadados de atraso/preenchimento. O app não força oversampling nem sample rate: a saída efetiva é negociada pelo Android e pelo receiver.
- O backup de configurações agora inclui EQ e crossfeed; backups antigos continuam importáveis.

## 0.18.0-rc.1 — Identidade, tipografia e biblioteca em cache

- Em Aparência agora dá para escolher fonte do sistema, serifada ou monoespaçada; tamanho 100%, 110% ou 120%; e cor automática, alto contraste ou cobre. O padrão é 110% para melhorar a leitura à distância. As escolhas são salvas e fazem parte do backup JSON.
- O ícone do Cobre aparece sozinho na navegação. No player, na fila e no modo ambiente, fica monocromático para combinar com as telas escuras; no restante do app mantém a cor cobre.
- Aumentei o cache de capas de 24 para 48 MB em memória e de 96 para 512 MB em disco, com validade de 60 dias. Capas de até 4 MB podem ser recebidas e são reduzidas para até 700 px antes de aparecer na interface.
- Agora o catálogo de álbuns e faixas também é guardado no armazenamento privado da TV (até 96 MB no total, por conta e computador, por 60 dias). A biblioteca salva aparece primeiro enquanto o Desktop atualiza; assim, uma oscilação da rede não deixa a tela vazia. Esse cache guarda metadados permitidos, sem caminhos, áudio, tokens ou sessões.
- Mantive as preferências compactas, busca curta, degradê de álbum opcional, modo ambiente em movimento lento e backup de configurações. O backup continua sem credenciais.
- A tela Sobre informa o projeto e o colaborador, explica o código proprietário e oferece o aviso de licença e as licenças de terceiros.
- Cache de capas, catálogo, filtros e composição trabalham fora da thread visual; a grade segue com carregamento sob demanda e chaves estáveis. Isso reduz trabalho durante a navegação, mas não registrei medição formal de FPS com profiler.
- Cobre Connect ainda mostra a presença e a faixa atual da TV na conta; controle remoto do Mobile/Desktop e transferência da sessão continuam pendentes.
- Validação: 28 testes unitários, lint e montagem do APK passaram com JDK 17. Instalada na Mi TV por ADB e confirmada como `versionCode=22`, `versionName=0.18.0-rc.1`.
- APK debug/RC: 12.467.150 bytes; SHA-256 `26B23DC306A9E04C7D3B49AADFBADF00B0420D78426CE3F49A90CDA164E4CE04`. [Release 0.18.0-rc.1 no GitHub](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.18.0-rc.1).

## 0.15.0-rc.1 — estado de reprodução compartilhado

- A TV publica na presença da própria conta Cobre ID a faixa, artista, álbum e estado tocando/pausado; posição e duração são limitadas a valores válidos.
- Mobile e Desktop exibem a faixa da TV na lista de aparelhos da conta quando ela está online. O estado é removido da visualização quando a TV fica offline.
- O envio não inclui caminho do arquivo, token nem áudio. O Cobre Server armazena apenas os metadados permitidos e não retransmite música.
- Validação local: 28 testes unitários, lint e montagem do APK passaram. APK de distribuição: `app/build/outputs/apk/debug/app-debug.apk`.
- Publicação e instalação na TV foram solicitadas pelo usuário; a confirmação do pacote instalado será registrada após a instalação.

## 0.14.0-rc.1 — Cobre Replay local

- Adiciona uma página de resumo anual acessível pelo controle remoto: reproduções, tempo ouvido e rankings de artistas, álbuns e faixas.
- O histórico é registrado localmente na TV e só conta sessões com pelo menos 30 segundos ouvidos. Mantém no máximo 2.000 registros e não guarda áudio, caminhos de arquivos, tokens ou credenciais.
- A tela informa quando ainda não há dados e deixa claro que o resumo começa nesta versão; não inventa histórico anterior.
- Biblioteca: filtro rápido por gênero aplicado junto à busca e à ordenação já existente.
- Refinamento de TV: ícones da navegação e ações de busca/atualização menores, com botões um pouco mais compactos para reduzir ruído sem prejudicar o foco do controle.
- Validação local concluída: 28 testes unitários, lint e montagem do APK passaram. A TV permanece na 0.12.0-rc.1, conforme pedido, para conferência pelo usuário.
- APK debug/RC (12.835.464 bytes, SHA-256 `D6EB4AC18F573AFF59AE943A0D00BBF7FEB8EE308F7C40A1FAF0739A8319DF67`) publicado em [GitHub Releases](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.14.0-rc.1).

## 0.11.0-rc.1 — player, diagnóstico de áudio e cache de capas

- O player oculta automaticamente o painel quando a faixa não tem letra ou a busca está desativada.
- Quando há letra, um botão no topo permite mostrar/ocultar sem sair da tela.
- Ao ocultar as letras, a capa/vinil cresce e usa melhor a largura disponível.
- Favoritos de álbuns: marque/desmarque pela página do álbum; a seção Favoritos fica na navegação e permanece salva no aparelho.
- Checador de áudio acessível no player: reúne estado da faixa, codec/qualidade vindo do Desktop, saídas listadas pelo Android, volume do sistema e taxa/latência recente do stream.
- Bip de teste opcional na saída de mídia; pausa e retoma a música automaticamente. O diagnóstico diferencia reprodução, buffer e problemas prováveis de rede sem afirmar passthrough/rota ativa que o Android não expõe.
- Cache persistente de capas até 96 MB, com validade de 30 dias, além do cache em memória para reaberturas mais rápidas.
- O diagnóstico não afirma qualidade/passthrough HDMI que o Android não expõe; codec e resolução exibidos são os dados do arquivo recebido do Desktop.
- A reprodução continua usando o sink padrão de áudio; nenhuma alteração foi feita no caminho sonoro.
- Validação local: testes unitários, lint e APK passaram. [Baixar o APK 0.11.0-rc.1 no GitHub](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.11.0-rc.1).
## 0.10.0-rc.1 — fila visível e controlável na TV

- O player em tela cheia agora abre a fila completa pelo botão dedicado.
- Cada item mostra faixa, artista e álbum; o controle remoto permite tocar qualquer item, mover para cima/baixo e remover da fila.
- A ordem e a reprodução são atualizadas pelo Media3 em tempo real. O estado “Tocando” destaca a faixa atual.
- Mantido o caminho padrão de saída de áudio; esta versão não ativa o VU experimental que causou silêncio.
- Validação: testes unitários e lint passaram na alteração, compilação final passou; fila instalada na Mi TV e ação “Descer” verificada pelo D-pad. [Release 0.10.0-rc.1 e APK](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.10.0-rc.1).
# Histórico de versões — Cobre TV

## 0.9.0-rc.1 — novo visual, mais próximo do Cobre Desktop

- Nova interface minimalista para controle remoto: barra lateral (Álbuns, Artistas, Tocando agora, Configurações), capas circulares como no Desktop e barra de player fixa na parte de baixo.
- Foco do D-pad mais claro: anel claro e leve aumento no item selecionado. Ao voltar de um álbum ou artista, a grade mantém a rolagem e o foco no item aberto.
- Player em tela cheia: capa grande (ou vinil), título, “Próxima faixa / Faltam N faixas”, selo de qualidade e letra sincronizada sempre visível quando disponível. Com a barra de progresso em foco, ◀ ▶ voltam/avançam 10 s. Letras sem tempo rolam com ▲ ▼.
- Álbum mais direto: Tocar, Aleatório e Sobre a banda, com lista de faixas que destaca a que está tocando. Nova aba Artistas e botão Aleatório para a biblioteca (até 300 faixas sorteadas).
- Teclas de mídia do controle (tocar/pausar, próxima, anterior) funcionam com o app aberto.
- Ícones Cobre desenhados no próprio app, sem depender de fonte instalada na TV. Player em tela cheia reúne capa ou vinil giratório, informações da faixa, letras disponíveis e controles grandes para D-pad.
- Desempenho: capas passam a ter cache em memória e são reduzidas na decodificação; a tela deixou de ser recomposta inteira a cada 500 ms por causa do contador de tempo.
- A capa e a cor de destaque agora acompanham a faixa atual (importante para a fila aleatória).
- Testes unitários novos para agrupamento de artistas, sorteio, formatação de tempo e plural.
- Saída de áudio mantida no sink padrão do Android Media3. Um processador PCM experimental do VU foi removido após causar silêncio durante a reprodução; a TV voltou a avançar a faixa com o caminho padrão e o usuário confirmou retorno do som. O modo VU não está disponível nesta versão.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram. APK instalado na Mi TV; biblioteca, detalhes do álbum, player e navegação por controle conferidos. [Release 0.9.0-rc.1 e APK](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.9.0-rc.1).

## 0.8.4-rc.1 — qualidade da faixa vinda do Desktop

- O player mostra o formato/codec e a qualidade informados pelo Desktop (por exemplo, FLAC · 24 bit · 96 kHz, MP3 · 320 kbps ou ALAC (M4A)).
- O Desktop envia esses dados pela API autorizada da biblioteca; o Server continua sem transportar mídia. Caminhos locais do computador não são enviados.
- Se a TV estiver conectada a um Desktop antigo, a reprodução continua normalmente sem inventar informações técnicas.
- 16 testes unitários, lint, build Android e CI passaram. APK publicado no [GitHub Release 0.8.4-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.8.4-rc.1); instalação/conferência física depende da TV voltar a ficar ligada.

## 0.8.3-rc.1 — player em tela própria, letras e perfil de artista

- A grade mostra até oito capas por fileira em uma TV 1080p típica, com cards menores e foco do D-pad calculado conforme a quantidade real de colunas.
- O mini player abre uma tela de reprodução própria, sem a grade atrás. A capa agora tem limite de tamanho para manter faixa, progresso e controles visíveis; anterior, pausar e próxima ficam em uma posição consistente.
- Adiciona um Modo cinema de tela inteira, com arte de fundo discreta, letra sincronizada e controles grandes próprios para o controle remoto. O modo vinil gira enquanto a música toca.
- Letras LRCLIB podem ser ligadas/desligadas em Configurações; a busca é sob demanda, não bloqueante e usa apenas metadados da faixa, sem enviar áudio.
- Cada álbum tem uma ação explícita “Ver perfil da banda”. O perfil apresenta uma breve biografia da Wikipedia, outros álbuns locais e faixas da biblioteca do Desktop; Voltar do controle retorna à tela anterior.
- Configurações agora têm navegação lateral agrupada em Experiência, Conexão e Aplicativo. Reprodução (aleatório/repetição), Letras, Aparência, Conta, Computador, Acesso remoto e Sobre/atualizações ficam em seções próprias.
- A seção Sobre mostra versão e resumo desta versão, com acesso às páginas de releases. Android exige confirmação do usuário para instalar APK; a atualização no app ainda depende de uma assinatura estável e release assinada.
- Equalizador paramétrico, ReplayGain, visualizer/VU e metadados técnicos de codec não são simulados. A API atual do Desktop não entrega esses dados à TV; ficam como integração futura real.
- Validação local: testes unitários, lint e APK Android passaram. A instalação/conferência física fica pendente porque a TV foi desligada durante o trabalho.

## 0.8.2-rc.1 — navegação de TV mais leve e informações do artista

- Reduz a grade para mais capas menores, com títulos compactos e uma área principal menos carregada.
- O foco do controle sai da primeira fileira diretamente para o mini player; os controles de faixa ficam sempre no topo e deixam de ser alcançados só depois de rolar toda a biblioteca.
- Selecionar um álbum abre seus detalhes; tocar no botão do álbum inicia a fila inteira e selecionar uma faixa inicia a partir dela.
- A página do álbum mostra uma breve apresentação da banda/artista buscada sob demanda na Wikipedia, primeiro em português e depois em inglês. A falha externa não bloqueia a biblioteca, e o resultado fica em cache por até sete dias enquanto o app está em execução.
- A página também mostra outros álbuns locais do mesmo artista antes da lista de faixas; selecionar um deles troca os detalhes sem voltar à grade.
- Mantém conexões, aparência e opções na engrenagem de configurações.
- VU, espectro, letras, vinil animado e DSP ainda não fazem parte desta versão; precisam de uma implementação real e controle acessível pelo D-pad, sem poluir a reprodução.

## 0.8.1-rc.1 — identidade Cobre e pareamento por QR

- Corrige a diferença de tema entre componentes Android TV e diálogos Material 3; oferece tema escuro ou claro e mantém a escolha salva.
- A cor de destaque acompanha a capa do álbum em reprodução; sem música ativa, usa o cobre da marca.
- Alinha os painéis e diálogos à paleta escura/cobre do Desktop e inclui o ícone oficial do Cobre no cabeçalho.
- O pareamento Cobre ID mostra QR temporário e código de reserva; o Mobile lê o QR e autoriza a TV na mesma conta. O QR transporta apenas o código de uso único e expirável, nunca senha ou token de sessão.
- Endereços HTTP sem porta recebem automaticamente a porta correta: `8080` para o Server e `8787` para o Desktop. A conexão por Tailscale continua aceitando um único IP/nome e derivando os dois serviços; HTTP público segue bloqueado.
- A TV explica separadamente falhas de permissão e o caso em que o Desktop não alcança o Server. A descoberta local continua como caminho automático; não há relay de áudio fora da VPN.
- Reúne tema e conexão dentro das Configurações (engrenagem); a tela principal mantém biblioteca e reprodução sem ações de aparência espalhadas.
- APK instalado em uma Android TV real. Após reiniciar, restaurou a sessão aprovada e mostrou 463 álbuns/4.610 faixas, com estado de reprodução direto do Desktop. Na rede local, `/health` do Server respondeu 200; o teste de Tailscale expirou neste aparelho, então o acesso fora de casa segue pendente.
- Testes unitários, lint, build e execução real da biblioteca local passaram. O pareamento inicial por QR e a nova aprovação ainda não foram repetidos do zero nesta RC.

## 0.8.0-rc.1 — reprodução em segundo plano

- Move o ExoPlayer para um `MediaSessionService` Android. A reprodução pode continuar ao sair da tela e os controles de mídia do sistema/controladores compatíveis podem comandar anterior, pausa e próxima.
- Adiciona foco de áudio e pausa quando a saída de áudio é desconectada.
- O serviço renova a sessão Cobre ID e a concessão do Desktop enquanto uma faixa está tocando; os cabeçalhos de autorização permanecem fora das URLs.
- A tela se conecta ao player por um `MediaController` e continua usando o mesmo serviço para a fila do álbum e controles.
- Pendente validar no aparelho conectado se a reprodução continua ao sair do app e se os controles de mídia aparecem no sistema. Pacote continua sendo APK debug/RC.

## 0.7.0-rc.1 — conexões simples e acesso remoto por Tailscale

- Reúne Server, Cobre ID e Desktop em uma única tela “Conexões”, com instruções diretas, estado da conta, descoberta local e escolha do computador.
- Adiciona suporte a endereços Tailscale IPv4 (`100.64.0.0/10`) e MagicDNS (`*.ts.net`) nos campos de Server e Desktop. HTTP público continua bloqueado; HTTPS mantém a validação normal de certificado.
- Explica na própria TV que, fora da rede local, os dois aparelhos precisam estar no mesmo tailnet e que o áudio segue direto do Desktop para a TV.
- Adiciona testes locais para hosts permitidos, bloqueio de HTTP público e rejeição de URL com credenciais, caminho, query ou fragmento.
- CI agora executa testes unitários, lint e build antes de guardar o APK de depuração.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram localmente; são 3 testes unitários. O lint mantém avisos sobre target Android 34, versões mais novas de dependências e densidade do banner.
- Ainda requer validação em Android TV/Google TV real. O Tailscale precisa estar instalado e conectado nos dois aparelhos; não há relay de áudio nem APK de distribuição assinado.

## 0.6.0 — evitar conflito ao renovar sessão Cobre ID

- A renovação da sessão é serializada para impedir que a presença e a renovação programada da autorização Desktop reutilizem ao mesmo tempo o mesmo refresh token rotativo.
- Cada renovação lê a versão atual do token sob a trava e mantém intacta a detecção do Server a reuso real de tokens.
- Build debug e lint passaram localmente e no [GitHub Actions](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/45052591367). A TV continua protótipo; publicação estável depende de assinatura e validação física.

## 0.5.0 — presença e diagnóstico do áudio

- A TV envia presença Cobre ID a cada 20 segundos enquanto o app está aberto, para aparecer online no painel do Server.
- A TV mede latência inicial e taxa de bytes somente na rota de áudio autorizada do Desktop; envia métricas agregadas junto da presença, sem títulos, caminhos ou conteúdo.
- Renovação de sessão ocorre antes do vencimento do token usado para enviar presença. O envio não altera concessões ou aprovações existentes.
- As medições usam o mesmo contrato do Mobile e o Server pode marcar sua idade; dados antigos deixam de ser apresentados como velocidade atual.
- `:app:assembleDebug` e `:app:lintDebug` passaram localmente após habilitar a geração de `BuildConfig`. TV física continua necessária para confirmar heartbeat e áudio real.
- O workflow do GitHub compilou a versão e publicou um APK debug temporário no [run 44949012682](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44949012682).
- O pacote TV permanece APK de depuração até haver chave estável e validação em Android TV/Google TV.

## 0.4.0 — encontrar computadores na rede local

- A TV procura automaticamente o Cobre Desktop na rede local enquanto a tela de conexão está aberta; o endereço manual continua disponível na TV e QR/endereço manual seguem disponíveis no Mobile.
- A descoberta anuncia apenas identificador do Desktop e versões do protocolo, sem token ou credenciais. Encontrar um computador não concede acesso: o Cobre ID ainda solicita e exige aprovação no Desktop.
- Os bytes de áudio continuam indo diretamente do Desktop para a TV; o Cobre Server coordena conta, presença e autorização.
- `:app:assembleDebug` e `:app:lintDebug` passaram localmente. O lint reporta apenas avisos de APIs Android NSD antigas/depreciadas nesta implementação. Sem Android TV física, descoberta multicast e reprodução real entre aparelhos ainda não foram validadas.
- GitHub Actions também compilou o commit e guardou o APK debug como artefato temporário no [run 44946435962](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44946435962).
- Esta é uma compilação de desenvolvimento/debug, não uma release assinada para distribuição.

## 0.3.0 — biblioteca Desktop e reprodução direta (protótipo)

- Substitui álbuns de demonstração por catálogo real do Desktop, agrupado por artista/álbum e com capas autorizadas.
- A TV lista Desktops da conta Cobre ID, pede acesso por aparelho com escopos explícitos e aguarda aprovação no Desktop.
- Tokens curtos de acesso ao Desktop ficam cifrados no Android Keystore e são renovados durante a sessão.
- Reproduz a fila do álbum no Media3 ExoPlayer com controles anterior, pausar/tocar e próxima; as requisições carregam o token no cabeçalho e o áudio segue direto do Desktop à TV.
- O Cobre Server não retransmite áudio. HTTP continua restrito a endereço IPv4 privado; HTTPS usa validação normal de certificado do Android.
- `:app:assembleDebug` e `:app:lintDebug` passaram localmente. `:app:testDebugUnitTest` concluiu sem fontes de teste (`NO-SOURCE`); ainda falta teste em TV física e o APK é de depuração, não release assinada.
- O GitHub Actions compilou a versão após as correções no [run 44942938826](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44942938826) e guardou o APK debug como artefato temporário de CI.

## 0.2.0 — pareamento Cobre ID

- Adiciona configuração e teste do endereço base do Cobre Server.
- A TV solicita um código de uso único, mostra-o na tela e consulta o servidor até ser aprovada por outro cliente autenticado.
- Após aprovação, troca o código por uma sessão Cobre ID e guarda o refresh token cifrado com Android Keystore. A ação Sair encerra o dispositivo no servidor.
- HTTP é aceito somente para IPv4 privado; HTTPS pode usar host DNS com certificado válido. Senhas de conta não são pedidas nem armazenadas na TV.
- A biblioteca permanece com álbuns demonstrativos; não há acesso à biblioteca Desktop nem reprodução real nesta versão.
- Compilação APK debug passou no GitHub Actions, execução `44743655894` (commit `bfceba4`). Isso comprova o build, não a comunicação com um Server real.
- O pareamento ainda precisa ser testado em TV física com o Server e o Mobile reais; não há release assinada para distribuição.

## 0.1.0 — protótipo inicial

- Base Android TV/Google TV em Kotlin, Jetpack Compose for TV e Media3.
- Manifesto Leanback, navegação D-pad, grade visual de álbuns de exemplo e barra inferior de reprodução.
- Logo, ícone e banner do Cobre integrados ao pacote Android.
- Corrigida a configuração de memória do Gradle, que estava escrita com o prefixo inválido `-e` e fazia o processo encerrar por thrashing do garbage collector.
- Incluído Gradle Wrapper 8.9 para builds reproduzíveis.
- Removida a permissão de Internet não utilizada nesta base sem recursos de rede.
- `:app:assembleDebug` compilado localmente com sucesso; APK de debug não testado em aparelho e não representa uma release funcional.
- Contribuições: [@dilucas00](https://github.com/dilucas00).

### Build do repositório (2026-11-20)

- Corrigida a permissão executável do `gradlew` para o GitHub Actions em Linux. A compilação automatizada do APK debug passou no workflow [44684235826](https://github.com/bruncosta077-boop/Cobre-TV/actions/runs/44684235826). Isso valida a compilação, não adiciona recursos ao app.

### Limites conhecidos

Esta versão ainda usa `FakeMusicSource`, não adiciona mídia ao ExoPlayer e não implementa Cobre ID, streaming, biblioteca real, fila nem reprodução funcional.
## 0.12.0-rc.1 — busca e exploração da biblioteca na TV

- A busca unificada filtra a biblioteca por álbum, artista, faixa ou gênero; os resultados levam à página do álbum e às faixas correspondentes.
- A ordenação alterna entre artista, ano, título A–Z e grupos por década, mantendo a navegação pelo controle remoto.
- A visualização por décadas agrupa capas em fileiras horizontais e coloca itens sem ano no fim.
- A filtragem e a ordenação rodam fora da thread da interface, para manter a navegação responsiva mesmo com bibliotecas grandes.
- `:app:testDebugUnitTest`, `:app:lintDebug` e `:app:assembleDebug` passaram localmente. [APK 0.12.0-rc.1 no GitHub](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.12.0-rc.1).
## 0.13.0-rc.1 — modo ambiente e álbum do dia

- Modo ambiente opcional durante a reprodução, ativado após 2, 5 ou 10 minutos sem usar o controle; a capa se move lentamente e qualquer botão retorna ao app.
- A biblioteca sugere um álbum do dia estável até a meia-noite local, com ação “Disco inteiro · sem pular”; a escolha permanece dentro da biblioteca local do Desktop.
- Preferência do modo ambiente e tempo de espera são guardados no aparelho.
- Testes unitários, lint e APK passaram localmente. [APK 0.13.0-rc.1 no GitHub](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.13.0-rc.1).

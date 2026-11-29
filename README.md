# Cobre TV

O código do Cobre é proprietário e está disponível publicamente para inspeção. Consulte o [aviso de licença](LICENSE); componentes de terceiros mantêm suas próprias licenças.

![Banner do Cobre TV](app/src/main/res/drawable/banner.png)

Aplicativo em **protótipo — versão 0.15.0-rc.1** para Android TV e Google TV. A TV entra no Cobre ID por QR temporário lido no Mobile (com código manual alternativo), encontra computadores na rede local ou conecta usando um único endereço Tailscale, pede autorização por aparelho e carrega a biblioteca real. Não é preciso digitar portas: o app completa `8080` para o Server e `8787` para o Desktop quando o endereço é informado sem porta. Com aprovação no Desktop, reproduz áudio diretamente pela rede local ou Tailscale, mantém o player em serviço de mídia Android e informa presença, métricas agregadas e a faixa atual ao Cobre Server. A biblioteca tem cache persistente, Favoritos locais, busca por álbum/artista/faixa/gênero, ordenação, navegação por décadas e sugestão diária de álbum. O Cobre Replay resume reproduções registradas localmente nesta TV. Durante a reprodução, o modo ambiente opcional movimenta devagar a capa após um período sem interação. O player em tela cheia inclui capa ou vinil, letras opcionais e checador de áudio compacto.

**[Baixar Cobre TV 0.15.0-rc.1 (APK)](https://github.com/bruncosta077-boop/Cobre-TV/releases/download/v0.15.0-rc.1/Cobre-TV-0.15.0-rc.1.apk)** · [Notas da versão](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.15.0-rc.1)

## O que existe hoje

- Manifesto para Android TV, navegação por controle remoto e banner de início.
- Interface para controle remoto com grade da biblioteca real, capas/metadados carregados do Desktop e barra de reprodução.
- Media3 ExoPlayer reproduz as faixas do álbum selecionado. A fila dedicada permite tocar, mover e remover faixas com o controle remoto.
- `MediaSessionService` mantém a reprodução em segundo plano e oferece metadados/controles compatíveis com o sistema e controles de mídia.
- Ícone e banner Cobre incluídos nos recursos do Android.
- Tela única de Conexões para configurar Server, conta Cobre ID, Desktop local/remoto e autorização.
- Grade compacta de álbuns: escolher um cartão abre a página do álbum, sem iniciar música automaticamente; o player e a navegação podem ser alcançados com o controle.
- Busca sob demanda de apresentação de artista pela API de resumo da Wikipedia, com fallback PT/EN e falha não bloqueante.
- Perfil dedicado da banda com biografia, outros álbuns locais e faixas; tela de reprodução com busca de letras LRCLIB, modo vinil animado e controles acessíveis.
- Configuração do Server, Desktop e tema fica na engrenagem; a tela principal mantém só biblioteca e reprodução. Endereços digitados sem porta recebem automaticamente a porta do serviço.
- Configuração do Server e Desktop por HTTPS, IP privado na rede local ou Tailscale IPv4/MagicDNS; HTTP para endereços públicos é bloqueado.
- Pareamento Cobre ID: solicita código curto à API, apresenta-o na TV, aguarda aprovação autenticada em outro Cobre e resgata uma única sessão.
- Lista os Desktops registrados na conta, permite informar o endereço local e solicita escopos de biblioteca, streaming e controle. O Desktop precisa aprovar a TV.
- Tokens de sessão e concessão ficam cifrados com uma chave vinculada ao Android Keystore; as concessões curtas são renovadas durante o uso.
- O áudio é entregue pelo Desktop diretamente à TV usando autorização no cabeçalho e suporte do host a HTTP Range. O Cobre Server só coordena conta, presença e consentimento.
- Enquanto o app está aberto, presença é enviada periodicamente ao Cobre Server. A TV reporta latência inicial e taxa recebida somente para streams do Desktop, sem enviar nomes ou conteúdo das faixas.
- HTTP é limitado a IPv4 privado ou endereço Tailscale; HTTPS depende de certificado aceito pelo Android.

## Estado desta versão

- A versão 0.14.0-rc.1 adiciona Cobre Replay local e filtro de gênero; testes, lint e APK passaram. [Baixar APK 0.14.0-rc.1](https://github.com/bruncosta077-boop/Cobre-TV/releases/download/v0.14.0-rc.1/Cobre-TV-0.14.0-rc.1.apk). A Mi TV do usuário continua na 0.12.0-rc.1 para ele conferir.
- A versão 0.10.0-rc.1 da fila foi instalada na Mi TV e a ação de mover faixa foi conferida pelo D-pad. A versão 0.11.0-rc.1 adiciona controle de letras ao player.
- A saída usa o caminho padrão do Media3/Android. O VU foi retirado desta versão porque sua análise PCM interferia no áudio; equalizador paramétrico e ReplayGain também seguem pendentes de integração DSP real.
- O layout novo inclui cache de capas em memória e decodificação reduzida, player fixo, telas de artistas/álbuns e player em tela cheia com capa ou vinil, letras quando disponíveis e dados de qualidade recebidos do Desktop.
- O acesso por Tailscale depende do cliente VPN conectado na TV e no Desktop. Pareamento QR, biblioteca e reprodução já foram validados em versões anteriores; ainda falta validar remotamente nesta versão e continuar testes de retomada após troca de rede.
- O APK do GitHub é um pacote de depuração/RC, não uma distribuição final assinada. A atualização dentro do app ainda depende de uma assinatura persistente e release assinada.
## Compilar

Requer JDK 17 e Android SDK com plataforma 34. No Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

O APK de depuração aparece em `app/build/outputs/apk/debug/app-debug.apk`. Esse APK não é uma release assinada para distribuição. A conexão remota requer Tailscale instalado e conectado na TV e no computador; ainda não existe relay fora dessa VPN.

## Versões e créditos

Consulte [`CHANGELOG.md`](CHANGELOG.md) para as notas da versão e [`docs/REGISTRO-DE-TRABALHO.md`](docs/REGISTRO-DE-TRABALHO.md) para validações e pendências. Projeto de Bruno C S Moraes, com contribuições de [@dilucas00](https://github.com/dilucas00).

# Cobre TV

O código do Cobre é proprietário e está disponível publicamente para inspeção. Consulte o [aviso de licença](LICENSE); componentes de terceiros mantêm suas próprias licenças.

![Banner do Cobre TV](app/src/main/res/drawable/banner.png)

Aplicativo em **protótipo — versão 0.8.4-rc.1** para Android TV e Google TV. A TV entra no Cobre ID por QR temporário lido no Mobile (com código manual alternativo), encontra computadores na rede local ou conecta usando um único endereço Tailscale, pede autorização por aparelho e carrega a biblioteca real. Não é preciso digitar portas: o app completa `8080` para o Server e `8787` para o Desktop quando o endereço é informado sem porta. Com aprovação no Desktop, reproduz áudio diretamente pela rede local ou Tailscale, mantém o player em serviço de mídia Android e informa presença e métricas agregadas ao Cobre Server. A biblioteca usa capas compactas; selecionar álbum abre um perfil da banda e sua lista de faixas. O player dedicado limita o tamanho da capa e mantém os controles acessíveis; inclui modo cinema para TV, modo vinil e letras LRCLIB sincronizadas quando disponíveis. Configurações ficam separadas por grupo e categoria na engrenagem, incluindo reprodução e letras.

**[Baixar Cobre TV 0.8.4-rc.1 (APK)](https://github.com/bruncosta077-boop/Cobre-TV/releases/download/v0.8.4-rc.1/Cobre-TV-0.8.4-rc.1.apk)** · [Notas da versão](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.8.4-rc.1)

## O que existe hoje

- Manifesto para Android TV, navegação por controle remoto e banner de início.
- Interface para controle remoto com grade da biblioteca real, capas/metadados carregados do Desktop e barra de reprodução.
- Media3 ExoPlayer reproduz as faixas do álbum selecionado, com fila do álbum e controles anterior, pausar/tocar e próxima.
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

## O que falta para ser utilizável

- Validar descoberta local, pareamento, autorização, capas, reprodução, troca de faixa, renovação de tokens e acesso Tailscale em Android TV/Google TV físico. A busca mDNS requer Desktop 3.13.0 ou posterior.
- Validar em TV física a continuidade em segundo plano, controles do sistema, troca de faixa e interrupções de rede; implementar retomada após troca de rede e navegação detalhada por faixa.
- Validar o novo layout, abertura do álbum e foco D-pad em Android TV físico.
- Formato e qualidade de áudio (codec, bitrate, sample rate, profundidade e Hi-Res) aparecem quando Desktop 3.19.3+ envia esses dados; versões antigas continuam compatíveis, mas não mostram o badge. EQ paramétrico, ReplayGain, visualizer/VU e instalação de atualização assinada ainda requerem integração real à cadeia de áudio e chave persistente.
- No Mi TV testado, sessão já aprovada foi restaurada e mostrou 463 álbuns/4.610 faixas após reiniciar. Ainda falta repetir o primeiro pareamento por QR e aprovação desde o início.
- O caminho por Tailscale expirou neste aparelho; acesso fora de casa ainda precisa de configuração do Tailscale na própria TV e validação ponta a ponta.
- Criar assinatura estável e release instalável depois de validar a migração e a atualização em uma TV real.

## Compilar

Requer JDK 17 e Android SDK com plataforma 34. No Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

O APK de depuração aparece em `app/build/outputs/apk/debug/app-debug.apk`. Esse APK não é uma release assinada para distribuição. A conexão remota requer Tailscale instalado e conectado na TV e no computador; ainda não existe relay fora dessa VPN.

## Versões e créditos

Consulte [`CHANGELOG.md`](CHANGELOG.md) para as notas da versão e [`docs/REGISTRO-DE-TRABALHO.md`](docs/REGISTRO-DE-TRABALHO.md) para validações e pendências. Projeto de Bruno C S Moraes, com contribuições de [@dilucas00](https://github.com/dilucas00).

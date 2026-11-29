# Cobre TV

O código do Cobre é proprietário e está disponível publicamente para inspeção. Consulte o [aviso de licença](LICENSE) e o resumo das [licenças de terceiros](THIRD-PARTY-LICENSES.md).

![Banner do Cobre TV](app/src/main/res/drawable/banner.png)

Aplicativo em **protótipo — versão 0.18.0-rc.1** para Android TV e Google TV. A TV entra no Cobre ID por QR temporário lido no Mobile (com código manual alternativo), encontra computadores na rede local ou conecta usando um endereço Tailscale, pede autorização por aparelho e carrega a biblioteca real. O áudio aprovado segue diretamente do Desktop à TV; o Server coordena conta, presença e consentimento. A biblioteca inclui cache persistente, Favoritos, busca, filtros, ordenação, navegação por décadas e Álbum do dia. O player tem fila, letras opcionais, modo vinil, checador de áudio e um fundo opcional com a cor da capa. Preferências — incluindo fonte, tamanho e cor do texto — podem ser exportadas e restauradas por arquivo, sem incluir credenciais. O modo ambiente usa arte menor e movimento suave; o ícone do Cobre permanece visível e monocromático nas telas de reprodução.

**[Baixar Cobre TV 0.18.0-rc.1 (APK)](https://github.com/bruncosta077-boop/Cobre-TV/releases/download/v0.18.0-rc.1/Cobre-TV-0.18.0-rc.1.apk)** · [Notas da versão](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.18.0-rc.1)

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
- Preferências ficam salvas na TV. O backup JSON inclui tema, fonte, tamanho e cor do texto, efeitos, reprodução, letras, endereços e favoritos; tokens e sessões não saem do Android Keystore.
- Cache de capas de 48 MB em memória e até 512 MB em disco por 60 dias. O catálogo da biblioteca fica em cache privado por conta e computador (96 MB no total, 60 dias) e aparece enquanto a cópia atualizada é carregada. Metadados em cache não incluem caminhos, tokens ou áudio; listas e capas carregam fora da thread visual.
- Pareamento Cobre ID: solicita código curto à API, apresenta-o na TV, aguarda aprovação autenticada em outro Cobre e resgata uma única sessão.
- Lista os Desktops registrados na conta, permite informar o endereço local e solicita escopos de biblioteca, streaming e controle. O Desktop precisa aprovar a TV.
- Tokens de sessão e concessão ficam cifrados com uma chave vinculada ao Android Keystore; as concessões curtas são renovadas durante o uso.
- O áudio é entregue pelo Desktop diretamente à TV usando autorização no cabeçalho e suporte do host a HTTP Range. O Cobre Server só coordena conta, presença e consentimento.
- Enquanto o app está aberto, presença é enviada periodicamente ao Cobre Server. A TV reporta latência inicial e taxa recebida somente para streams do Desktop, sem enviar nomes ou conteúdo das faixas.
- HTTP é limitado a IPv4 privado ou endereço Tailscale; HTTPS depende de certificado aceito pelo Android.

## Estado desta versão

- 0.18.0-rc.1 adiciona escolha de fonte (Sistema/Serif/Mono), tamanho (100–120%) e cor legível, com salvamento e backup. Aumenta e amplia o cache de capas e passa a preservar o catálogo privado por conta/computador. O ícone do Cobre fica sozinho na navegação e em monocromático no player, na fila e no modo ambiente.
- O estado “tocando agora” da TV aparece na conta Cobre ID. O Cobre Connect ainda não aceita controles do Mobile/Desktop nem transfere uma sessão de reprodução para a TV.
- O backup é um arquivo escolhido pelo usuário. Ainda não há sincronização de configurações com o Cobre Server; senhas, tokens e sessões nunca são incluídos.
- A TV continua usando a saída de áudio padrão do Media3/Android. VU, equalizador paramétrico e ReplayGain precisam de integração DSP real antes de serem anunciados como funções disponíveis.
- A compilação atual é APK debug/RC, não um pacote final assinado. A instalação pelo Android exige confirmação do usuário.
## Compilar

Requer JDK 17 e Android SDK com plataforma 34. No Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

O APK de depuração aparece em `app/build/outputs/apk/debug/app-debug.apk`. Esse APK não é uma release assinada para distribuição. A conexão fora de casa requer Tailscale instalado e conectado na TV e no computador; ainda não existe relay fora dessa VPN.

## Versões e créditos

Consulte [`CHANGELOG.md`](CHANGELOG.md) para as notas da versão e [`docs/REGISTRO-DE-TRABALHO.md`](docs/REGISTRO-DE-TRABALHO.md) para validações e pendências. Projeto de Bruno C S Moraes, com contribuições de [@dilucas00](https://github.com/dilucas00).

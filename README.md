# Cobre TV

O código do Cobre é proprietário e está disponível publicamente para inspeção. Consulte o [aviso de licença](LICENSE) e o resumo das [licenças de terceiros](THIRD-PARTY-LICENSES.md).

![Banner do Cobre TV](app/src/main/res/drawable/banner.png)

Aplicativo para Android TV e Google TV. A TV entra no Cobre ID por QR lido no Mobile ou por código manual. Com a fonte autorizada, o áudio segue do Desktop ou do celular diretamente para a TV. O Server coordena conta, presença e consentimento.

**[Baixar Cobre TV 0.44.0-rc.1 (APK)](https://github.com/bruncosta077-boop/Cobre-TV/releases/download/v0.44.0-rc.1/Cobre-TV-0.44.0-rc.1.apk)** · [Notas da versão](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.44.0-rc.1)

## O que existe hoje

- Manifesto para Android TV, navegação por controle remoto e banner de início.
- Interface para controle remoto com grade da biblioteca real, capas/metadados carregados do Desktop e barra de reprodução.
- Media3 ExoPlayer reproduz as faixas do álbum selecionado. A fila dedicada permite tocar, mover e remover faixas com o controle remoto.
- DSP opcional em PCM no sink Media3: EQ paramétrico de 16/32 bandas com frequência, ganho e Q por banda; crossfeed estéreo leve/médio. Desligado por padrão; aplicar reconfigura o player e retoma a fila no ponto atual.
- Gapless usa as informações de encoder delay/padding quando presentes. Oversampling não é forçado: a taxa de saída é negociada pelo Android e pelo receiver.
- `MediaSessionService` mantém a reprodução em segundo plano e oferece metadados/controles compatíveis com o sistema e controles de mídia.
- Ícone e banner Cobre incluídos nos recursos do Android.
- Tela única de Conexões para configurar Server, conta Cobre ID, Desktop local/remoto e autorização.
- Grade compacta de álbuns: escolher um cartão abre a página do álbum, sem iniciar música automaticamente; o player e a navegação podem ser alcançados com o controle.
- Busca sob demanda de apresentação de artista pela API de resumo da Wikipedia, com fallback PT/EN e falha não bloqueante.
- Perfil dedicado da banda com biografia, outros álbuns locais e faixas; tela de reprodução com busca de letras LRCLIB, modo vinil animado e controles acessíveis.
- Configuração do Server, Desktop e tema fica na engrenagem; a tela principal mantém só biblioteca e reprodução. Endereços digitados sem porta recebem automaticamente a porta do serviço.
- Configuração do Server e Desktop por HTTPS, IP privado na rede local ou Tailscale IPv4/MagicDNS; HTTP para endereços públicos é bloqueado.
- Em **Preferências → Sobre e atualizações**, consulte as notas, baixe o APK verificado e confirme a instalação pelo Android. Instale a primeira versão com atualizador por APK para habilitar o fluxo nas próximas versões.
- Preferências ficam salvas na TV. O backup JSON inclui tema, fonte, tamanho e cor do texto, efeitos, reprodução, letras, endereços e favoritos; tokens e sessões não saem do Android Keystore.
- Cache de capas de 48 MB em memória e até 512 MB em disco por 60 dias. O catálogo da biblioteca fica em cache privado por conta e computador (96 MB no total, 60 dias) e aparece enquanto a cópia atualizada é carregada. Metadados em cache não incluem caminhos, tokens ou áudio; listas e capas carregam fora da thread visual.
- Pareamento Cobre ID: solicita código curto à API, apresenta-o na TV, aguarda aprovação autenticada em outro Cobre e resgata uma única sessão.
- Lista os Desktops registrados na conta, permite informar o endereço local e solicita escopos de biblioteca, streaming e controle. O Desktop precisa aprovar a TV.
- Tokens de sessão e concessão ficam cifrados com uma chave vinculada ao Android Keystore; as concessões curtas são renovadas durante o uso.
- Em **Configurações → Conexões**, escolha a biblioteca do computador ou um celular que compartilhou uma pasta com esta TV. Vincule os dois aparelhos à mesma conta Cobre ID, depois escolha a TV em **Conexões → Compartilhar biblioteca** no Mobile.
- O Desktop ou o celular entrega o áudio diretamente à TV em intervalos. A biblioteca do celular usa HTTPS com o certificado autorizado pelo Cobre ID. O Server coordena conta, presença e consentimento.
- Enquanto o app está aberto, presença é enviada periodicamente ao Cobre Server. A TV reporta latência inicial e taxa recebida somente para streams do Desktop, sem enviar nomes ou conteúdo das faixas.
- HTTP é limitado a IPv4 privado ou endereço Tailscale; HTTPS depende de certificado aceito pelo Android.

## Estado desta versão

- 0.39.0-rc.1 foi testada no emulador com conta Cobre ID, reprodução das duas bibliotecas e retomada de um WAV ao restaurar o Wi-Fi. O APK usa o mesmo certificado da versão 0.38.0-rc.1.
- 0.22.0-rc.1 adiciona processamento PCM opcional e ajustável: EQ paramétrico de 16/32 bandas e crossfeed. Gapless permanece automático conforme os metadados; o app não força oversampling nem taxa de saída. “Cobre” aparece somente no cabeçalho da biblioteca; o modo ambiente usa apenas um símbolo pequeno e sem destaque na borda.
- 0.18.0-rc.1 adicionou escolha de fonte (Sistema/Serif/Mono), tamanho (100–120%) e cor legível, com salvamento e backup. Também ampliou o cache de capas e passou a preservar o catálogo privado por conta/computador.
- O estado “tocando agora” aparece na Conta Cobre. Desktop e Mobile podem controlar a TV. A transferência usa uma biblioteca comum autorizada, incluindo a pasta compartilhada do celular. O Jam da TV pode usar o computador ou o celular.
- No álbum, **Lados A/B** permite escolher a primeira faixa do lado B e virar o disco na pausa. **Encarte** pesquisa edições, créditos e contracapas no MusicBrainz e no Cover Art Archive quando você abre essa tela.
- O backup é um arquivo escolhido pelo usuário. Ainda não há sincronização de configurações com o Cobre Server; senhas, tokens e sessões nunca são incluídos.
- O DSP personalizado processa PCM. ReplayGain usa as tags disponíveis para reduzir diferenças de volume. VU e espectro são opcionais e dependem de PCM. A taxa de saída é negociada pelo Android e pelo receiver.
- A TV reabre o catálogo salvo do celular e tenta atualizar em segundo plano. A fila retomada preserva as fontes e aguarda o usuário apertar Tocar. O Cinema exibe letras em tela cheia quando disponíveis.
- A opção Replay da Conta Cobre reúne os aparelhos conectados. O Last.fm é opcional e pede credenciais de aplicativo no Cobre Server e autorização por QR na TV.
- O APK da versão candidata usa o mesmo certificado das versões de teste anteriores. A instalação pelo Android exige confirmação do usuário.
## Compilar

Requer JDK 17 e Android SDK com plataforma 34. No Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

O APK de depuração aparece em `app/build/outputs/apk/debug/app-debug.apk`. Esse APK não é uma release assinada para distribuição. A conexão fora de casa requer Tailscale instalado e conectado na TV e no computador; ainda não existe relay fora dessa VPN.

## Versões e créditos

Consulte [`CHANGELOG.md`](CHANGELOG.md) para as notas da versão e [`docs/REGISTRO-DE-TRABALHO.md`](docs/REGISTRO-DE-TRABALHO.md) para validações e pendências. Projeto de Bruno C S Moraes, com contribuições de [@dilucas00](https://github.com/dilucas00).

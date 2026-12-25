# Cobre TV

![Banner do Cobre TV](app/src/main/res/drawable/banner.png)

Player para Android TV e Google TV, com interface feita para controle remoto. A biblioteca autorizada pode vir do Desktop ou do Mobile; o áudio segue diretamente da fonte para a TV. O Cobre Server coordena conta, autorização e presença.

**Versão atual: 0.48.0-rc.1 (pré-lançamento)**

- [Baixar APK da release](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.48.0-rc.1)
- [Notas completas](CHANGELOG.md) · [Roadmap](ROADMAP.md)
- [Registro de validações e pendências](docs/REGISTRO-DE-TRABALHO.md)

## Pronto no código, ainda sem APK

- **Letras:** a TV mostra a mesma letra do Desktop 3.45.0 e, sem ela, prefere a sincronizada do LRCLIB.
- **Memória:** fora da tela, as capas são liberadas para o sistema.
- **Ordem e Replay:** gêneros e playlists em ordem alfabética do português; o Replay soma as audições do mesmo artista.

O próximo APK depende da chave de assinatura. Veja o [roadmap](ROADMAP.md).

## Recursos

- Navegação com controle remoto, biblioteca em cache, busca, fila e tela de reprodução.
- Letras e visualização Cinema, modo vinil, informações do sinal de áudio, VU/espectro e ajustes de reprodução opcionais.
- Conexão Cobre ID por QR ou código e seleção da biblioteca do computador ou do celular.
- Retomada após perda temporária de Wi-Fi; endereço local ou Tailscale para conexão remota.
- Preferências e backup local. Credenciais, tokens e sessões permanecem protegidos no Android Keystore.
- As notas são exibidas na área **Preferências → Sobre e atualizações**. O Android pede confirmação antes de instalar o APK.

Requer Android 6.0 ou posterior.

## Ecossistema Cobre

| Aplicativo | Papel |
| --- | --- |
| [Cobre Desktop](https://github.com/bruncosta077-boop/Cobre) | Biblioteca e reprodução no Windows; compartilha o áudio com aparelhos autorizados. |
| [Cobre Server](https://github.com/bruncosta077-boop/Cobre-Server) | Conta Cobre ID, autorização, presença e Connect. Não armazena nem retransmite áudio. |
| [Cobre Mobile](https://github.com/bruncosta077-boop/Cobre-Mobile) | Player Android para as músicas do celular e do Desktop. |
| **Cobre TV** (este repositório) | Player para Android TV e Google TV. |

## Assinatura do APK

A release 0.48.0-rc.1 é um pré-lançamento criado pelo GitHub Actions. O APK é gerado com assinatura de depuração do CI e pode não atualizar por cima da instalação existente na TV. A chave antiga de distribuição não foi encontrada. Não desinstale o app: isso apagaria os dados. Nenhum APK foi instalado na TV nesta atualização.

## Compilar

Requer JDK 17 e Android SDK. Para testar e gerar um APK de depuração:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

No Linux e no macOS, use `./gradlew`. O APK sai em `app/build/outputs/apk/debug/`.

O APK gerado usa a chave de depuração do seu computador, diferente da usada no APK da release; um não atualiza o outro por cima.

## Licença

O código é proprietário e publicado para inspeção. Consulte [LICENSE](LICENSE) e [THIRD-PARTY-LICENSES.md](THIRD-PARTY-LICENSES.md) para os termos dos componentes de terceiros.

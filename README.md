# Cobre TV

![Banner do Cobre TV](app/src/main/res/drawable/banner.png)

Player para Android TV e Google TV, com interface feita para controle remoto. A biblioteca autorizada pode vir do Desktop ou do Mobile; o áudio segue diretamente da fonte para a TV. O Cobre Server coordena conta, autorização e presença.

**Versão atual: 0.47.0-rc.1 (pré-lançamento)**

- [Baixar APK da release](https://github.com/bruncosta077-boop/Cobre-TV/releases/tag/v0.47.0-rc.1)
- [Notas completas](CHANGELOG.md)
- [Registro de validações e pendências](docs/REGISTRO-DE-TRABALHO.md)

## Recursos

- Navegação com controle remoto, biblioteca em cache, busca, fila e tela de reprodução.
- Letras e visualização Cinema, modo vinil, informações do sinal de áudio, VU/espectro e ajustes de reprodução opcionais.
- Conexão Cobre ID por QR ou código e seleção da biblioteca do computador ou do celular.
- Retomada após perda temporária de Wi-Fi; endereço local ou Tailscale para conexão remota.
- Preferências e backup local. Credenciais, tokens e sessões permanecem protegidos no Android Keystore.
- As notas são exibidas na área **Preferências → Sobre e atualizações**. O Android pede confirmação antes de instalar o APK.

## Assinatura do APK

A release 0.47.0-rc.1 foi publicada pelo GitHub Actions, mas o APK da release está assinado com uma chave diferente da instalação que já estava na TV. Por isso, o APK oficial pode não atualizar por cima daquela instalação. Não desinstale se quiser preservar dados; uma troca de chave precisa ser resolvida antes de instalar a release. O APK local instalado para conferência não é o mesmo artefato assinado publicado.

## Compilar

Requer JDK 17 e Android SDK:

```powershell
.gradlew.bat :app:assembleDebug
```

Esse comando gera um APK de depuração; ele não é o APK assinado da release.

## Licença

O código é proprietário e publicado para inspeção. Consulte [LICENSE](LICENSE) e [THIRD-PARTY-LICENSES.md](THIRD-PARTY-LICENSES.md) para os termos dos componentes de terceiros.

# Roadmap do Cobre TV

Atualizado em 2026-12-25. A última Release é a 0.48.0-rc.1; os itens “prontos” abaixo entram na próxima.

## Pronto no código

- Letra vinda do Desktop, com o LRCLIB como alternativa e preferência para a sincronizada.
- Memória das capas devolvida ao sistema quando o app sai da tela.
- Gêneros e playlists em ordem alfabética do português.
- Replay agrupado por artista.

Passaram nos testes automáticos. Falta conferir em uma TV.

## Antes do próximo APK

1. **Definir a chave de assinatura.** Os APKs atuais usam uma chave de depuração do CI, e o Android recusa a atualização por cima. É preciso encontrar a chave antiga ou criar uma nova e guardá-la nos segredos do repositório.
2. **Planejar a troca, se a chave for nova.** Será preciso reinstalar uma vez. Exporte o backup em Preferências antes; não desinstale sem ele.
3. **Conferir em uma TV:** letras, controle remoto, HDMI e volta do modo de espera.

O registro das validações está em [docs/REGISTRO-DE-TRABALHO.md](docs/REGISTRO-DE-TRABALHO.md).
